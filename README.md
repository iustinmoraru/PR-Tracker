# PR Tracker

Aplicație Android pentru urmărirea antrenamentelor la sală și a recordurilor personale (PR-uri).
Îți creezi o singură dată antrenamentele, le pornești cu un tap, notezi greutatea și repetările
pentru fiecare serie, iar progresul, recordurile și istoricul se actualizează automat.

![Platformă](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)
![Backend](https://img.shields.io/badge/backend-Firebase-FFCA28)
![Versiune](https://img.shields.io/badge/versiune-1.8.0-informational)

## Cuprins

- [Funcționalități](#funcționalități)
- [Tehnologii](#tehnologii)
- [Arhitectură](#arhitectură)
- [Cerințe](#cerințe)
- [Instalare și rulare](#instalare-și-rulare)
- [Build din linia de comandă](#build-din-linia-de-comandă)
- [Teste](#teste)
- [Permisiuni](#permisiuni)
- [Securitate și date](#securitate-și-date)
- [Depanare](#depanare)
- [Structura proiectului](#structura-proiectului)
- [Licențe](#licențe)

## Funcționalități

### Antrenamente
- **Antrenamentele mele**: șabloane reutilizabile (nume + exerciții, cu numărul de serii și greutatea țintă). Apăsare lungă pe un exercițiu: editare, mutare sus/jos, eliminare.
- **Biblioteca de exerciții** pe categorii (Forță, Priză, Cardio). Se afișează primele 4 exerciții din categorie, iar **Arată mai multe** le deschide pe toate. Un nume nou devine automat un exercițiu personalizat în categoria aleasă. La cardio se notează durata și distanța, nu serii.
- **Antrenament live**: cronometru, greutate și repetări pentru fiecare serie (greutățile pornesc de la cele din sesiunea trecută, iar repetările de atunci apar ca sugestie), adăugare și eliminare de serii.
- **Editare în timpul antrenamentului**: poți adăuga exerciții noi cât timp antrenamentul e în desfășurare (și le poți scoate, dacă le-ai adăugat din greșeală). La final, antrenamentul se salvează cu toate exercițiile, ca și cum l-ai fi editat.
- **Continuitate**: antrenamentul în curs se salvează pe telefon după fiecare modificare, așa că supraviețuiește închiderii aplicației sau repornirii telefonului și se reia din Acasă. După 2 ore fără activitate, cronometrul se oprește la ultima activitate.
- **Finalizare atomică**: antrenamentul și actualizarea șablonului se scriu împreună, într-un singur `WriteBatch` Firestore.

### Progres
- **Acasă**: obiectivul săptămânal, seria de săptămâni active, antrenamentele lunii și istoricul (primele 5, cu „Arată mai multe”).
- **Progres pe luni**: obiectivul lunii, comparația cu luna anterioară, timp total, durata medie, numărul de serii și un calendar cu zilele de antrenament.
- **Recorduri personale**: cel mai bun set pentru fiecare exercițiu (greutate maximă, apoi repetări; la cardio cea mai lungă distanță), cu data și antrenamentul în care a fost atins.

### Deadhang timer
- Mod descrescător (30–90 s) sau crescător, cu pornire întârziată (3/5/10 s) și istoric.
- **Comenzi vocale**: activezi microfonul din tab și spui **„Start timer”** (pornește sau reia) și **„Stop timer”** (pune pe pauză). Merg și „Pornește timer-ul” / „Oprește timer-ul”. Cuvântul „timer” e obligatoriu, ca să nu reacționeze la alte discuții din sală.
- Pornire și pauză prin **scuturarea telefonului** (accelerometru), vibrație și notificare la final. Ecranul rămâne aprins cât timpul curge sau cât ascultă comenzile.

### Cont și setări
- Autentificare cu **Google** (Credential Manager) sau cu **email și parolă**, cu validare.
- Temă luminoasă, întunecată sau a sistemului; obiectiv săptămânal; notificări.
- **Ștergerea contului** împreună cu toate datele.
- Funcționează și **offline** (cache Firestore), cu sincronizare automată când revine conexiunea.

## Tehnologii

| Zonă | Tehnologie |
|---|---|
| Limbaj | Kotlin 2.1, coroutines și `Flow` |
| UI | Jetpack Compose, Material 3, font Manrope |
| Arhitectură | MVVM: Activity → ViewModel (`StateFlow`) → Repository, cu injectare manuală de dependențe (`AppContainer`) |
| Autentificare | Firebase Authentication (Google + email/parolă) |
| Date în cloud | Cloud Firestore, cu reguli de securitate validate pe server |
| Date locale | Jetpack DataStore (setări, notificări, antrenamentul în desfășurare) |
| Protecție API | Firebase App Check (Play Integrity în release, debug token în debug) |
| Senzori și sistem | Accelerometru, `SpeechRecognizer`, vibrații, notificări |
| Build | Gradle Kotlin DSL, version catalog (`gradle/libs.versions.toml`), R8 în release |

## Arhitectură

```
UI (Compose)  ──►  ViewModel (StateFlow)  ──►  Repository  ──►  Firestore / DataStore
     ▲                    │
     └──── stare ◄────────┘
```

- **`data/`**: repository-uri pentru Firestore și DataStore; nu cunosc UI-ul.
- **`domain/`**: logică pură Kotlin (statistici, recorduri, validări), testată unitar.
- **`ui/`**: activități, ecrane Compose și ViewModel-uri; fiecare ecran primește o stare imutabilă și un set de acțiuni.
- **`di/AppContainer`**: creează o singură dată repository-urile și le oferă ViewModel-urilor.

## Cerințe

| Ce | Versiune |
|---|---|
| Android Studio | Ladybug (2024.2) sau mai nou |
| JDK | 17 (cel inclus în Android Studio, `jbr`, este suficient) |
| Android SDK | Platform 35, Build-Tools 35 |
| Dispozitiv / emulator | Android 8.0 (API 26) sau mai nou, cu Google Play Services pentru autentificarea Google |
| Cont Firebase | gratuit (planul Spark ajunge) |

## Instalare și rulare

### 1. Clonează proiectul

```powershell
git clone https://github.com/iustinmoraru/PR-Tracker.git
cd PR-Tracker
```

### 2. Deschide-l în Android Studio

1. **File → Open** și alege folderul `PR-Tracker`.
2. La prima deschidere, Android Studio descarcă Gradle și dependențele (poate dura câteva minute).
3. Dacă cere SDK Platform 35, acceptă instalarea din **SDK Manager**.
4. Verifică în **Settings → Build, Execution, Deployment → Build Tools → Gradle** că *Gradle JDK* este 17 (de ex. *jbr-17*).

Fără Firebase, proiectul compilează și pornește, dar autentificarea și sincronizarea nu funcționează. Pașii de mai jos se fac o singură dată.

### 3. Configurează Firebase

1. Creează un proiect în [Firebase Console](https://console.firebase.google.com).
2. **Add app → Android**, cu package name `com.iustinmoraru.prtracker`.
3. Adaugă amprenta **SHA-1** a cheii de debug (necesară pentru autentificarea Google):
   - în Android Studio: panoul *Gradle* → *Execute Gradle Task* → `signingReport`, apoi copiezi linia `SHA1`;
   - sau din PowerShell:
     ```powershell
     & "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
     ```
4. Descarcă `google-services.json` și pune-l în folderul `app/`. Fișierul este în `.gitignore`: fiecare dezvoltator îl folosește pe al lui.
5. **Authentication → Sign-in method**: activează **Google** și **Email/Password**.
6. **Firestore Database → Create database**, apoi la **Rules** copiază conținutul fișierului [`firestore.rules`](firestore.rules) și apasă *Publish*.
7. **App Check**: înregistrează aplicația cu **Play Integrity**. Pentru rularea din Android Studio (build de debug):
   1. pornește aplicația o dată;
   2. caută în **Logcat** linia `DebugAppCheckProvider: Enter this debug secret into the allow list ...`;
   3. adaugă valoarea în **App Check → Apps → ⋮ → Manage debug tokens**.

   Dacă ai activat *Enforcement* pentru Firestore, fără acest token cererile din debug sunt respinse.

### 4. Rulează aplicația

1. **Sync Project with Gradle Files** (iconița cu elefant din bara de sus).
2. Alege un emulator (*Device Manager → Create device*, cu imagine **Google Play**) sau conectează un telefon cu *USB debugging* activat.
3. Selectează configurația **app** și apasă **Run ▶**.
4. Creează un cont (email și parolă sau Google), apoi un antrenament din **Acasă → Antrenament nou**.

> Comenzile vocale au nevoie de microfon și de un serviciu de recunoaștere vocală (Google). Pe emulator, activează microfonul din *Extended controls → Microphone → Virtual microphone uses host audio input*.

## Build din linia de comandă

Din folderul proiectului, în PowerShell (dacă `java` nu este în `PATH`, setează mai întâi JDK-ul din Android Studio):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
```

APK de debug (rezultatul ajunge în `app/build/outputs/apk/debug/`):

```powershell
.\gradlew.bat assembleDebug
```

Instalare directă pe dispozitivul conectat:

```powershell
.\gradlew.bat installDebug
```

Build de release (minificat cu R8). Pentru a-l instala trebuie semnat cu cheia ta, din **Build → Generate Signed App Bundle / APK** în Android Studio:

```powershell
.\gradlew.bat assembleRelease
```

## Teste

Testele unitare acoperă validările, statisticile, recordurile, cronometrul sesiunii, maparea Firestore, jurnalul de serii și recunoașterea comenzilor vocale.

```powershell
.\gradlew.bat test
```

Raportul HTML se găsește în `app/build/reports/tests/testDebugUnitTest/index.html`.

## Permisiuni

| Permisiune | De ce |
|---|---|
| `INTERNET` | Firebase (autentificare și Firestore) |
| `POST_NOTIFICATIONS` | notificarea de la finalul deadhang-ului (Android 13+) |
| `VIBRATE` | vibrație la final și la comenzile vocale |
| `RECORD_AUDIO` | comenzile vocale ale timer-ului; se cere doar când pornești microfonul din tab |

Accelerometrul și microfonul sunt opționale: aplicația se instalează și pe dispozitive fără ele.

## Securitate și date

- **Reguli Firestore**: fiecare utilizator are acces doar la `users/{uid}`, iar fiecare scriere este validată (câmpuri permise, tipuri, limite).
- **App Check**: Firestore acceptă doar cereri din aplicația reală.
- **Parole**: gestionate de Firebase Auth (stocate doar ca hash); minim 8 caractere, cu literă și cifră.
- **Ștergerea contului** elimină contul și toate datele asociate.
- **Release**: cod micșorat și obfuscat cu R8; backup-ul Android include doar setările.
- **Date locale legate de cont**: antrenamentul în desfășurare nu este vizibil altui cont de pe același telefon, iar notificările se șterg la deconectare.

## Depanare

| Problemă | Soluție |
|---|---|
| `JAVA_HOME is not set` | Setează `JAVA_HOME` la `C:\Program Files\Android\Android Studio\jbr` (vezi [Build din linia de comandă](#build-din-linia-de-comandă)). |
| „Firebase nu este configurat” la autentificare | Lipsește `app/google-services.json`; urmează pasul [Configurează Firebase](#3-configurează-firebase). |
| Autentificarea Google eșuează | Verifică amprenta SHA-1 din Firebase și că dispozitivul are Google Play Services și un cont Google. |
| Datele nu se încarcă (`PERMISSION_DENIED`) | Publică `firestore.rules` și adaugă debug token-ul App Check. |
| Comenzile vocale nu apar | Dispozitivul nu are serviciu de recunoaștere vocală; instalează sau actualizează aplicația Google. |
| Comenzile vocale nu reacționează | Permite accesul la microfon din *Setări → Aplicații → PR Tracker → Permisiuni* și spune comanda clar, cu „timer” la final. |

## Structura proiectului

```
app/src/main/java/com/iustinmoraru/prtracker/
├── PrTrackerApp.kt          # Application: App Check + AppContainer
├── di/                      # AppContainer (injectare manuală de dependențe)
├── data/
│   ├── account/             # ștergerea contului și a datelor
│   ├── auth/                # AuthRepository, erori de autentificare
│   ├── deadhang/            # istoricul deadhang (Firestore)
│   ├── library/             # exerciții predefinite + personalizate
│   ├── routine/             # antrenamentele salvate (șabloane)
│   ├── session/             # antrenamentul în desfășurare (DataStore) + finalizare atomică
│   ├── settings/            # temă, notificări, obiectiv
│   └── workout/             # istoricul antrenamentelor (Firestore)
├── domain/
│   ├── stats/               # statistici lunare, serii de săptămâni, recorduri
│   └── validation/          # validări pentru autentificare și antrenamente
├── notifications/           # canale, notificări și lista de sub clopoțel
├── sensors/                 # ShakeDetector (accelerometru), VoiceCommandListener (voce)
└── ui/
    ├── auth/                # autentificare
    ├── main/                # Acasă, Progres, Profil
    ├── timer/               # deadhang timer
    ├── routine/             # editorul de antrenamente
    ├── session/             # antrenamentul live
    ├── editor/              # foaia de adăugare a exercițiilor
    ├── detail/              # detaliile unui antrenament din istoric
    ├── records/             # recorduri personale
    ├── settings/            # setări
    ├── workout/             # componente comune pentru antrenamente
    ├── common/, components/ # componente UI reutilizabile
    └── theme/               # culori, tipografie, temă luminoasă/întunecată
```

## Licențe

Fontul Manrope este distribuit sub SIL Open Font License 1.1.
