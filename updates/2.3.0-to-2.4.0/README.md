# Aggiornamento 2.3.0 → 2.4.0

Stato: procedura preparata per la issue #45; la versione di destinazione non è
ancora pubblicata. Eseguire i comandi dalla radice dell’installazione.

La modifica introduce la durata del pasto come preferenza generale sincronizzata,
al posto del valore per dieta. La conversione riguarda backend e database Android.

Il contratto nuovo usa `WorkspaceSnapshot.schemaVersion = 4`, il formato dieta 3
e il database Android 12. Il campo `nextMealWindowMinutes` non esiste più.
I vecchi client e i vecchi backup/formati non sono supportati.

Eseguire la conversione prima di avviare le applicazioni aggiornate, con backend,
client e app Android arrestati. Conservare un backup PostgreSQL e una copia
completa di ciascun database Android, inclusi eventuali file WAL, prima di procedere.
La utility non contatta Google Drive e non converte JSON esportati o backup.

## Backend Docker locale — un solo comando

```sh
python3 updates/2.3.0-to-2.4.0/migrate-meal-window.py --backend-local
```

Il comando usa il Docker Compose di questo progetto, richiede PostgreSQL già
avviato e ferma il backend. Salva un backup completo in una nuova cartella privata
`.codex/issues/45/migration-*/before.dump`, ne verifica la leggibilità, applica
la conversione in transazione e riavvia il backend soltanto se era già avviato.
Attende il suo healthcheck. Non ricostruisce immagini e non avvia servizi nuovi.
Se backup o conversione falliscono, si ferma senza riavviare il backend e indica
la cartella dei file diagnostici. Il backup resta disponibile anche dopo il successo.
Gli altri client devono restare chiusi durante l’operazione.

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
   Non riavviare client Android con database precedenti alla conversione.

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

## Database Android

Copiare offline il database interessato dal dispositivo e convertirlo sul computer
con Python 3 e SQLite 3.35 o successivo:

```sh
python3 updates/2.3.0-to-2.4.0/migrate-meal-window.py --android /percorso/locale/diet.db
```

Ripetere per ogni database locale/account. La utility accetta la versione 11,
crea prima una copia `.before-meal-window`, conserva pasti e relazioni, rimuove
la colonna precedente e porta la versione a 12. Room verifica lo schema al
successivo avvio. Riportare il database convertito nell'app ancora arrestata,
senza mescolare vecchi file WAL con il database convertito. Non esiste una
migrazione automatica nel client: un database non convertito non viene aperto.

La preferenza generale già presente viene conservata; altrimenti si usa il valore
valido della dieta attiva (1–1440) o 90 minuti. Le richieste Android ancora pendenti
sono convertite e ricevono un nuovo requestId: dopo l'incremento della revisione
backend può comparire il normale conflitto di sincronizzazione, da risolvere
esplicitamente scegliendo la copia corretta. Non vengono sovrascritte modifiche
remote automaticamente. Riavviare solo i client aggiornati dopo la conversione.
