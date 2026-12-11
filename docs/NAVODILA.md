# FarmShare: navodila za zagon

## 1. Firebase (enkrat)

Brez tega koraka se projekt ne prevede, ker manjka `google-services.json`.

1. <https://console.firebase.google.com> → **Add project** (npr. `FarmShare`).
2. **Android** (Add app): package name **`si.farmshare`** → prenesi **`google-services.json`** v mapo **`app/`**.
3. **Authentication** → Sign-in method → vklopi **Email/Password**.
4. **Firestore Database** → Create database → production mode.
5. Firestore → **Rules** → prilepi vsebino [`firestore.rules`](../firestore.rules) → **Publish**. Ob vsaki spremembi pravil jih objavi znova (brez tega beleženje žetve in ocene vrnejo »Dostop zavrnjen«).

Vse deluje na brezplačnem paketu **Spark**.

## 2. Ključ za zemljevid (CARTO)

Ploščice zemljevida zahtevajo brezplačen ključ s <https://carto.com/basemaps>. Dodaj ga v `local.properties` (ta datoteka ni v repozitoriju):

```properties
carto.apiKey=tvoj_ključ
```

Brez ključa je zemljevid prekrit z napisom »API KEY REQUIRED«.

## 3. Zagon

1. Android Studio → **File → Open** → mapa `FarmShare`, počakaj na sinhronizacijo Gradle.
2. Gradle JDK: Java 17 ali 21 (Settings → Build Tools → Gradle).
3. ▶ Run na emulatorju z Google Play (zaradi lokacije) ali na telefonu.

## 4. Struktura projekta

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
docs/                   specifikacija (PDF), slike zaslonov, ta navodila
firestore.rules         varnostna pravila za Cloud Firestore
```

Funkcionalna specifikacija: [README.md](../README.md) (kopija za oddajo: [SPECIFIKACIJA.md](SPECIFIKACIJA.md), PDF: [SPECIFIKACIJA.pdf](SPECIFIKACIJA.pdf)).
