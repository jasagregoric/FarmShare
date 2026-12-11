# FarmShare: funkcionalna specifikacija

| | |
|---|---|
| **Člani** | Jaša Gregorič, Gregor Gegič |
| **Repozitorij** | <https://github.com/jasagregoric/FarmShare> |
| **Platforma in orodja** | Android 8.0+ (API 26–35), Kotlin, XML pogledi z ViewBinding, Material Design 3, Firebase (Authentication, Cloud Firestore), osmdroid + CARTO, Android Studio, Gradle |
| **Različica dokumenta** | 1.0, 11. 12. 2026 |

**PDF:** [docs/SPECIFIKACIJA.pdf](docs/SPECIFIKACIJA.pdf) · **Navodila za zagon:** [docs/NAVODILA.md](docs/NAVODILA.md)

---

## 1. Uvod

### 1.1 Namen

Manjše kmetije vnaprej težko ocenijo, koliko pridelka bodo prodale, kupci pa ne vedo, kaj bo pri bližnjih kmetijah na voljo in kdaj. FarmShare je mobilna aplikacija, v kateri kmet objavi pridelek še pred žetvijo, kupci pa ga prednaročijo in prevzamejo na kmetiji. Ko je žetev manjša od načrtovane, aplikacija manjkajočo količino pravično odšteje od zadnjih naročil in kupce vpraša, ali manjšo količino še želijo.

### 1.2 Uporabniki

| Vloga | Opis |
|---|---|
| Kupec | Prebivalec, ki želi lokalno hrano. Poišče pridelke bližnjih kmetij (tudi na zemljevidu), jih prednaroči, spremlja stanje naročila in po prevzemu kmetijo oceni. |
| Kmet | Lastnik kmetije, ki želi pridelek prodati vnaprej. Uredi profil kmetije z lokacijo, objavlja pridelke s sliko, ceno in količino, potrjuje naročila, zabeleži dejansko žetev in spremlja prodajo. |

Vlogo uporabnik izbere ob registraciji in je kasneje ne more zamenjati.

### 1.3 Obseg

**Aplikacija omogoča:**

- registracijo in prijavo z e-pošto in geslom, z vlogo kupca ali kmeta,
- profil kmetije z lokacijo (GPS ali iz naslova), ki je vidna na zemljevidu,
- objavo pridelkov s fotografijo (kamera ali galerija), ceno, enoto, količino in datumom žetve,
- iskanje po ponudbi, filter po kategoriji in razvrščanje po razdalji od uporabnika,
- zemljevid kmetij s predogledom ponudbe in navodili za pot,
- prednaročilo z zaščito pred prodajo več, kot je na voljo,
- upravljanje stanja naročil (oddano, potrjeno, pripravljeno, prevzeto, zavrnjeno, preklicano),
- obvestila na telefonu ob novem naročilu in ob spremembi stanja,
- beleženje dejanske žetve: ob manjši žetvi se zmanjšajo najnovejša naročila in kupci odločijo, ali jih še želijo,
- prodajo že pobranega pridelka (naročilo za takojšen prevzem),
- popravek zabeležene žetve,
- ocenjevanje kmetij (1–5 zvezdic in komentar) po prevzemu,
- statistiko prodaje za kmeta (po mesecih in najbolj naročeni pridelki),
- slovenski (privzeto) in angleški jezik.

**Izven obsega** (v tej različici aplikacija tega ne dela):

- spletnega plačila: kupec plača ob prevzemu na kmetiji,
- obvestil, ko je aplikacija popolnoma zaprta (potrebna bi bila Firebase Cloud Messaging in Cloud Functions, ki zahtevata plačljiv paket Blaze),
- klepeta med kupcem in kmetom: kupec kmeta pokliče s gumbom »Pokliči«,
- dostave na dom,
- različice za iOS in spletne različice.

### 1.4 Slovar pojmov

| Pojem | Pomen v tej aplikaciji |
|---|---|
| Pridelek | Ena ponudba kmeta (npr. »Krompir, 0,90 €/kg, 1000 kg, žetev 15. 6. 2027«). V bazi zbirka `products`. |
| Prednaročilo | Naročilo pridelka, ki še ni pobran. Prevzem je na predviden datum žetve. |
| Pobran pridelek | Pridelek, za katerega je žetev zabeležena ali je bil objavljen kot »Že pobrano«. Kupci ga naročijo za takojšen prevzem (»Naroči zdaj«). |
| Skupna količina | Količina, ki jo kmet ponuja. Pred žetvijo je to načrtovana količina, po žetvi dejanska. |
| Naročena količina | Vsota količin vseh naročil, ki še rezervirajo pridelek (oddano, potrjeno, zmanjšano, pripravljeno). |
| Na voljo | Skupna količina − naročena količina. Kupec ne more naročiti več. |
| Zabeleži žetev | Kmetov vnos dejansko pobrane količine. Če je manjša od naročene, se sproži razdelitev (8.5). |
| Zmanjšano naročilo | Naročilo, ki mu je bila zaradi manjše žetve zmanjšana količina. Kupec ga sprejme ali zavrne. |
| Ocena kmetije | 1–5 zvezdic in neobvezen komentar, ki ga kupec da enkrat za vsako prevzeto naročilo. |

---

## 2. Funkcionalne zahteve

**Prioritete (MoSCoW):** **Must**: brez tega aplikacija nima smisla, mora delovati na zagovoru. **Should**: pomembno, naredite, če je le mogoče. **Could**: dobrodošlo, če ostane čas. **Won't**: zavestno izpuščeno.

Besedila v narekovajih so dejanska besedila aplikacije v slovenščini.

### US-01: Registracija

**Kot** nov uporabnik **želim** ustvariti račun kot kupec ali kmet, **da** lahko naročam ali prodajam pridelke.

**Prioriteta:** Must

```gherkin
Scenario: uspešna registracija kmeta
  Given sem na zaslonu »Registracija«
  When izberem »Kmet«, vpišem ime, veljaven e-naslov, telefon in dvakrat enako geslo s 6 ali več znaki ter tapnem »Registracija«
  Then se izpiše »Račun je ustvarjen.«
  And odpre se glavni zaslon z zavihki »Pridelki«, »Naročila«, »Statistika«, »Kmetija«, »Profil«
  And v bazi obstaja prazna kmetija z imenom »Kmetija ‹ime›«

Scenario: gesli se ne ujemata
  Given sem na zaslonu »Registracija«
  When v polje »Ponovi geslo« vpišem drugačno geslo kot v polje »Geslo (vsaj 6 znakov)« in tapnem »Registracija«
  Then se pod poljem izpiše »Gesli se ne ujemata«
  And račun se ne ustvari

Scenario: prekratko geslo ali neveljaven e-naslov
  Given sem na zaslonu »Registracija«
  When vpišem e-naslov »ana@« ali geslo »12345« in tapnem »Registracija«
  Then se izpiše »Neveljaven e-poštni naslov« oziroma »Geslo mora imeti vsaj 6 znakov«
```

### US-02: Prijava in odjava

**Kot** uporabnik **želim** prijavo z e-pošto in geslom, **da** pridem do svojih naročil ali pridelkov z vsake naprave.

**Prioriteta:** Must

```gherkin
Scenario: uspešna prijava kupca
  Given imam račun kupca in sem na zaslonu »Prijava«
  When vpišem e-naslov in geslo ter tapnem »Prijava«
  Then se odpre glavni zaslon z zavihki »Ponudba«, »Zemljevid«, »Naročila«, »Profil«
  And ob naslednjem zagonu aplikacije sem še vedno prijavljen

Scenario: napačno geslo
  Given sem na zaslonu »Prijava«
  When vpišem napačno geslo in tapnem »Prijava«
  Then se pod geslom izpiše »Prijava ni uspela.« in razlog, ki ga vrne Firebase

Scenario: prazno polje
  Given sem na zaslonu »Prijava«
  When pustim e-pošto prazno in tapnem »Prijava«
  Then se izpiše »Obvezno polje«
```

### US-03: Profil kmetije z lokacijo

**Kot** kmet **želim** vpisati podatke o kmetiji in njeno lokacijo, **da** me kupci najdejo na zemljevidu in vedo, kam priti po pridelek.

**Prioriteta:** Must

```gherkin
Scenario: lokacija s trenutnim položajem
  Given sem kmet na zavihku »Kmetija« in sem na kmetiji
  When tapnem »Trenutna lokacija«, dovolim dostop do lokacije in tapnem »Shrani«
  Then se izpiše »Lokacija: 46.39021, 15.57322« (koordinate naprave) in »Shranjeno.«
  And ime in lokacija kmetije se prepišeta v vse moje pridelke

Scenario: lokacija iz naslova, ki ne obstaja
  Given sem na zavihku »Kmetija«
  When vpišem naslov »xyzxyz 999« in tapnem »Iz naslova«
  Then se izpiše »Naslova ni bilo mogoče najti.«

Scenario: zavrnjeno dovoljenje za lokacijo
  Given dovoljenja za lokacijo še nisem dal
  When tapnem »Trenutna lokacija« in dovoljenje zavrnem
  Then se izpiše »Brez dovoljenja za lokacijo razdalje niso na voljo.«
  And lokacijo lahko še vedno določim z »Iz naslova«
```

### US-04: Objava pridelka

**Kot** kmet **želim** objaviti pridelek s fotografijo, ceno, količino in datumom žetve, **da** ga kupci lahko prednaročijo.

**Prioriteta:** Must

```gherkin
Scenario: objava s fotografijo s kamere
  Given sem na zavihku »Pridelki«
  When tapnem »Dodaj pridelek«, tapnem »Fotografiraj« in posnamem sliko, izpolnim ime, kategorijo, ceno 0,90 €, enoto »kg«, skupno količino 1000 in datum žetve ter tapnem »Objavi pridelek«
  Then se izpiše »Pridelek je objavljen.«
  And pridelek se pri kupcih pojavi na zavihku »Ponudba« z oznako »Žetev: ‹datum›« in »na voljo 1000 kg«

Scenario: manjkajoča cena
  Given urejam nov pridelek
  When pustim ceno prazno in tapnem »Objavi pridelek«
  Then se pod ceno izpiše »Vnesi veljavno ceno« in pridelek se ne objavi

Scenario: zmanjšanje količine pod naročeno
  Given kupci so že naročili 720 kg mojega pridelka
  When skupno količino spremenim na 500 in tapnem »Shrani«
  Then se izpiše »Ne more biti manj od že naročenih 720 kg.«
```

### US-05: Pregled in iskanje ponudbe

**Kot** kupec **želim** iskati po ponudbi, filtrirati po kategoriji in razvrstiti po razdalji, **da** hitro najdem pridelek v bližini.

**Prioriteta:** Must

```gherkin
Scenario: iskanje in najbližje kmetije
  Given sem kupec na zavihku »Ponudba« in dovolil sem dostop do lokacije
  When vpišem »krompir« in vključim »Najbližje«
  Then vidim samo pridelke, ki imajo »krompir« v imenu, opisu ali imenu kmetije, razvrščene od najbližjega
  And pri vsakem piše razdalja, npr. »Kmetija Novak · ★ 4,6 (8) · 3,2 km«

Scenario: ni zadetkov
  Given sem na zavihku »Ponudba«
  When vpišem »ananas«
  Then se izpiše »Ni pridelkov, ki ustrezajo iskanju.«

Scenario: brez dovoljenja za lokacijo
  Given dovoljenja za lokacijo nisem dal
  When vključim »Najbližje« in dovoljenje zavrnem
  Then se izpiše »Brez dovoljenja za lokacijo razdalje niso na voljo.« in »Najbližje« se izključi
```

### US-06: Zemljevid kmetij

**Kot** kupec **želim** videti kmetije na zemljevidu, **da** izberem tisto, ki mi je po poti.

**Prioriteta:** Should

```gherkin
Scenario: predogled kmetije
  Given sem na zavihku »Zemljevid«
  When tapnem oznako kmetije
  Then se oznaka obarva oranžno in spodaj se odpre kartica z imenom, oceno, številom pridelkov, razdaljo in seznamom pridelkov s cenami
  And gumb »Odpri kmetijo« odpre stran kmetije, »Navodila za pot« pa aplikacijo z zemljevidi

Scenario: kmetija brez lokacije
  Given kmetija nima določene lokacije
  When odprem zavihek »Zemljevid«
  Then te kmetije na zemljevidu ni, njeni pridelki pa so še vedno na zavihku »Ponudba«

Scenario: največja pomanjšava
  Given sem na zavihku »Zemljevid«
  When zemljevid pomanjšam do konca
  Then je svet prikazan samo enkrat in zapolni zaslon (brez ponovitev levo in desno)
```

### US-07: Prednaročilo

**Kot** kupec **želim** prednaročiti določeno količino pridelka, **da** imam pridelek rezerviran do prevzema.

**Prioriteta:** Must

```gherkin
Scenario: uspešno prednaročilo
  Given pridelek »Krompir« ima na voljo 280 kg po 0,90 €/kg
  When vpišem količino 20, tapnem »Oddaj prednaročilo« in v potrditvenem oknu še enkrat »Oddaj prednaročilo«
  Then se odpre okno »Naročilo oddano«
  And pri pridelku piše »na voljo 260 kg«, pri kmetu pa novo naročilo s stanjem »Oddano«

Scenario: več, kot je na voljo
  Given pridelek ima na voljo 280 kg
  When vpišem 300 in tapnem »Oddaj prednaročilo«
  Then se pod količino izpiše »Na voljo je samo še 280 kg.« in naročilo se ne odda

Scenario: dva kupca hkrati naročita zadnjo količino
  Given pridelek ima na voljo 10 kg in dva kupca hkrati naročita po 10 kg
  When oba potrdita naročilo
  Then uspe samo prvo; drugi dobi sporočilo »Na voljo je samo še 0 kg.«

Scenario: razprodano
  Given naročena količina je enaka skupni
  When odprem pridelek
  Then je gumb »Razprodano« onemogočen
```

### US-08: Kmet upravlja naročila

**Kot** kmet **želim** naročila potrditi ali zavrniti in označiti, ko so pripravljena in prevzeta, **da** kupci vedo, kdaj priti.

**Prioriteta:** Must

```gherkin
Scenario: potrditev do prevzema
  Given imam naročilo s stanjem »Oddano«
  When tapnem »Potrdi« in v oknu »Spremenim naročilo »Krompir« v stanje »Potrjeno«?« izberem »Da«
  Then ima naročilo stanje »Potrjeno« in gumb »Pripravljeno«, nato »Prevzeto«
  And kupec dobi obvestilo »Krompir: Potrjeno«

Scenario: zavrnitev vrne količino
  Given naročilo za 20 kg ima stanje »Oddano«
  When tapnem »Zavrni« in potrdim
  Then ima naročilo stanje »Zavrnjeno« in pri pridelku je na voljo 20 kg več
```

### US-09: Kupec spremlja in prekliče naročilo

**Kot** kupec **želim** videti stanje svojih naročil in jih preklicati, dokler niso pripravljena, **da** se lahko premislim.

**Prioriteta:** Must

```gherkin
Scenario: obvestilo o spremembi stanja
  Given imam naročilo s stanjem »Potrjeno« in aplikacija je v ozadju
  When kmet naročilo označi kot »Pripravljeno«
  Then dobim obvestilo na telefonu »Krompir: Pripravljeno za prevzem«
  And tap na obvestilo odpre zavihek »Naročila«

Scenario: preklic
  Given imam naročilo s stanjem »Oddano« ali »Potrjeno«
  When tapnem »Prekliči naročilo« in potrdim
  Then ima naročilo stanje »Preklicano«, količina se vrne v ponudbo, kmet dobi obvestilo »Naročilo preklicano«

Scenario: zavrnjeno dovoljenje za obvestila
  Given na Androidu 13+ sem zavrnil dovoljenje za obvestila
  When se stanje naročila spremeni
  Then obvestila ni, novo stanje pa vidim na zavihku »Naročila«
```

### US-10: Beleženje manjše žetve

**Kot** kmet **želim** zabeležiti, koliko sem dejansko pobral, **da** se manjkajoča količina pravično odšteje od zadnjih naročil in kupci o tem izvejo.

**Prioriteta:** Should

```gherkin
Scenario: žetev 1800 kg namesto 2000 kg
  Given načrtoval sem 2000 kg in kupci A (800 kg), B (700 kg) in C (500 kg, najnovejše) so naročili vse
  When tapnem »Zabeleži žetev«, vpišem 1800 in potrdim opozorilo »Pobral si 200 kg manj, kot je bilo naročeno …«
  Then se izpiše »Manjkalo je 200 kg. Zmanjšana naročila (kupec mora potrditi): 1 …«
  And naročilo C ima 300 kg in stanje »Zmanjšano – potreben odgovor«, A in B sta nespremenjena
  And kupec C dobi obvestilo »Krompir: manjši pridelek«

Scenario: žetev večja od naročil
  Given naročeno je 900 kg od načrtovanih 1000 kg
  When zabeležim žetev 1000
  Then se izpiše »Vsa naročila je mogoče izpolniti. 100 kg je zdaj v prodaji.«
  And pridelek ima oznako »Na voljo takoj«

Scenario: varnostna pravila niso objavljena
  Given v Firebase konzoli so stara varnostna pravila
  When zabeležim žetev
  Then se izpiše »Dostop zavrnjen. V Firebase konzoli (Firestore Database → Rules) objavi posodobljeni firestore.rules in poskusi znova.«
```

### US-11: Odgovor na zmanjšano naročilo

**Kot** kupec **želim** sprejeti ali zavrniti zmanjšano naročilo, **da** se sam odločim, ali mi manjša količina ustreza.

**Prioriteta:** Should

```gherkin
Scenario: sprejem
  Given moje naročilo ima stanje »Zmanjšano – potreben odgovor« in sporočilo »Pridelek je bil manjši od pričakovanega. Kmet ti lahko ponudi le 300 kg namesto 500 kg. Ga še želiš?«
  When tapnem »Sprejmi« in potrdim
  Then ima naročilo stanje »Potrjeno« s 300 kg in kmet dobi obvestilo »Zmanjšano naročilo sprejeto«

Scenario: zavrnitev
  Given moje naročilo ima stanje »Zmanjšano – potreben odgovor«
  When tapnem »Zavrni« in potrdim
  Then ima naročilo stanje »Preklicano« in 300 kg gre nazaj v prodajo
```

### US-12: Prodaja že pobranega pridelka

**Kot** kmet **želim** objaviti pridelek, ki ga že imam, **da** ga kupci naročijo za takojšen prevzem.

**Prioriteta:** Should

```gherkin
Scenario: objava pobranega pridelka
  Given dodajam nov pridelek
  When vključim »Že pobrano – prodaj takoj« in objavim
  Then ima pridelek pri kupcih oznako »● Na voljo takoj« in gumb »Naroči zdaj« namesto »Oddaj prednaročilo«

Scenario: datum v prihodnosti
  Given stikalo »Že pobrano – prodaj takoj« je vključeno
  When odprem izbiro datuma
  Then lahko izberem samo današnji ali pretekli dan
```

### US-13: Popravek žetve

**Kot** kmet **želim** popraviti napačno zabeleženo žetev, **da** kupci zaradi tipkarske napake ne izgubijo naročil.

**Prioriteta:** Could

```gherkin
Scenario: popravek navzgor
  Given zabeležil sem 1800 kg namesto 2000 kg in naročilo C je zmanjšano s 500 na 300 kg
  When tapnem »Popravi žetev« in vpišem 2000
  Then naročilo C spet ima 500 kg in stanje »Potrjeno«
  And izpiše se »Naročil, ki so dobila količino nazaj: 1.«

Scenario: popravek navzdol
  Given zabeležena žetev je 2000 kg in naročeno je vse
  When popravim na 1500
  Then se zmanjšajo oziroma zavrnejo najnovejša naročila za skupaj 500 kg (pravilo 8.5)
```

### US-14: Ocena kmetije

**Kot** kupec **želim** po prevzemu oceniti kmetijo, **da** drugi kupci vedo, kateri kmetiji zaupati.

**Prioriteta:** Should

```gherkin
Scenario: ocena po prevzemu
  Given moje naročilo ima stanje »Prevzeto« in ga še nisem ocenil
  When tapnem »Oceni kmetijo«, izberem 4 zvezdice, napišem komentar in tapnem »Pošlji oceno«
  Then se izpiše »Hvala za oceno!« in pri naročilu »Tvoja ocena: ★★★★☆«
  And povprečje kmetije se posodobi na seznamu ponudbe, na zemljevidu in na strani kmetije (zavihek »Ocene«)

Scenario: brez zvezdic
  Given odprto je okno za oceno
  When tapnem »Pošlji oceno«, ne da bi izbral zvezdice
  Then napis »Tapni zvezdico« se obarva rdeče in okno ostane odprto

Scenario: ponovna ocena istega naročila
  Given naročilo sem že ocenil
  When odprem zavihek »Naročila«
  Then gumba »Oceni kmetijo« pri tem naročilu ni; tudi neposreden zapis v bazo varnostna pravila zavrnejo
```

### US-15: Statistika prodaje

**Kot** kmet **želim** videti prodajo po mesecih in najbolj naročene pridelke, **da** naslednjo sezono bolje načrtujem.

**Prioriteta:** Could

```gherkin
Scenario: graf po mesecih
  Given imam naročila v zadnjih šestih mesecih
  When odprem zavihek »Statistika«
  Then vidim skupno vrednost prevzetih naročil, število naročil in povprečno oceno
  And stolpčni graf za zadnjih 6 mesecev (modro »Prevzeto«, oranžno »Odprta naročila«); tap na stolpec pokaže vrednosti
  And seznam največ 5 pridelkov z najvišjo vrednostjo naročil

Scenario: brez naročil
  Given nimam še nobenega naročila
  When odprem zavihek »Statistika«
  Then se izpiše »Še ni naročil – statistika se prikaže, ko kupci začnejo naročati.«
```

### US-16: Jezik aplikacije

**Kot** uporabnik **želim** aplikacijo uporabljati v slovenščini ali angleščini, **da** jo razumem ne glede na jezik telefona.

**Prioriteta:** Could

```gherkin
Scenario: privzeto slovenščina
  Given telefon je nastavljen na angleščino in aplikacijo zaženem prvič
  When se odpre zaslon »Prijava«
  Then so vsi napisi v slovenščini (»Prijava«, »Nimaš računa? Registriraj se«)

Scenario: preklop v angleščino
  Given sem na zaslonu »Prijava« ali v »Profil«
  When tapnem »English«
  Then se zaslon takoj prikaže v angleščini, cene kot »€12.50«, datumi kot »5 Dec 2026«
  And po ponovnem zagonu aplikacija ostane v angleščini
```

### Won't (zavestno izpuščeno)

- Spletno plačilo: zahteva ponudnika plačil in pogodbo; za lokalni prevzem zadošča plačilo ob prevzemu.
- Obvestila pri zaprti aplikaciji: Firebase Cloud Functions za pošiljanje obvestil zahtevajo plačljiv paket Blaze.
- Klepet med kupcem in kmetom: za dogovor zadošča klic iz aplikacije.
- Več fotografij na pridelek in Firebase Storage: slike so v Base64 v dokumentu Firestore, ki je omejen na 1 MB.
- Termini prevzema in potrditev prevzema s kodo QR: prevzem poteka na predviden datum žetve po dogovoru.

---

## 3. Nefunkcionalne zahteve

| Oznaka | Kategorija | Zahteva | Kako preverimo |
|---|---|---|---|
| NFR-01 | Zmogljivost | Seznam »Ponudba« s 50 pridelki se po prijavi prikaže v manj kot 2 s na emulatorju Pixel 9a prek Wi-Fi. | Ročno merjenje od tapa »Prijava« do prikaza seznama, 3 ponovitve. |
| NFR-02 | Zmogljivost | Fotografija pridelka se pred shranjevanjem pomanjša na največ 800 px po daljši stranici (JPEG, kakovost 70 %), tako da je dokument pridelka manjši od 1 MB (omejitev Firestore). | Pregled velikosti polja `imageBase64` v Firebase konzoli po objavi fotografije s kamere. |
| NFR-03 | Zanesljivost (konsistentnost) | Naročena količina pridelka nikoli ne preseže skupne, tudi ko več kupcev naroča hkrati: naročilo se odda v transakciji Firestore. | Scenarij »dva kupca hkrati naročita zadnjo količino« (US-07) na dveh napravah. |
| NFR-04 | Zanesljivost | Brez omrežja aplikacija prikaže zadnje naložene podatke iz lokalnega predpomnilnika Firestore. Oddaja naročila in beleženje žetve (transakciji) brez omrežja ne uspeta in prikaže se sporočilo o napaki; nič se ne zapiše napol. | Letalski način na emulatorju: odpri »Ponudba« in poskusi oddati naročilo. |
| NFR-05 | Varnost (MASVS-AUTH) | Do podatkov imajo dostop samo prijavljeni uporabniki. Firestore Security Rules ([`firestore.rules`](firestore.rules)) dovolijo: kmet ureja samo svojo kmetijo in pridelke; kupec naročilu spremeni samo stanje; oceno lahko da samo kupec prevzetega naročila, enkrat. | Rules Playground v Firebase konzoli: poskus zapisa tuje kmetije in druge ocene istega naročila mora biti zavrnjen. |
| NFR-06 | Varnost (MASVS-NETWORK) | Vsa komunikacija s Firebase in s strežnikom ploščic CARTO poteka prek HTTPS. | Pregled naslovov v kodi (`https://`) in Network Inspector v Android Studiu. |
| NFR-07 | Varnost (MASVS-STORAGE) | Geslo se na napravi ne shranjuje (Firebase Auth hrani samo žeton). Ključ API za CARTO ni v repozitoriju: bere se iz `local.properties`, ki je v `.gitignore`. | Pregled `SharedPreferences` na napravi in `git ls-files`. |
| NFR-08 | Dostopnost | Vse dotikalne površine so velike vsaj 48 × 48 dp. Kontrast besedila je vsaj 4,5 : 1 (WCAG 2.2 AA). Stanje naročila ni prikazano samo z barvo, vedno je tudi napisano. | Accessibility Scanner na zaslonih iz poglavja 4. |
| NFR-09 | Združljivost | Aplikacija deluje na Androidu 8.0 (API 26) in novejših; ciljni API je 35 (Android 15). | Zagon na emulatorju z API 26 in na emulatorju Pixel 9a z najnovejšim Androidom. |
| NFR-10 | Prenosljivost (lokalizacija) | Vsa besedila so v virih (`values-sl`, `values`), privzeti jezik je slovenščina ne glede na jezik telefona. | Scenarij US-16; pregled, da v Kotlin kodi ni besedil za uporabnika. |

### 3.1 Osebni podatki in dovoljenja

| Podatek ali dovoljenje | Zakaj ga potrebujemo | Kdaj ga zahtevamo | Kje je shranjen |
|---|---|---|---|
| E-pošta in geslo | Prijava | Ob registraciji | Firebase Authentication (geslo samo tam, zgoščeno) |
| Ime in telefon | Kmet vidi, kdo je naročil, in kupca pokliče; kupec pokliče kmeta | Ob registraciji, urejanje v »Profil« | Firestore `users`, kopija v naročilih (`buyerName`, `buyerPhone`) |
| Lokacija naprave (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`) | Razdalje do kmetij, »Najbližje«, moja lokacija na zemljevidu, lokacija kmetije | Ko kupec vključi »Najbližje« ali tapne gumb za lokacijo na zemljevidu, ko kmet tapne »Trenutna lokacija« | Lokacija kupca se ne shranjuje. Lokacija kmetije je v Firestore `farms` in je javna za prijavljene. |
| Fotografije | Slika pridelka | Ko kmet tapne »Fotografiraj« (sistemska kamera, dovoljenje ni potrebno) ali »Iz galerije« (sistemski izbirnik fotografij, dovoljenje ni potrebno) | Pomanjšana slika v Firestore `products.imageBase64` |
| Obvestila (`POST_NOTIFICATIONS`, Android 13+) | Obvestila o novih naročilih in spremembah stanja | Ob prvem odprtju glavnega zaslona po prijavi | Ni podatkov; obvestila prikaže naprava |
| Jezik aplikacije | Prikaz v izbranem jeziku | Ob preklopu | `SharedPreferences` na napravi in sistemska nastavitev jezika aplikacije |

---

## 4. Uporabniški vmesnik

### 4.1 Tok zaslonov

```mermaid
flowchart TB
    LOGIN[Prijava] -->|Registriraj se| REG[Registracija]
    REG -->|Račun je ustvarjen| ROLE{Vloga}
    LOGIN -->|Prijava| ROLE
    ROLE -->|kupec| KTABS
    ROLE -->|kmet| MTABS

    subgraph KTABS["Kupec: spodnja navigacija"]
        direction LR
        BROWSE[Ponudba] ~~~ MAP[Zemljevid] ~~~ BORD[Moja naročila] ~~~ KPROF[Profil]
    end
    subgraph MTABS["Kmet: spodnja navigacija"]
        direction LR
        FPROD[Pridelki] ~~~ FORD[Prejeta naročila] ~~~ STATS[Statistika] ~~~ FPROF[Moja kmetija] ~~~ MPROF[Profil]
    end

    BROWSE -->|tap na pridelek| DETAIL[Podrobnosti pridelka]
    DETAIL -->|tap na kmetijo| FARM[Stran kmetije]
    MAP -->|Odpri kmetijo| FARM
    FARM -->|tap na pridelek| DETAIL
    BORD -->|Oceni kmetijo| RATE[Okno: ocena kmetije]
    FPROD -->|Dodaj pridelek / tap na pridelek| EDIT[Urejanje pridelka]
    EDIT -->|Zabeleži žetev / Popravi žetev| HARV[Okno: zabeleži žetev]
    KPROF -.->|Odjava| LOGIN
    MPROF -.->|Odjava| LOGIN
```

### 4.2 Zasloni

Zaslona »Prijava« in »Registracija« sta posnetka zaslona aplikacije na emulatorju. Ostali zasloni so skice (wireframe) z dejanskimi elementi in besedili aplikacije.

#### Prijava

<img src="docs/img/prijava.png" alt="Prijava" width="260">

Uporabnik vpiše e-pošto in geslo in se prijavi, ali odpre registracijo. Spodaj lahko preklopi jezik (»Slovenščina | English«). **Pokriva:** US-02, US-16

#### Registracija

<img src="docs/img/registracija.png" alt="Registracija" width="260">

Izbira vloge (»Kupec« / »Kmet«), ime, e-pošta, telefon in geslo z ponovitvijo. **Pokriva:** US-01

#### Ponudba (kupec)

<img src="docs/img/ponudba.svg" alt="Ponudba" width="260">

Iskanje, filter po kategoriji, »Najbližje«. Vsaka kartica pokaže ceno, kmetijo z oceno in razdaljo, datum žetve ali »Na voljo takoj« ter vrstico naročeno / na voljo. **Pokriva:** US-05, US-12, US-14

#### Podrobnosti pridelka

<img src="docs/img/podrobnosti.svg" alt="Podrobnosti pridelka" width="260">

Fotografija, cena, gumb s kmetijo in oceno, kategorija in datum prevzema, razpoložljivost in obrazec za naročilo s sprotnim izračunom zneska. **Pokriva:** US-07, US-12

#### Zemljevid

<img src="docs/img/zemljevid.svg" alt="Zemljevid" width="260">

Oznake kmetij, filter po kategoriji, povečava, moja lokacija in kartica s predogledom izbrane kmetije. **Pokriva:** US-06

#### Stran kmetije

<img src="docs/img/kmetija.svg" alt="Stran kmetije" width="260">

Podatki kmetije z oceno, »Pokliči«, »Navodila za pot« ter zavihka »Ponudba« in »Ocene«. **Pokriva:** US-06, US-14

#### Moja naročila (kupec)

<img src="docs/img/narocila_kupec.svg" alt="Moja naročila" width="260">

Naročila s stanjem, filtrom »Aktivna / Vsa« in gumbi glede na stanje: »Prekliči naročilo«, »Sprejmi« / »Zavrni« pri zmanjšanem naročilu, »Oceni kmetijo« po prevzemu. **Pokriva:** US-09, US-11, US-14

#### Okno: ocena kmetije

<img src="docs/img/ocena.svg" alt="Ocena kmetije" width="260">

Izbira 1–5 zvezdic z opisom (»Slabo« … »Odlično!«) in neobvezen komentar. **Pokriva:** US-14

#### Pridelki (kmet)

<img src="docs/img/kmet_pridelki.svg" alt="Pridelki kmeta" width="260">

Pregled povpraševanja (pridelkov v ponudbi, novih naročil, vrednost aktivnih naročil) in seznam lastnih pridelkov z gumbom »Dodaj pridelek«. **Pokriva:** US-04

#### Urejanje pridelka

<img src="docs/img/urejanje_pridelka.svg" alt="Urejanje pridelka" width="260">

Fotografija (kamera ali galerija), podatki, količina in datum, stikalo »Že pobrano – prodaj takoj« (samo pri novem pridelku), »Zabeleži žetev« oziroma »Popravi žetev« in »Umakni iz ponudbe«. **Pokriva:** US-04, US-10, US-12, US-13

#### Okno: zabeleži žetev

<img src="docs/img/zabelezi_zetev.svg" alt="Zabeleži žetev" width="260">

Predvidena in naročena količina ter vnos pobrane količine z enoto. **Pokriva:** US-10, US-13

#### Prejeta naročila (kmet)

<img src="docs/img/narocila_kmet.svg" alt="Prejeta naročila" width="260">

Naročila kupcev z gumbi »Potrdi« / »Zavrni«, »Pripravljeno«, »Prevzeto« in »Pokliči«. Pri zmanjšanem naročilu piše »Čakamo, da kupec sprejme manjšo količino.« **Pokriva:** US-08, US-10

#### Statistika (kmet)

<img src="docs/img/statistika.svg" alt="Statistika" width="260">

Skupna vrednost prevzetih naročil, število naročil, povprečna ocena, graf po mesecih in najbolj naročeni pridelki. **Pokriva:** US-15

#### Moja kmetija (kmet)

<img src="docs/img/profil_kmetije.svg" alt="Moja kmetija" width="260">

Ime, opis, telefon, naslov in lokacija kmetije (»Trenutna lokacija« ali »Iz naslova«). **Pokriva:** US-03

#### Profil

<img src="docs/img/profil.svg" alt="Profil" width="260">

E-pošta in vloga, urejanje imena in telefona, »Odjava« in izbira jezika. **Pokriva:** US-02, US-16

---

## 5. Arhitektura

### 5.1 Kontekst (C4, raven 1)

```mermaid
flowchart TB
    K([Kupec]) -->|išče, naroča, ocenjuje| APP["FarmShare<br/>mobilna aplikacija Android"]
    F([Kmet]) -->|objavlja pridelke, upravlja naročila, beleži žetev| APP
    APP -->|"prijava, HTTPS"| AUTH["Firebase Authentication"]
    APP -->|"podatki v realnem času, HTTPS"| FS["Cloud Firestore"]
    APP -->|"ploščice zemljevida, HTTPS"| CARTO["CARTO Basemaps"]
    APP -->|"lokacija, pisava Inter"| GPS["Google Play services"]
    APP -->|"namen geo: / tel:"| EXTAPP["Aplikacija z zemljevidi, klicanje"]
```

### 5.2 Vsebniki (C4, raven 2)

Lastnega strežnika nimamo. Zaledje je Firebase (Backend as a Service): Firebase Authentication za račune in Cloud Firestore za podatke. Poslovna pravila, ki se morajo izvesti »na strežniku«, so v Firestore Security Rules (avtorizacija) in v transakcijah Firestore, ki jih sproži aplikacija (konsistentnost količin).

```mermaid
flowchart LR
    subgraph Naprava["Telefon Android"]
        direction TB
        APP["FarmShare<br/>Kotlin, XML + ViewBinding"]
        LOCAL[("Lokalna shramba<br/>SharedPreferences: jezik<br/>predpomnilnik Firestore<br/>predpomnilnik ploščic osmdroid")]
        GMS["Google Play services<br/>Fused Location, Google Fonts"]
        APP --> LOCAL
        APP -->|IPC| GMS
    end
    subgraph Firebase["Firebase (Google Cloud)"]
        direction TB
        AUTH["Firebase Authentication"]
        FS["Cloud Firestore<br/>+ Security Rules"]
    end
    CARTO["CARTO Basemaps<br/>rastrske ploščice"]
    APP -->|"Firebase SDK, HTTPS"| AUTH
    APP -->|"Firebase SDK, HTTPS"| FS
    APP -->|"HTTPS GET, ključ API"| CARTO
```

### 5.3 Plasti aplikacije

Koda ima tri plasti. **Zasloni** so Activity in Fragment z XML postavitvami (ViewBinding, Material Components 1.12). Poslušajo spremembe in prikažejo stanje; seznami so RecyclerView z ListAdapter. Ločene plasti ViewModel nimamo: zasloni hranijo kratkotrajno stanje sami, trajni podatki pa so v Firestore, ki ob vsaki spremembi pošlje nov posnetek, zato se po zasuku zaslona podatki naložijo iz lokalnega predpomnilnika. **Repozitorij** (`data/Repo.kt`, Kotlin coroutines) je edino mesto, ki govori s Firebase: prijava, branje, poslušalci, transakcije za naročilo, žetev in oceno. **Viri podatkov** so Firebase Auth in Cloud Firestore (oddaljeno, z lokalnim predpomnilnikom) ter SharedPreferences (jezik). Pomožni razredi v `util/` skrbijo za oblikovanje (`Format`), jezik (`AppLanguage`), lokacijo (Play services Location, Geocoder), slike in obvestila (`OrderWatcher`).

```mermaid
flowchart LR
    UI["Zasloni<br/>Activity, Fragment, ListAdapter"] --> R["Repo<br/>data/Repo.kt"]
    UI --> U["util/<br/>Format, AppLanguage, LocationUtils,<br/>ImageUtils, Notifications"]
    R --> AUTH["Firebase Auth SDK"]
    R --> FS["Cloud Firestore SDK<br/>+ lokalni predpomnilnik"]
    U --> P[("SharedPreferences")]
    U --> GMS["Play services Location"]
    M["Modeli<br/>data/Models.kt"] -. uporabljajo .- UI
    M -.- R
```

---

## 6. Podatkovni model

Podatki so v dokumentni bazi Cloud Firestore v petih zbirkah. Diagram prikazuje zbirke kot entitete; vsak kmet ima eno kmetijo z ID-jem, enakim njegovemu UID, ocena pa ima ID, enak ID-ju naročila.

```mermaid
erDiagram
    USERS ||--o| FARMS : "kmet ima eno kmetijo"
    FARMS ||--o{ PRODUCTS : "ponuja"
    PRODUCTS ||--o{ ORDERS : "je naročen v"
    USERS ||--o{ ORDERS : "kupec odda"
    ORDERS ||--o| REVIEWS : "je ocenjeno z"
    FARMS ||--o{ REVIEWS : "prejme"

    USERS {
        string id PK "Firebase UID"
        string role "BUYER ali FARMER"
    }
    FARMS {
        string id PK "= UID kmeta"
        double lat
        double lng
        long ratingSum
        long ratingCount
    }
    PRODUCTS {
        string id PK
        string farmId FK
        double totalQuantity
        double orderedQuantity
        bool harvested
    }
    ORDERS {
        string id PK
        string productId FK
        string buyerId FK
        double quantity
        string status
    }
    REVIEWS {
        string id PK "= id naročila"
        string farmId FK
        int rating "1 do 5"
    }
```

Diagram prikazuje ključe in glavna polja, vsi atributi so v tabelah spodaj.

### users

| Atribut | Tip | Obvezen | Opis |
|---|---|---|---|
| id | string | da | Firebase UID, ID dokumenta |
| name | string | da | Ime in priimek |
| email | string | da | E-naslov za prijavo |
| phone | string | ne | Telefon za klic |
| role | string | da | `BUYER` ali `FARMER` (starejši zapisi `KUPEC` / `KMET` se berejo enako) |

### farms

| Atribut | Tip | Obvezen | Opis |
|---|---|---|---|
| id | string | da | UID kmeta (vsak kmet ima eno kmetijo) |
| name | string | da | Ime kmetije, ob registraciji »Kmetija ‹ime›« |
| description | string | ne | Opis |
| address | string | ne | Naslov |
| phone | string | ne | Telefon kmetije |
| lat, lng | double | ne | Lokacija; brez nje kmetije ni na zemljevidu |
| ratingSum | long | ne | Vsota vseh ocen; spreminja se samo skupaj z novo oceno |
| ratingCount | long | ne | Število ocen; povprečje = ratingSum / ratingCount |
| lastReviewId | string | ne | Ocena, ki je nazadnje spremenila vsoto (preverjajo varnostna pravila) |

### products

| Atribut | Tip | Obvezen | Opis |
|---|---|---|---|
| id | string | da | Samodejni ID |
| farmId | string | da | Kmetija (UID kmeta) |
| farmName, lat, lng | string, double | da / ne | Kopija iz kmetije, da seznam in zemljevid ne potrebujeta dodatnih poizvedb |
| name, description | string | da / ne | Ime in opis |
| category | string | da | Ključ kategorije v angleščini (`Vegetables`, `Fruit` …), prikazan preveden |
| unit | string | da | `kg`, `pcs`, `l`, `bunch`, `crate` (prikaz: kg, kos, l, šopek, zaboj) |
| price | double | da | Cena na enoto v € |
| totalQuantity | double | da | Skupna (načrtovana ali pobrana) količina |
| orderedQuantity | double | da | Rezervirana količina; spreminja se samo v transakciji |
| plannedQuantity | double | ne | Prvotni načrt, nastavi se ob beleženju žetve |
| harvested | bool | da | `true`: pridelek je pobran, prodaja za takojšen prevzem |
| harvestDate | timestamp | da | Predviden datum žetve oziroma datum žetve |
| imageBase64 | string | ne | JPEG, največ 800 px, Base64 |
| active | bool | da | `false`: umaknjen iz ponudbe (naročila ostanejo) |
| createdAt | timestamp | da | Čas objave (strežniški čas) |

### orders

| Atribut | Tip | Obvezen | Opis |
|---|---|---|---|
| id | string | da | Samodejni ID |
| productId, productName | string | da | Pridelek |
| farmId, farmName | string | da | Kmetija |
| buyerId, buyerName, buyerPhone | string | da | Kupec |
| quantity | double | da | Naročena (ali zmanjšana) količina |
| originalQuantity | double | ne | Prvotna količina, če je bilo naročilo zaradi žetve zmanjšano ali zavrnjeno |
| unit, unitPrice, totalPrice | string, double | da | Enota, cena na enoto in skupni znesek |
| pickupDate | timestamp | da | Predviden prevzem (datum žetve) |
| note | string | ne | Opomba kupca |
| farmerMessage | string | ne | Zapis razloga ob spremembi zaradi žetve |
| status | string | da | `PLACED`, `CONFIRMED`, `REDUCED`, `READY`, `PICKED_UP`, `REJECTED`, `CANCELLED` (8.4) |
| rating | int | ne | Ocena kupca, ko jo odda |
| createdAt, updatedAt | timestamp | da | Strežniški čas |

Primer dokumenta `orders/{id}` po zmanjšanju zaradi žetve:

```json
{
  "productId": "k3Zp9…", "productName": "Krompir",
  "farmId": "uidKmeta", "farmName": "Kmetija Novak",
  "buyerId": "uidKupca", "buyerName": "Ana K.", "buyerPhone": "041 123 456",
  "quantity": 300.0, "originalQuantity": 500.0, "unit": "kg",
  "unitPrice": 0.9, "totalPrice": 270.0,
  "pickupDate": "2027-06-15T00:00:00Z", "note": "",
  "status": "REDUCED", "createdAt": "2026-11-09T10:12:00Z"
}
```

### reviews

| Atribut | Tip | Obvezen | Opis |
|---|---|---|---|
| id | string | da | Enak ID kot naročilo, zato je mogoča le ena ocena na naročilo |
| farmId | string | da | Ocenjena kmetija |
| buyerId, buyerName | string | da | Kupec |
| productName | string | da | Pridelek iz naročila |
| rating | int | da | 1–5 |
| comment | string | ne | Komentar |
| createdAt | timestamp | da | Strežniški čas |

**Hramba:** glavni vir vseh podatkov je Cloud Firestore. Na napravi Firestore hrani predpomnilnik zadnjih podatkov in čakajoče zapise, ki se pošljejo ob ponovni povezavi; ob konfliktu navadnih zapisov velja zadnji zapis. Količine (naročilo, žetev, ocena) se spreminjajo samo v transakcijah, ki brez povezave ne uspejo, zato konfliktov pri količinah ni. Samo na napravi so izbrani jezik (`SharedPreferences`) in predpomnilnik ploščic zemljevida.

---

## 7. Zunanji vmesniki

### 7.1 Firebase Authentication

| | |
|---|---|
| **Namen** | Registracija in prijava z e-pošto in geslom |
| **Dokumentacija** | <https://firebase.google.com/docs/auth/android/password-auth> |
| **Avtentikacija** | Konfiguracija projekta v `app/google-services.json` |
| **Omejitve** | Brezplačni paket Spark |

**Zahteva** (prek SDK):

```kotlin
FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password).await()
```

**Odgovor** (uporabljamo):

```json
{ "user": { "uid": "Xb7…" } }
```

**Napake:** napačno geslo, neobstoječ račun ali zaseden e-naslov: aplikacija izpiše »Prijava ni uspela.« in sporočilo Firebase (pri registraciji samo sporočilo). Brez povezave prijava ne uspe z enakim izpisom.

### 7.2 Cloud Firestore

| | |
|---|---|
| **Namen** | Vsi podatki aplikacije (poglavje 6), sprotne posodobitve in transakcije |
| **Dokumentacija** | <https://firebase.google.com/docs/firestore> |
| **Avtentikacija** | Prijavljen uporabnik Firebase; dostop omejujejo [`firestore.rules`](firestore.rules) |
| **Omejitve** | Paket Spark: 50 000 branj in 20 000 zapisov na dan; dokument največ 1 MB |

**Zahteva** (prek SDK, primer poslušanja ponudbe in transakcije naročila):

```kotlin
db.collection("products").whereEqualTo("active", true).addSnapshotListener { snap, e -> … }

db.runTransaction { tx ->
    val product = tx.get(productRef).toObject(Product::class.java)
    // preveri razpoložljivo količino, poveča orderedQuantity, ustvari naročilo
}
```

**Odgovor:** dokumenti v obliki iz poglavja 6.

**Napake:** `PERMISSION_DENIED` (npr. neobjavljena varnostna pravila) pri žetvi in oceni izpiše »Dostop zavrnjen. V Firebase konzoli … objavi posodobljeni firestore.rules in poskusi znova.«, drugje sporočilo napake. Brez povezave poslušalci vrnejo podatke iz predpomnilnika, transakcije pa ne uspejo in se izpiše sporočilo napake. Vsa sporočila aplikacije so v toastu ali pod poljem vnosa.

### 7.3 CARTO Basemaps (ploščice zemljevida)

| | |
|---|---|
| **Namen** | Podlaga zemljevida (slog Voyager, podatki OpenStreetMap) |
| **Dokumentacija** | <https://carto.com/basemaps> |
| **Avtentikacija** | Ključ API v parametru `key`, v aplikaciji iz `local.properties` (`carto.apiKey`) prek `BuildConfig` |
| **Omejitve** | Brezplačno 5 milijonov ploščic na mesec za nekomercialno rabo; obvezen napis »© OpenStreetMap contributors, © CARTO« |

**Zahteva:**

```http
GET https://basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png?key=‹ključ›
```

**Odgovor:** slika PNG 256 × 256 px.

**Napake:** brez veljavnega ključa strežnik vrne sliko z napisom »API KEY REQUIRED« (zato je ključ obvezen). Brez povezave osmdroid prikaže že shranjene ploščice, na novih območjih pa prazno mrežo; oznake kmetij so še vedno prikazane.

### 7.4 Google Fonts prek Google Play services

| | |
|---|---|
| **Namen** | Pisava Inter (dizajn sistem aplikacije) |
| **Dokumentacija** | <https://developer.android.com/develop/ui/views/text-and-emoji/downloadable-fonts> |
| **Avtentikacija** | Potrdila ponudnika v `res/values/font_certs.xml` |
| **Omejitve** | Potrebne so Google Play services |

**Napake:** če pisave ni mogoče naložiti (ni Play services ali omrežja ob prvem zagonu), aplikacija uporabi sistemsko pisavo; delovanje se ne spremeni.

### API-ji naprave

| API | Dovoljenje | Za kaj |
|---|---|---|
| Lokacija (Play services Fused Location) | `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Razdalje, »Najbližje«, moja lokacija, lokacija kmetije |
| Geocoder | brez | Pretvorba naslova kmetije v koordinate |
| Kamera (sistemska aplikacija, `ACTION_IMAGE_CAPTURE` + FileProvider) | brez | Fotografija pridelka |
| Izbirnik fotografij (Photo Picker) | brez | Slika iz galerije |
| Obvestila (`NotificationManager`) | `POST_NOTIFICATIONS` (Android 13+) | Nova naročila, spremembe stanja |
| Klic (`ACTION_DIAL`) | brez | »Pokliči« kmeta ali kupca |
| Navigacija (`geo:` namen) | brez | »Navodila za pot« v aplikaciji z zemljevidi |
| Jezik aplikacije (`LocaleManager`, AppCompat) | brez | Slovenščina / angleščina |

---

## 8. Dinamika

### 8.1 Oddaja prednaročila

```mermaid
sequenceDiagram
    actor K as Kupec
    participant A as Aplikacija
    participant F as Cloud Firestore
    K->>A: vpiše količino, »Oddaj prednaročilo«
    A->>A: preveri vnos (> 0, ≤ na voljo)
    alt neveljaven vnos
        A-->>K: »Vnesi veljavno količino« / »Na voljo je samo še X«
    else vnos v redu
        A-->>K: potrditveno okno (znesek, prevzem)
        K->>A: potrdi
        A->>F: runTransaction: preberi pridelek
        F-->>A: pridelek (totalQuantity, orderedQuantity)
        alt dovolj količine
            A->>F: orderedQuantity += količina, ustvari naročilo (PLACED)
            F-->>A: transakcija uspela
            A-->>K: okno »Naročilo oddano«
            F-->>A: poslušalec kmeta: novo naročilo
            Note over A: kmet dobi obvestilo »Novo naročilo«
        else drug kupec je bil hitrejši
            A-->>K: »Na voljo je samo še X«
        else ni povezave ali napaka
            F-->>A: napaka
            A-->>K: sporočilo napake, nič se ne zapiše
        end
    end
```

### 8.2 Prijava

```mermaid
sequenceDiagram
    actor U as Uporabnik
    participant A as Aplikacija
    participant AU as Firebase Authentication
    participant F as Cloud Firestore
    U->>A: e-pošta, geslo, »Prijava«
    alt prazno polje
        A-->>U: »Obvezno polje«
    else
        A->>AU: signInWithEmailAndPassword
        alt uspeh
            AU-->>A: uid
            A->>F: users/{uid}
            F-->>A: profil (vloga)
            A-->>U: glavni zaslon za kupca ali kmeta
        else napačni podatki ali ni povezave
            AU-->>A: napaka
            A-->>U: »Prijava ni uspela.« + razlog
        end
    end
```

### 8.3 Beleženje žetve

```mermaid
sequenceDiagram
    actor M as Kmet
    participant A as Aplikacija
    participant F as Cloud Firestore
    actor K as Kupec
    M->>A: »Zabeleži žetev«, vpiše 1800 kg
    A-->>M: »Pobral si 200 kg manj … Nadaljujem?«
    M->>A: Da
    A->>F: poizvedba: naročila pridelka (farmId, productId)
    F-->>A: seznam ID-jev naročil
    A->>F: runTransaction: preberi pridelek in vsa naročila
    A->>A: razdelitev (8.5)
    alt pravila dovolijo
        A->>F: posodobi zmanjšana / zavrnjena naročila in pridelek
        F-->>A: uspeh
        A-->>M: »Manjkalo je 200 kg. Zmanjšana naročila: 1 …«
        F-->>K: poslušalec kupca: naročilo REDUCED
        Note over K: obvestilo »Krompir: manjši pridelek«
    else PERMISSION_DENIED
        F-->>A: napaka
        A-->>M: »Dostop zavrnjen. … objavi posodobljeni firestore.rules«
    end
```

### 8.4 Stanja: naročilo

```mermaid
stateDiagram-v2
    state "Oddano (PLACED)" as PLACED
    state "Potrjeno (CONFIRMED)" as CONFIRMED
    state "Zmanjšano – potreben odgovor (REDUCED)" as REDUCED
    state "Pripravljeno za prevzem (READY)" as READY
    state "Prevzeto (PICKED_UP)" as PICKED_UP
    state "Zavrnjeno (REJECTED)" as REJECTED
    state "Preklicano (CANCELLED)" as CANCELLED

    [*] --> PLACED : kupec odda
    PLACED --> CONFIRMED : kmet potrdi
    PLACED --> REJECTED : kmet zavrne
    PLACED --> CANCELLED : kupec prekliče
    CONFIRMED --> CANCELLED : kupec prekliče
    CONFIRMED --> READY : kmet označi pripravljeno
    READY --> PICKED_UP : kmet označi prevzeto
    PLACED --> REDUCED : manjša žetev
    CONFIRMED --> REDUCED : manjša žetev
    READY --> REDUCED : manjša žetev
    PLACED --> REJECTED : žetev, nič ne ostane
    CONFIRMED --> REJECTED : žetev, nič ne ostane
    REDUCED --> CONFIRMED : kupec sprejme / popravek žetve
    REDUCED --> CANCELLED : kupec zavrne
    REJECTED --> CONFIRMED : popravek žetve navzgor
    PICKED_UP --> [*] : (kupec lahko enkrat oceni)
    REJECTED --> [*]
    CANCELLED --> [*]
```

Naročila v stanjih Oddano, Potrjeno, Zmanjšano in Pripravljeno rezervirajo količino. Ob prehodu v Zavrnjeno ali Preklicano se njihova količina vrne med razpoložljivo (v isti transakciji).

### 8.5 Algoritem: razdelitev manjše žetve

- **Vhod:** pobrana količina `H` (double, v enoti pridelka, ≥ 0); seznam naročil pridelka z `quantity` (double), `originalQuantity` (double ali prazno), `status` in `createdAt` (čas oddaje).
- **Izhod:** nova `quantity` in `status` za prizadeta naročila; za pridelek `totalQuantity = H`, `orderedQuantity`, `plannedQuantity`, `harvested = true`; za kmeta število zmanjšanih, zavrnjenih in povrnjenih naročil ter količina, ki gre v prodajo.
- **Pravilo:**

```text
aktivna   = naročila s stanjem PLACED, CONFIRMED, REDUCED ali READY
R         = vsota quantity aktivnih naročil
če H < R:                                  # premalo: najnovejša naročila dajo prva
    manjka = R − H
    za vsako aktivno naročilo od najnovejšega proti najstarejšemu, dokler manjka > 0:
        odvzem = min(quantity, manjka);  manjka −= odvzem
        če quantity − odvzem = 0:  status = REJECTED, originalQuantity = prvotna količina
        sicer:                     quantity −= odvzem, status = REDUCED, originalQuantity = prvotna količina
če H > R:                                  # preveč (popravek): prej odrezana naročila dobijo nazaj, najstarejša prva
    presežek = H − R
    za vsako naročilo z originalQuantity > quantity (ali REJECTED zaradi žetve), od najstarejšega:
        dodaj = min(originalQuantity − trenutna količina, presežek);  presežek −= dodaj
        če dobi vse:  status = CONFIRMED (READY ostane READY), originalQuantity se izbriše
        sicer:        status = REDUCED
orderedQuantity = vsota novih rezerviranih količin (največ H);  v prodaji = H − orderedQuantity
```

- **Robni primeri:** `H = 0`: vsa aktivna naročila se zavrnejo. `H = R`: nobeno naročilo se ne spremeni. Naročilo brez `createdAt` (še ni potrjeno s strežnika) šteje za najnovejše. Negativna količina se zavrne s sporočilom »Količina ne more biti negativna.« Vse se izvede v eni transakciji, zato hkratna sprememba drugega uporabnika ne pusti napol posodobljenih podatkov.
- **Primer:** načrt 2000 kg, naročila A 800 kg (1. 11.), B 700 kg (5. 11.), C 500 kg (9. 11.), `R = 2000`.
  - Žetev `H = 1800`: manjka 200 → C: 500 − 200 = 300 kg, REDUCED. A in B ostaneta. `orderedQuantity = 1800`, v prodaji 0 kg.
  - Žetev `H = 1100`: manjka 900 → C: 500 → 0, REJECTED (manjka še 400) → B: 700 − 400 = 300 kg, REDUCED. `orderedQuantity = 1100`.
  - Popravek s 1800 na 2000 (iz prvega primera): presežek 200 → C: 300 + 200 = 500 kg, CONFIRMED.

### 8.6 Algoritem: povprečna ocena kmetije

- **Vhod:** `ratingSum` (long), `ratingCount` (long) iz dokumenta kmetije; nova ocena `r` (int, 1–5).
- **Izhod:** povprečje (double, prikaz na 1 decimalko, npr. »★ 4,6 (8)«).
- **Pravilo:** ob novi oceni v eni transakciji `ratingSum += r`, `ratingCount += 1`, zapiše se ocena in `orders.rating = r`; povprečje = `ratingSum / ratingCount`.
- **Robni primeri:** `ratingCount = 0`: povprečje se ne izračuna, prikaže se »Še brez ocen« (ni deljenja z 0). Druga ocena istega naročila: zavrnjena (ID ocene = ID naročila, pravila preverijo, da ocena še ne obstaja).
- **Primer:** kmetija ima `ratingSum = 33`, `ratingCount = 7` (4,71). Nova ocena 4 → 37 / 8 = 4,625 → »★ 4,6 (8)«.

---

## 9. Sledljivost

| Zgodba | Prioriteta | Zasloni | Preverjanje | Stanje |
|---|---|---|---|---|
| US-01 Registracija | Must | Registracija | ročni test po scenarijih | narejeno |
| US-02 Prijava in odjava | Must | Prijava, Profil | ročni test po scenarijih | narejeno |
| US-03 Profil kmetije | Must | Moja kmetija | ročni test po scenarijih | narejeno |
| US-04 Objava pridelka | Must | Pridelki, Urejanje pridelka | ročni test po scenarijih | narejeno |
| US-05 Pregled in iskanje | Must | Ponudba | ročni test po scenarijih | narejeno |
| US-06 Zemljevid kmetij | Should | Zemljevid, Stran kmetije | ročni test po scenarijih | narejeno |
| US-07 Prednaročilo | Must | Podrobnosti pridelka | ročni test po scenarijih, dve napravi | narejeno |
| US-08 Kmet upravlja naročila | Must | Prejeta naročila | demonstracija na zagovoru | narejeno |
| US-09 Spremljanje in preklic | Must | Moja naročila | demonstracija na zagovoru | narejeno |
| US-10 Manjša žetev | Should | Urejanje pridelka, okno žetev, Prejeta naročila | ročni test po primeru iz 8.5 | narejeno |
| US-11 Odgovor na zmanjšano naročilo | Should | Moja naročila | ročni test po scenarijih | narejeno |
| US-12 Prodaja pobranega pridelka | Should | Urejanje pridelka, Ponudba, Podrobnosti | ročni test po scenarijih | narejeno |
| US-13 Popravek žetve | Could | Urejanje pridelka, okno žetev | ročni test po primeru iz 8.5 | narejeno |
| US-14 Ocena kmetije | Should | Moja naročila, okno ocena, Stran kmetije | ročni test po scenarijih | narejeno |
| US-15 Statistika | Could | Statistika | ročni test po scenarijih | narejeno |
| US-16 Jezik | Could | Prijava, Profil | ročni test po scenarijih (emulator Pixel 9a) | narejeno |

---

## 10. Zgodovina sprememb

Različice 0.1–0.5 sledijo razvojnim mejnikom aplikacije; specifikacija je bila v celoti zapisana po predlogi v različici 1.0.

| Različica | Datum | Spremembe |
|---|---|---|
| 0.1 | 24. 11. 2026 | Osnovni obseg: US-01–US-09 (registracija, prijava, profil kmetije, objava pridelkov, ponudba, zemljevid, prednaročilo, upravljanje in preklic naročil, obvestila). Zbirke `users`, `farms`, `products`, `orders`. Vsa besedila aplikacije v angleščini. |
| 0.2 | 24. 11. 2026 | Dodane US-10 (beleženje manjše žetve), US-11 (odgovor na zmanjšano naročilo) in US-12 (prodaja že pobranega pridelka). Novo stanje naročila »Zmanjšano« (8.4), algoritem razdelitve žetve (8.5), polja `plannedQuantity`, `harvested`, `originalQuantity`, posodobljena varnostna pravila. |
| 0.3 | 24. 11. 2026 | Dodane US-13 (popravek žetve), US-14 (ocena kmetije, zbirka `reviews`, algoritem 8.6) in US-15 (statistika). US-06: zemljevid s ploščicami CARTO, predogledom kmetije in filtrom po kategoriji; prikaz enega sveta pri največji pomanjšavi. Nov zunanji vmesnik CARTO s ključem API (7.3). |
| 0.4 | 30. 11. 2026 | Nov dizajn sistem (pisava Inter, modra barvna paleta, lestvica razmikov 4–32 dp). NFR-08: kontrast besedila ≥ 4,5 : 1, dotikalne površine ≥ 48 dp, stanje naročila ni prikazano samo z barvo. Pisava Google Fonts (7.4). |
| 0.5 | 9. 12. 2026 | Dodana US-16 (jezik): slovenščina je privzeta, angleščina na voljo na prijavi in v profilu. NFR-10 (lokalizacija). |
| 1.0 | 11. 12. 2026 | Specifikacija po predlogi za oddajo: uvod, 16 zgodb s scenariji, nefunkcionalne zahteve, skice zaslonov, arhitektura C4, podatkovni model, zunanji vmesniki, sekvenčni diagrami, sledljivost; PDF. |
