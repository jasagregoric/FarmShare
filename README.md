# FarmShare

Mobilna aplikacija za Android, v kateri kmetije objavijo pridelke še pred žetvijo, kupci pa jih prednaročijo in prevzamejo na kmetiji. Ob manjši žetvi aplikacija manjkajočo količino odšteje od zadnjih naročil in kupce vpraša, ali manjšo količino še želijo.

Seminarska naloga pri predmetu Elektronsko in mobilno poslovanje.

## Dokumentacija

**Funkcionalna specifikacija: [docs/SPECIFIKACIJA.md](docs/SPECIFIKACIJA.md)** (PDF: [docs/SPECIFIKACIJA.pdf](docs/SPECIFIKACIJA.pdf))

Vsebuje uporabniške zgodbe s scenariji, nefunkcionalne zahteve, zaslone, arhitekturo (C4), podatkovni model, zunanje vmesnike, sekvenčne diagrame, stanja naročila, algoritem razdelitve žetve in tabelo sledljivosti.

## Tehnologije

| | |
|---|---|
| Platforma | Android 8.0+ (API 26), ciljni API 35 |
| Jezik in UI | Kotlin, XML pogledi z ViewBinding, Material Design 3 (lasten dizajn sistem, pisava Inter) |
| Zaledje | Firebase Authentication (e-pošta in geslo), Cloud Firestore, Firestore Security Rules |
| Zemljevid | osmdroid s ploščicami CARTO Voyager (OpenStreetMap) |
| Funkcije telefona | kamera, GPS, obvestila, klic, navigacija |
| Jezika | slovenščina (privzeto) in angleščina |

## Nastavitev

### 1. Firebase (enkrat)

Brez tega koraka se projekt ne prevede, ker manjka `google-services.json`.

1. <https://console.firebase.google.com> → **Add project** (npr. `FarmShare`).
2. **Android** (Add app): package name **`si.farmshare`** → prenesi **`google-services.json`** v mapo **`app/`**.
3. **Authentication** → Sign-in method → vklopi **Email/Password**.
4. **Firestore Database** → Create database → production mode.
5. Firestore → **Rules** → prilepi vsebino [`firestore.rules`](firestore.rules) → **Publish**. Ob vsaki spremembi pravil jih objavi znova (brez tega beleženje žetve in ocene vrnejo »Dostop zavrnjen«).

Vse deluje na brezplačnem paketu **Spark**.

### 2. Ključ za zemljevid (CARTO)

Ploščice zemljevida zahtevajo brezplačen ključ s <https://carto.com/basemaps>. Dodaj ga v `local.properties` (ta datoteka ni v repozitoriju):

```properties
carto.apiKey=tvoj_ključ
```

Brez ključa je zemljevid prekrit z napisom »API KEY REQUIRED«.

### 3. Zagon

1. Android Studio → **File → Open** → mapa `FarmShare`, počakaj na sinhronizacijo Gradle.
2. Gradle JDK: Java 17 ali 21 (Settings → Build Tools → Gradle).
3. ▶ Run na emulatorju z Google Play (zaradi lokacije) ali na telefonu.

## Struktura projekta

```
app/src/main/java/si/farmshare/
├── FarmShareApp.kt     zagon: jezik, kanal obvestil, nastavitve zemljevida
├── MainActivity.kt     spodnja navigacija glede na vlogo
├── data/               Models.kt (entitete, stanja), Repo.kt (vsa komunikacija s Firebase)
├── auth/               prijava, registracija
├── buyer/              ponudba, zemljevid, podrobnosti pridelka, stran kmetije
├── farmer/             pridelki, urejanje pridelka in žetev, statistika, profil kmetije
├── ui/                 naročila, profil, seznami, graf
└── util/               oblikovanje, jezik, lokacija, slike, obvestila
docs/                   specifikacija in slike zaslonov
firestore.rules         varnostna pravila za Cloud Firestore
```
