# Aggiornamento 2.3.0 → 2.4.0

Stato: procedura preparata per la issue #45; la versione di destinazione non è
ancora pubblicata. Eseguire i comandi dalla radice dell’installazione.

La modifica introduce la durata del pasto come preferenza generale sincronizzata,
al posto del valore per dieta. La conversione riguarda backend e database Android.

Il contratto nuovo usa `WorkspaceSnapshot.schemaVersion = 4`, il formato dieta 3
e il database Android 12. Il campo `nextMealWindowMinutes` non esiste più.
I vecchi client e i vecchi backup/formati non sono supportati.

Convertire il backend prima di avviare i client aggiornati, con backend e client
precedenti arrestati. Il database Android viene convertito automaticamente al
primo avvio dell’APK aggiornato. Conservare un backup PostgreSQL e, quando
disponibile, una copia completa dei database Android prima dell’aggiornamento.
La utility non contatta Google Drive e non converte JSON esportati o backup.

## Backend Docker locale — migrazione e riavvio controllato

```sh
python3 updates/2.3.0-to-2.4.0/migrate-meal-window.py --backend-local
```

Il comando usa il Docker Compose di questo progetto, richiede PostgreSQL già
avviato e ferma Web e backend. Salva un backup completo in una nuova cartella privata
`.codex/issues/45/migration-*/before.dump`, ne verifica la leggibilità e applica
la conversione in transazione. **Web e backend restano fermi anche dopo il successo.**
Non usare `docker compose start`: riavvierebbe i vecchi container, che potrebbero
non essere compatibili con lo schema appena convertito.

Dopo il messaggio di successo, dalla radice del checkout aggiornato alla versione
compatibile, ricostruire le immagini e ricreare i container:

```sh
docker compose -f compose.yaml up -d --build --force-recreate --no-deps --wait backend web
```

Tenere chiusi i precedenti client Web/Android durante l’operazione. Al termine
verificare accesso, caricamento della dieta e durata nelle impostazioni generali:
l’healthcheck da solo non prova la compatibilità con i dati. Se backup o conversione
falliscono, mantenere i servizi fermi e conservare la cartella diagnostica indicata.
Il backup resta disponibile anche dopo il successo.

## Server Docker Compose

Questa procedura va eseguita sul server, dalla directory dell’installazione,
quando la release compatibile con workspace 4 è disponibile e il suo aggiornamento
è stato approvato. Copiare sul server questa cartella di aggiornamento, mantenendo il percorso
`updates/2.3.0-to-2.4.0/` sotto la radice dell’installazione.
Non usare `--backend-local` per il server.

Usare lo stesso file di ambiente e lo stesso nome di progetto Compose
dell’installazione esistente. L’esempio usa `.env`, come previsto da
`.env.production.example`; se il server usa `.env.production`, cambiare soltanto
`migration_env`. Se lo stack è stato creato con `--project-name`, aggiungere lo
stesso argomento nella funzione `prod`. Non creare un secondo stack o volume.

1. Preparare i riferimenti nella stessa sessione Bash:

   ```bash
   migration_env=.env
   prod() { docker compose --env-file "$migration_env" -f compose.production.yaml "$@"; }
   prod ps
   ```

   Verificare che siano i container dell’installazione da migrare e che PostgreSQL
   sia avviato. Conservare il riferimento alla release precedente per l’eventuale
   ripristino. Preparare le immagini della release compatibile con la normale
   procedura di aggiornamento, prima del fermo; non avviare ancora il nuovo backend.

2. Chiudere i client e fermare l’accesso Web e il backend. Salvare e verificare
   il backup prima di modificare i dati:

   ```bash
   (
     set -e
     umask 077
     mkdir -p .codex/issues/45
     migration_dir=$(mktemp -d .codex/issues/45/server-migration.XXXXXX)
     printf 'Cartella migrazione: %s\n' "$migration_dir"

     python3 updates/2.3.0-to-2.4.0/migrate-meal-window.py --backend-sql > "$migration_dir/migrate.sql"
     prod stop web backend
     prod exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$migration_dir/before.dump"
     prod exec -T postgres pg_restore --list < "$migration_dir/before.dump" > "$migration_dir/backup-index.txt"

     prod exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1' < "$migration_dir/migrate.sql"
     printf 'Migrazione completata. Conservare il backup in %s\n' "$migration_dir"
   )
   ```

   Il blocco si interrompe al primo errore. La conversione è una transazione:
   attendere `COMMIT` e il messaggio finale prima di proseguire. In caso di errore
   lasciare i servizi fermi e conservare la cartella indicata; non ripartire
   automaticamente con la vecchia release.

3. Verificare il risultato:

   ```bash
   prod exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1' <<'SQL'
   SELECT payload::jsonb->>'schemaVersion' AS schema_version, count(*)
   FROM cloud_workspaces GROUP BY 1;
   SELECT count(*) AS campi_legacy_rimasti
   FROM cloud_workspaces,
        LATERAL jsonb_array_elements(payload::jsonb->'diets') AS diet
   WHERE diet ? 'nextMealWindowMinutes';
   SQL
   ```

   Per i workspace presenti la versione deve essere `4` e i campi legacy rimasti
   `0`. Se il database non contiene workspace, la prima query non restituisce righe.

4. Riavviare **soltanto la release compatibile**, con `RELEASE_TAG` già impostato
   nel file di ambiente alla versione effettivamente pubblicata e approvata:

   ```bash
   prod up -d --no-deps --wait --wait-timeout 180 backend web
   prod ps
   ```

   Controllare che entrambi i servizi siano healthy, quindi provare accesso,
   caricamento di una dieta e modifica della durata nelle impostazioni generali.
   Installare l’APK compatibile: il database Android viene convertito automaticamente al primo avvio.

Il dump contiene il database completo: conservarlo con accesso riservato anche
fuori dal server secondo la procedura di backup dell’installazione. In caso di
rollback mantenere i servizi fermi e ripristinare insieme il database precedente
e le immagini precedenti; cambiare solo `RELEASE_TAG` non annulla la migrazione.
Una seconda esecuzione dell’SQL salta i workspace già alla versione 4.

## Workspace backend — SQL per altri ambienti

Generare la transazione SQL e applicarla al database scelto con `psql`:

```sh
python3 updates/2.3.0-to-2.4.0/migrate-meal-window.py --backend-sql > /percorso/locale/migrate.sql
psql -v ON_ERROR_STOP=1 -f /percorso/locale/migrate.sql
```

Usare la connessione PostgreSQL già configurata nell'ambiente; non inserire
password negli argomenti. La transazione blocca `cloud_workspaces`, converte
soltanto le versioni precedenti alla 4 e incrementa la revisione per renderle
visibili alla sincronizzazione. Lo storico delle richieste rimane immutato.

## Database Android — aggiornamento automatico

L’APK aggiornato esegue la migration Room 11→12, transazionale e registrata per
il database locale e per quelli degli account. Non occorre estrarre il database.
Diete, pasti, ingredienti e liste vengono conservati; la preferenza generale già
presente resta invariata, altrimenti viene inizializzata dalla dieta attiva o a 90.

Il journal conserva integralmente ogni richiesta pendente precedente, inclusi
payload e requestId, finché il client ne verifica l’esito sul server confrontando
anche hash del contenuto e versione di base. Se la richiesta
era confermata e non ci sono modifiche locali successive, scarica la versione
corrente. Se non era confermata o ci sono modifiche locali, conserva i dati e
mostra il conflitto da risolvere esplicitamente. Una cache pulita scarica la revisione
corrente senza un conflitto artificiale. I vecchi formati API/JSON restano esclusi.

### Utility SQLite per recupero offline

La utility seguente è facoltativa, per recuperare una copia offline. Il normale
aggiornamento passa dalla migration Room dell’APK.


Copiare offline il database interessato dal dispositivo e convertirlo sul computer
con Python 3 e SQLite 3.35 o successivo:

```sh
python3 updates/2.3.0-to-2.4.0/migrate-meal-window.py --android /percorso/locale/diet.db
```

Ripetere per ogni database locale/account. La utility accetta la versione 11,
crea prima una copia `.before-meal-window`, conserva pasti e relazioni, rimuove
la colonna precedente e porta la versione a 12. Room verifica lo schema al
successivo avvio. Riportare il database convertito nell'app ancora arrestata,
senza mescolare vecchi file WAL con il database convertito. La stessa conversione viene eseguita automaticamente dalla migration Room.

La preferenza generale già presente viene conservata; altrimenti si usa il valore
valido della dieta attiva (1–1440) o 90 minuti. Anche la utility conserva il journal
originale per la riconciliazione al successivo contatto con il server; non rigenera
requestId e non sovrascrive modifiche remote automaticamente.
