# Aggiornamenti tra versioni

Ogni cartella raccoglie la procedura e tutte le utility necessarie per passare
da una versione alla successiva. I passaggi specifici di una release restano
insieme alle sue utility, senza distribuirli tra altri script del progetto.

| Da | A | Procedura | Stato |
| --- | --- | --- | --- |
| 2.3.0 | 2.4.0 | [Durata del pasto come preferenza generale](2.3.0-to-2.4.0/README.md) | Preparata; destinazione non ancora pubblicata |
| 2.4.0 | 3.0.0 | [Fondazioni collaborative](2.4.0-to-3.0.0/README.md) | Preparazione interna; collaborazione disabilitata |

Per ogni nuovo aggiornamento usare una cartella `VERSIONE-ORIGINE-to-VERSIONE-DESTINAZIONE/`
con un `README.md` che descriva prerequisiti, ordine delle operazioni, backup,
comandi locali e server, verifiche finali e ripristino. Conservare nella stessa
cartella le utility specifiche e aggiornare questo indice.

Eseguire le procedure in ordine partendo dalla versione realmente installata.
Copiare sul server le cartelle necessarie mantenendo i percorsi sotto la radice
dell’installazione. I comandi vanno eseguiti da quella radice, con il file di
ambiente e il progetto Compose dell’installazione esistente.

Backup, dump e file diagnostici restano fuori dalle cartelle versionate, nei
percorsi locali indicati dalle procedure. La presenza di una guida non significa
che la release sia stata pubblicata o che la migrazione sia già stata eseguita.
