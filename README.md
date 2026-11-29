# NOVA 2.0

Assistente personale Android nativa.

## Stato del progetto
- Applicazione principale: `com.novatwo.assistant`
- Android minimo: API 23
- Build: Android Gradle Plugin 8.7.3, Gradle 8.9, Java 17, Kotlin 2.0.21
- Provider AI: AUTO (Gemini, oppure Groq soltanto se Gemini non è configurato) e selezione manuale. Nessun fallback automatico dopo errori o quote esaurite.
- DeepSeek, OpenAI API e Grok sono disabilitati nella modalità senza addebiti perché non garantiscono un utilizzo gratuito.
- NOVA chiede conferma per la prima richiesta a ciascun provider in ogni sessione; la quota e la fatturazione del progetto restano verificabili solo dal titolare dell'account.
- Chiavi API e memoria conversazioni/note sono conservate localmente e cifrate con Android Keystore.
- Voce italiana Paola: download opzionale di circa 64 MB, soltanto dopo conferma; poi sintesi offline sul dispositivo.
- Riconoscimento vocale italiano con preferenza per il motore offline quando disponibile.
- Collegamenti Google Workspace: schermata OAuth per Gmail, Drive e Calendar; l'autorizzazione reale richiede configurazione dell'app Android (package name e SHA-1) e consenso dell'utente.
- Il runtime vocale nativo ARM64 viene scaricato dal workflow durante la build e non è committato nel repository.

## Build
Il workflow `.github/workflows/android.yml` esegue i test unitari, compila APK e test Android, avvia test strumentali su emulatore API 35 e pubblica l'artefatto `NOVA-2.0-debug-APK` se tutti i passaggi riescono.

## Nota
I test automatici verificano routing senza fallback a pagamento, richiesta Gemini simulata, salvataggio cifrato delle chiavi, avvio dell'app, acquisizione audio, disponibilità del riconoscimento vocale, sintesi italiana Paola e apertura del collegamento Google. L'accesso OAuth reale richiede un account Google e la registrazione SHA-1; le chiamate API reali richiedono le chiavi del titolare e non vengono eseguite dai test. Una prova finale su un dispositivo Android reale resta necessaria per verificare compatibilità del microfono e comportamento audio del modello specifico.
