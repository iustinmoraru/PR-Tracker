# PR Tracker

Aplicație Android pentru monitorizarea progresului la sală: îți creezi o dată **rutinele** (antrenamentele tale), le pornești cu un tap, scrii greutatea și repetările pentru fiecare serie, iar la final antrenamentul intră automat în **progresul săptămânal**.

Proiect realizat pentru laboratorul de Calcul Mobil.

## Funcționalități

- **Autentificare** cu Google (Credential Manager) sau cu email și parolă, cu validarea datelor și mesaje de eroare clare.
- **Antrenamentele mele**: antrenamente reutilizabile (nume + exerciții cu numărul de serii și greutatea țintă), create o singură dată.
- **Exerciții pe categorii** (Forță, Priză, Cardio): pe lângă cele predefinite, un exercițiu nou scris de tine e salvat automat în categoria lui. La cardio nu există serii sau greutate, ci durată și distanță.
- **Antrenament live**: pornești o rutină, cronometrul măsoară durata, iar pentru fiecare serie scrii **greutatea și repetările** (ex. 60×10, 65×8, 70×6; greutățile pornesc de la cele de data trecută, repetările de data trecută apar ca sugestie). Poți adăuga sau scoate serii și restrânge seriile unui exercițiu (tap pe titlul lui).
  - Antrenamentul în curs se **salvează pe telefon după fiecare modificare**: poți ieși din ecran, închide aplicația sau reporni telefonul, apoi îl continui din Acasă (bannerul „În desfășurare · Continuă”). Dacă un antrenament e uitat (2 ore fără nicio activitate), cronometrul se oprește la ultima activitate și, la revenire, continuă de acolo, fără orele pierdute.
  - La **Finalizează**, antrenamentul (cu ora de început și de final și legătura cu rutina) și actualizarea rutinei se scriu **atomic**, într-un singur `WriteBatch` Firestore; opțional, rutina păstrează seriile de azi pentru data viitoare.
- **Acasă**: rutinele tale (butonul verde = start, apăsare lungă = meniu), inel pentru obiectivul săptămânal, serie de săptămâni active, antrenamente în luna curentă, istoric.
- **Istoric**: ultimele 5 antrenamente, cu „Arată mai multe” pentru rest; tap deschide detaliile (doar citire), de unde se pot șterge sau salva ca rutină.
- **Progres pe luni**: comuți între luni cu săgețile (înapoi până la primul antrenament). Pentru luna aleasă vezi antrenamentele finalizate din obiectivul lunii (obiectivul săptămânal × săptămânile lunii) și diferența față de luna dinainte, timpul total, durata medie și seriile, un calendar al lunii cu zilele de antrenament încercuite în culoarea aplicației și lista antrenamentelor.
- **Recorduri personale**: din Progres, cardul „Recorduri personale” deschide un ecran cu cel mai bun set la fiecare exercițiu făcut vreodată (cea mai mare greutate, la egalitate mai multe repetări; la cardio cea mai lungă distanță), grupate pe Forță / Priză / Cardio, cu data și antrenamentul în care a fost atins.
- **Notificări**: clopoțelul deschide lista notificărilor primite (păstrate pe telefon, maxim 50, cu „Șterge tot”), plus stadiul obiectivului săptămânal; punctul roșu apare doar când există notificări necitite.
- **Deadhang timer**: descrescător (30–90 s) sau crescător, cu pornire întârziată (3/5/10 s), pornit/oprit și prin **scuturarea telefonului** (accelerometru), cu vibrație, notificare și **istoric** (cel mai lung deadhang, lista recentă).
- **Temă**: implicit urmează tema dispozitivului; din *Profil → Setări* se poate alege Luminoasă sau Întunecată.
- Funcționează și **offline** (cache Firestore), cu sincronizare automată.

## Cum acoperă baremul

| Criteriu | Implementare |
|---|---|
| Autentificare și validare | `LoginActivity`, `AuthRepository`, `AuthValidator` (+ teste unitare) |
| Evenimente UI | click, long click (meniu contextual pe rutine și exerciții), introducerea repetărilor pe serii (text), scuturare (senzor), vibrație, notificări |
| Minim două activități | `LoginActivity`, `MainActivity`, `RoutineEditorActivity`, `ActiveWorkoutActivity`, `WorkoutDetailActivity`, `PersonalRecordsActivity`, `SettingsActivity` |
| Meniu funcțional | meniul de opțiuni din header, meniul contextual (long press), meniul ⋮ din detalii, bara de navigare |
| Stocare date | Cloud Firestore (cloud, scrieri atomice cu `WriteBatch`) + DataStore (local: setări și antrenamentul în desfășurare) |
| Design și UX | design Figma, temă luminoasă/întunecată, stări de încărcare/gol/eroare, confirmări, snackbar-uri |
| Cod curat și modularitate | MVVM, pachete `data` / `domain` / `ui`, repository-uri, KDoc |
| Bonus | autentificare Google + senzor (accelerometru) |

## Tehnologii

| Zonă | Tehnologie |
|---|---|
| Limbaj | Kotlin 2.1 |
| UI | Jetpack Compose + Material 3 (design din Figma, font Manrope) |
| Arhitectură | MVVM: Activity → ViewModel (StateFlow) → Repository, cu dependency injection manual (`AppContainer`) |
| Autentificare | Firebase Authentication: Google (Credential Manager) și email/parolă |
| Stocare cloud | Cloud Firestore |
| Stocare locală | Jetpack DataStore (tema aleasă, notificări, obiectiv, antrenamentul în desfășurare) |
| Build | Gradle Kotlin DSL + version catalog (`gradle/libs.versions.toml`) |

## Structura proiectului

```
app/src/main/java/com/iustinmoraru/prtracker/
├── PrTrackerApp.kt          # Application: creează AppContainer
├── di/                      # AppContainer (dependency injection manual)
├── data/                    # surse de date: Firebase, DataStore
│   ├── auth/                # AuthRepository, erori de autentificare
│   ├── deadhang/            # istoricul deadhang (Firestore)
│   ├── library/             # exerciții predefinite + personalizate (Firestore)
│   ├── routine/             # rutine + RoutineRepository (Firestore)
│   ├── session/             # antrenamentul în desfășurare (DataStore) + finalizare atomică
│   ├── settings/            # SettingsRepository (temă, notificări, obiectiv)
│   └── workout/             # antrenamente + WorkoutRepository (Firestore)
├── domain/                  # logică pură Kotlin, testată unitar
│   ├── stats/               # rezumatul pe lună, obiectivul lunar, serii de săptămâni, recorduri personale
│   └── validation/          # validări pentru autentificare și antrenamente
├── notifications/           # AppNotifier (canale + notificări) și NotificationLog (lista de sub clopoțel)
├── sensors/                 # ShakeDetector (accelerometru)
└── ui/                      # activități, ecrane Compose, ViewModel-uri
    ├── auth/                # LoginActivity (Google + email/parolă)
    ├── main/                # MainActivity: Acasă, Progres, Profil
    ├── timer/               # Deadhang timer
    ├── routine/             # RoutineEditorActivity + cardul de rutină
    ├── session/             # ActiveWorkoutActivity (antrenament live)
    ├── editor/              # foaia de exerciții și componente comune ale editorului
    ├── detail/              # WorkoutDetailActivity
    ├── settings/            # SettingsActivity (temă, notificări)
    ├── workout/             # componente comune pentru antrenamente
    ├── common/              # ThemedActivity, formatare
    ├── components/          # componente UI reutilizabile
    └── theme/               # culori, tipografie, tema luminoasă/întunecată
```

## Configurare Firebase (o singură dată)

Proiectul compilează și fără Firebase, dar autentificarea și sincronizarea au nevoie de el.

1. Intră pe [console.firebase.google.com](https://console.firebase.google.com) și creează un proiect.
2. **Add app → Android**, cu package name `com.iustinmoraru.prtracker`.
3. Adaugă amprenta **SHA-1** a cheii de debug (necesară pentru Google Sign-In). Cea mai simplă variantă: în Android Studio,
   panoul *Gradle* (dreapta) → iconița de terminal (*Execute Gradle Task*) → scrie `signingReport` → Enter, și copiezi linia `SHA1`.
   Din PowerShell, folosind `keytool` din JDK-ul inclus în Android Studio:
   ```powershell
   & "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
   ```
4. Descarcă `google-services.json` și pune-l în folderul `app/`.
5. **Authentication → Sign-in method**: activează **Google** și **Email/Password**.
6. **Firestore Database → Create database**, apoi la *Rules* copiază conținutul fișierului `firestore.rules` din proiect.
7. Dă *Sync Project with Gradle Files* în Android Studio și rulează aplicația.

> `google-services.json` nu conține secrete (cheile Firebase pentru Android sunt publice prin design), deci poate fi pus în repository, ca să poată compila oricine proiectul.

## Securitate

- **Reguli Firestore** (`firestore.rules`): fiecare utilizator ajunge doar la datele lui (`users/{uid}`), doar colecțiile folosite de aplicație sunt accesibile, iar fiecare scriere e validată (câmpuri permise, tipuri, limite). Se publică din consolă: Firestore Database → Rules.
- **App Check**: cererile către Firestore poartă un token care dovedește că vin din aplicația reală (Play Integrity în release, debug token în debug).
- **Autentificare**: Firebase Auth (parolele sunt stocate doar ca hash de Firebase); la înregistrare parola trebuie să aibă minim 8 caractere, cu literă și cifră.
- **Ștergerea contului** din Profil șterge contul și toate datele (GDPR).
- **Build release** cu R8 (cod micșorat și obfuscat); backup-ul Android include doar setările.
- Datele de pe telefon sunt legate de cont: antrenamentul în desfășurare nu e vizibil altui cont de pe același telefon, iar lista de notificări se șterge la ieșirea din cont.

## Rulare

Deschide folderul proiectului în Android Studio și apasă **Run**. minSdk 26 (Android 8.0), targetSdk 35.

Testele unitare: `gradlew test`.

## Licențe

Fontul Manrope este distribuit sub SIL Open Font License 1.1.
