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
