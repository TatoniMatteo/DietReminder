# Preparazione 2.4.0 → 3.0.0

Stato: fondazioni interne della issue #46. La release 3.0.0 non è pubblicata;
client collaborativi, inviti completi e backup saranno completati nelle issue
successive. Non abilitare la collaborazione in produzione durante questa fase.

La migration Flyway `V8__shared_resource_foundations.sql` aggiunge le tabelle per
risorse ed entità globali, mapping, riferimenti, membri, preferenze personali,
inviti e operazioni idempotenti. È applicata dal normale avvio del backend;
non sposta né duplica automaticamente i workspace privati esistenti.

## Abilitazione e rollback

I valori predefiniti restano:

```properties
collaboration.api-enabled=false
collaboration.promotion-enabled=false
```

Il controller collaborativo è assente con il primo valore disabilitato. La
promozione è un punto interno per il servizio inviti futuro: non ha un endpoint
pubblico ed è disabilitata separatamente. Entrambi i valori sono abilitati solo
negli IT dedicati della #46. Non cambiare i flag prima che client compatibili e
backup siano disponibili e il rollout sia stato approvato.

Disabilitare i flag blocca le nuove operazioni ma non riporta dati promossi nel
vecchio storage. Non eliminare tabelle, mapping o tombstone per annullare una
migrazione: impediscono la ricreazione di copie private da PUT e restore vecchi.
La procedura operativa finale di aggiornamento sarà completata nella #49.

## Contratti predisposti

Le risorse hanno ID UUID, revisione del contenuto e revisione ACL separate.
Le entità figlie hanno UUID e parentId; i campi ammessi dipendono dal tipo.
Gli orari dei pasti nel contenuto sono `referenceTimeMinutes` (0–1439).
Attivazione, override, notifiche, promemoria e filtri appartengono all'account,
con revisione personale distinta dal contenuto. I riferimenti dieta/lista non
concedono accesso transitivo; sourceDietId è nullo quando non accessibile.

Il client comune espone `SharedResourceApi`. Gli endpoint sotto
`/api/shared-resources` permettono lettura, membri, preferenze proprie, modifica
ruoli/revoca da owner, leave, make-private, cancellazione e operations. Il
principal determina sempre l'account; i membri sono esposti tramite nome e ruolo,
senza indirizzi email. I permessi generali restano necessari anche per i replay.

`WorkspaceSnapshot` conserva la versione schema 4. Per gli account con risorse
promosse, le scritture private richiedono `collaborationVersion=1` e l'insieme
corrente di `sharedResourceIds`, ottenuto dal server. Copie di risorse promosse o
cancellate vengono rifiutate anche su replay e restore. I clienti privati non
migrati continuano a usare il workspace esistente con i valori predefiniti.

Le operations usano requestId, baseRevision e una lista ordinata di azioni:
CREATE_ENTITY, UPDATE_FIELDS, DELETE_ENTITY, RESET_PURCHASE_STATE. ID e parentId
sono globali; i campi di identità/proprietà non sono modificabili. Stesso
requestId e stesso payload canonico restituiscono l'esito registrato; payload
differente restituisce 409. ACL e permessi vengono verificati prima del replay.
Modifiche indipendenti si combinano; conflitti di campo/gruppo restituiscono
409 SHARED_RESOURCE_CONFLICT con revisione, entityId e currentFields. Non ritentare
con una nuova base automaticamente. Eliminazioni mantengono tombstone; reset e
stati acquistato sono espliciti e atomici. Nessuna coda di scritture offline,
WS/SSE o nuova infrastruttura viene introdotta.

Per il client Web della #48, il calcolo locale `max(id) + 1` non basta dopo una
promozione o una cancellazione: gli ID locali riservati nei mapping e nei
tombstone non devono essere riutilizzati, neppure dopo il reset della cache.
L’allocazione dovrà tenere conto delle identità riservate dal server. Questa
fondazione rifiuta il riuso; l’adeguamento del client appartiene alla #48.

## Verifica della preparazione

Da radice del progetto:

```sh
./gradlew -PbackendOnly :common:compileKotlin :client:compileKotlin :backend:compileKotlin
./gradlew -PbackendOnly :backend:integrationTest --tests '*SharedResourceIntegrationTest'
```

I due IT coprono promozione/rollback/ACL tra tre account e operazioni/conflitti/
replay/cancellazioni su PostgreSQL isolato. Non rappresentano l'attivazione
end-to-end dei client prevista dalle issue successive.

## Inviti e ciclo di vita (#47)

La migration V9 aggiunge il ledger delle richieste di invito/accettazione e lo
stato di consegna. Consente di eliminare un account conservando le identità delle
sue risorse cancellate come tombstone senza proprietario, senza trasferirle.
Anche questi servizi restano dietro `collaboration.api-enabled=false`; la prima
promozione richiede inoltre `collaboration.promotion-enabled=true`.

`SharedResourceApi` espone creazione, elenco, reinvio, revoca, preview,
accettazione e rifiuto degli inviti. OWNER ed EDITOR invitano EDITOR/VIEWER;
l’editor gestisce soltanto i propri inviti. Un riferimento privato tipizzato
viene riservato senza spostare i contenuti. La prima concessione di accesso
promuove la copia privata corrente nella stessa transazione dell’accettazione.

Gli inviti EMAIL a un account abilitato, verificato e approvato concedono accesso
automaticamente; gli altri destinatari devono registrarsi/accedere, verificare
l’email, completare l’approvazione e accettare esplicitamente. L’email viene
normalizzata con la stessa funzione dell’autenticazione. Un account disabilitato
non riceve accesso. I membri esistenti conservano il ruolo.

Configurare `collaboration.invitation-url` con l’URL HTTPS dell’app quando il
client #48 sarà disponibile (default non operativo `https://dietreminder.local/`).
Il token viene trasportato nel fragment `#invitation=...`, non nella query né nel
percorso. Il client dovrà rimuoverlo dall’URL dopo averlo acquisito e non inviarlo
ad analytics/log. Preview/accept/reject ricevono il token nel body e richiedono
una sessione verificata e pronta. La preview espone soltanto tipo, ruolo, stato
e scadenza, senza contenuti. Inviti/email e operazioni sui token sono limitati
per account e IP con il limiter auth esistente.

I token casuali da 256 bit scadono dopo sette giorni, sono monouso e sono salvati
soltanto come SHA-256. Un link in chiaro viene restituito soltanto alla creazione
o al reinvio esplicito; il ledger dei retry non lo conserva. Reinvio invalida il
token precedente e rinnova la scadenza. Un retry con lo stesso requestId non
ricrea accessi; payload diverso produce 409. Un membro esistente non consuma il
link con accept né con reject. Prima di accedere tramite un invito pendente, il
creatore deve essere ancora abilitato, pronto e autorizzato alla lettura e alla
scrittura del tipo di risorsa; i suoi account lock vengono acquisiti in ordine
insieme a quelli del destinatario/proprietario prima del lock della risorsa. Dopo revoca non è possibile rientrare con un vecchio replay.
Stati terminali richiedono un nuovo invito; 410 è riservato a chi può conoscere
lo stato, gli altri ricevono 404.

Le email usano il template esistente e un evento in memoria consegnato solo dopo
commit: `QUEUED` diventa `SENT` o `FAILED`, consultabile nell’elenco inviti. Non
sono persistiti token in chiaro in outbox. Un errore SMTP non annulla un accesso
già concesso; la riconsegna richiede reinvio esplicito. Un arresto dopo commit
può lasciare `QUEUED`: utilizzare il reinvio, che ruota il token. Il servizio non
promette consegna esattamente una volta.

Retrocessione/revoca/leave invalidano gli inviti pendenti del membro coinvolto,
senza eliminare contributi o accessi già concessi ad altri. Rimuovere l’ultimo
membro conserva gli altri inviti pendenti. Make-private revoca tutti i membri e
gli inviti pendenti, mantenendo contenuti, identità e preferenze del proprietario.
Delete mantiene i tombstone e rimuove accessi, preferenze e riferimenti; le liste
indipendenti conservano gli ingredienti.

Il futuro flusso di cancellazione account usa GET `/api/auth/deletion` per
mostrare conteggi di diete/liste private e condivise possedute, più una versione
del riepilogo. POST sullo stesso endpoint richiede `confirmed=true`, quella
versione e password corrente oppure un ID token Google verificato con challenge
SIGN_IN monouso. Se risorse/revisioni cambiano, occorre rileggere il riepilogo.
Elimina l’account e i dati personali, cancella per tutti le risorse possedute,
rimuove membership/preferenze/inviti dell’account e conserva i contributi su
risorse altrui. L’ultimo amministratore attivo resta protetto. L’endpoint è
assente con il flag collaborativo predefinito: nessun nuovo flusso distruttivo è
abilitato in produzione.

Verifica mirata dei due round (PostgreSQL e mock SMTP/JWT esistenti):

```sh
./gradlew -PbackendOnly :common:compileKotlin :client:compileKotlin :backend:compileKotlin :backend:integrationTest --tests '*SharedResourceIntegrationTest.invitations' --tests '*SharedResourceIntegrationTest.invitationLifecycle' --console=plain
```
