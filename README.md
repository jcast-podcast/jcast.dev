# JCast – De Podcast over IT, Dev Life & Gezonde Meningsverschillen

Welkom bij de codebase van **[jcast.dev](https://jcast.dev)**: de website van JCast, een Nederlandstalige developer podcast over Java, software engineering, AI, tooling en developer life. De site is een statische site gebouwd met [Quarkus Roq](https://iamroq.dev/) (Java + Qute-templates), gehost op AWS (S3 + CloudFront), en wordt onderhouden door de JCast crew: Oumaima, Viktor en Maarten.

## Inhoud

- Homepagina met logo, korte beschrijving en de laatste aflevering
- Overzicht van alle afleveringen, gegroepeerd per seizoen, met een aparte sectie voor specials
- Detailpagina per aflevering met embedded audio player, shownotes, gasten en gerelateerde content
- **Blog** met artikelen over development, Java en tech
- **Onderwerpen** (`/topics/`): afleveringen en blogposts gegroepeerd per thema, zoals Java, AI of Architectuur
- "Over ons"-pagina met crew-bios en avatars
- Eigen styling in JCast-kleuren (pure CSS, geen frameworks) en vanilla JS
- Nederlandse datums door de hele site
- Responsieve afbeeldingen: elke thumbnail en elk portret in drie breedtes, als WebP en JPEG (`Pictures.java`)
- Giscus comments op afleveringen
- Cookie consent, met analytics pas na expliciete toestemming
- Structured data (JSON-LD) voor SEO, plus IndexNow na elke deploy

---

## Structuur

```plaintext
.
├── content/
│   ├── index.html                           # homepagina (titel = sitetitel)
│   ├── episodes.html, blog.html             # overzichten met paginering
│   ├── topics.html, about.html, 404.html
│   ├── index.xml, *-feed.xml, sitemap.xml   # RSS-feeds en sitemap
│   ├── episodes/                            # collectie: één page bundle per aflevering
│   │   └── s02e07-titel-van-aflevering/
│   │       ├── index.md
│   │       ├── thumbnail.webp
│   │       └── social.png
│   └── blog/                                # collectie: één page bundle per artikel
│       └── 2026-10-26-titel-van-artikel/
│           ├── index.md
│           └── thumbnail.webp
├── data/
│   ├── settings.yml                         # sitebeschrijving, keywords, luisterplatformen
│   ├── podcast.yml                          # podcastmetadata, seizoenen en hosts
│   ├── topics.yaml                          # onderwerpen: id, naam en beschrijving
│   └── people/                              # hosts, gasten en auteurs
├── templates/
│   ├── layouts/                             # default, episode, blog-post, topic
│   └── partials/                            # iconen, kaarten, paginering, feed, ...
├── src/main/java/dev/jcast/site/            # Java: content-regels, afbeeldingen, JSON-LD, data mappings
├── src/test/java/dev/jcast/site/            # genereert de hele site en controleert ze
├── web/app/styles.css                       # styling (gebundeld met hash door de Web Bundler)
├── public/                                  # favicons, logo's, avatars, js, verificatiebestanden
├── config/application.properties            # Roq-configuratie: collecties, links, genegeerde bestanden
├── docs/                                    # use cases en entity model (AI Unified Process)
├── scripts/                                 # export-legacy-images, verify-image-output, submit-indexnow
│   ├── publish/DuePages.java                # welke posts hun datum bereikten maar nog niet live staan
│   └── validate/                            # Frontmatter.java en BuiltSite.java (JBang)
├── terraform/                               # S3, CloudFront, certificaat en DNS
├── .github/workflows/                       # build, check, deploy, publish-due, terraform
└── pom.xml                                  # Maven (gebruik ./mvnw)
```

---

## Development

### Vereisten

- **Java 25** (bv. `sdk install java 25-tem`). Maven hoef je niet te installeren: gebruik `./mvnw`.
- Git

### Lokaal draaien

```bash
./mvnw quarkus:dev
```

De site draait dan op [http://localhost:8080](http://localhost:8080) met live reload. Wijzigingen aan content, templates, data en Java worden meteen opgepikt.

In dev mode zie je ook **drafts** (`draft: true`) en pagina's met een **datum in de toekomst**, zoals een aflevering
die nog op haar releasebranch wacht. Dat staat in `config/application.properties`:

```properties
%dev.site.future=true
%dev.site.draft=true
```

Door `%dev.` gelden ze enkel in dev mode: de tests en de productiebuild laten drafts en toekomstige pagina's weg. Wil je
de site in dev mode toch zien zoals ze vandaag live staat, start dan met `SITE_FUTURE=false SITE_DRAFT=false ./mvnw quarkus:dev`.

### Testen

```bash
./mvnw verify
```

`SiteTest` genereert de volledige site (een templatefout laat de build falen) en controleert onder meer dat elke aflevering en blogpost zijn adres behoudt, dat elk onderwerp een pagina heeft en dat bronbestanden (opnames, transcripts) nooit gepubliceerd worden.

De use case tests die JavaScript in de browser nodig hebben (onderwerppagina's, toestemming voor analytics) draaien in een headless Chromium via Playwright (`quarkus-playwright`); die browser wordt bij het eerste gebruik gedownload naar `~/.cache/ms-playwright`.

### Build voor productie

```bash
./mvnw package quarkus:run -Dquarkus.roq.generator.batch=true
```

Dit genereert de site in `target/roq/`. Daarna draait CI nog twee scripts die je lokaal ook kan uitvoeren:

```bash
sh scripts/export-legacy-images.sh   # kopieert images naar hun oude paden
sh scripts/verify-image-output.sh    # controleert dat de image output compleet is
```

### Links controleren

```bash
jbang scripts/validate/BuiltSite.java
# met de live sitemap erbij, zoals de deploy doet:
curl -fsS https://jcast.dev/sitemap.xml -o /tmp/live-sitemap.xml
jbang scripts/validate/BuiltSite.java target/roq /tmp/live-sitemap.xml
```

Controleert na de build of elke interne link, afbeelding, script en speler in `target/roq/` naar een bestand verwijst
dat bestaat, ook in de sitemap en de RSS-feeds. Een kapotte link uit een template (navigatie, kaarten, paginering,
thumbnails) is een **fout** en houdt de deploy tegen. Een link die je zelf in de tekst van een aflevering of artikel
typte, is een **waarschuwing**. Externe links worden niet gecontroleerd. Met de live sitemap erbij is elk adres van
de live site dat niet meer in de build zit een **fout**: een pagina verhuist nooit zonder alias (zie
[Een pagina verplaatsen](#een-pagina-verplaatsen)). Een link naar een oud adres is een **waarschuwing**, met het nieuwe
adres erbij.

### Front matter controleren

```bash
jbang scripts/validate/Frontmatter.java
```

Controleert de front matter van elke aflevering en elk blogartikel, en de databestanden waarnaar ze verwijzen. Een
**fout** breekt een pagina of een link en laat de check falen: een onbekende sleutel (een tikfout), een verplicht veld
dat ontbreekt, een gast, host of auteur zonder bestand in `data/people/`, een onderwerp dat niet in
`data/topics.yaml` staat of meer dan drie onderwerpen, een aflevering zonder `thumbnail.webp` in de bundle, twee
afleveringen met hetzelfde nummer, een folder die niet bij het seizoen en nummer past, een blogfolder waarvan de
datum niet de `date` is, een blogartikel waarvan `slug` niet de foldernaam is, of een alias die geen pad van de
site is, een bestandsextensie heeft, het adres van een pagina is of op twee pagina's staat. Een **waarschuwing** is een oud
verschil dat je rechtzet wanneer je de pagina toch aanpast; die laat de check nooit falen.

---

## Deployment

Alles loopt via GitHub Actions. Handmatig deployen is niet meer nodig.

| Workflow | Wanneer | Wat |
|---|---|---|
| `build.yml` | opgeroepen door `check.yml` en `deploy.yml` | de build en zijn checks, één keer gedefinieerd: front matter check, `./mvnw verify` + Roq-generatie, de image scripts en de linkcheck tegen de live sitemap. Geeft de gebouwde site door als artifact `site`; faalt er een check, dan blijven de testrapporten en per falende browsertest een screenshot en een Playwright-trace 5 dagen bewaard (artifact `failure`) |
| `check.yml` | pull request naar `trunk` | `build.yml`, daarna een dry run van IndexNow op die build: welke adressen de deploy zou doorgeven, en waarom |
| `deploy.yml` | push naar `trunk` of handmatig | `build.yml` → **deploy**: `aws s3 sync` van de gecontroleerde site (de enige job met de AWS-sleutels, environment `production`) → **verify**: `scripts/verify-live.sh` wacht tot jcast.dev elke pagina van de build serveert → **notify**: IndexNow, pas als de lezers de wijziging zien |
| `terraform.yml` | push naar `trunk` die `terraform/**` raakt | `terraform init`, `plan` en `apply` |
| `publish-due.yml` | elk half uur, of handmatig (ook vanuit de GitHub-app) | vergelijkt de afleveringen en artikels op `trunk` waarvan de datum gekomen is met de live sitemap, en start `deploy.yml` als er een ontbreekt |
| `watch-roq-images.yml` | elke maandag, of handmatig | kijkt of Roq zijn eigen beeldverwerking uitbracht (`quarkus-roq-plugin-image`); zo ja, opent het één issue om `Pictures.java` daardoor te vervangen |

**Een aflevering of artikel plannen:** merge het via een pull request met een `date` in de toekomst naar `trunk`, zodra
het klaar is. Tot die dag laat Roq het weg; kort na middernacht op die datum ziet `publish-due.yml` dat het ontbreekt op de live
site en deployt. IndexNow krijgt het mee, omdat `deploy.yml` de nieuwe sitemap met de live sitemap vergelijkt.

Een pull request naar `trunk` kan pas mergen als `build / Build and check` geslaagd is (ruleset `trunk`).

Hosting: S3 + CloudFront (met `www`-redirect) via Terraform, regio `eu-west-1`.

---

## Aflevering toevoegen

1. Maak een folder aan voor de aflevering (page bundle) met een `index.md`:

```bash
mkdir content/episodes/s02e08-titel-van-aflevering
```

De foldernaam (in kleine letters) wordt het adres: `/episodes/s02e08-titel-van-aflevering/`.

2. Gebruik deze front matter:

```yaml
---
season: 2
episode: 8
title: "Titel van de aflevering"
date: 2026-12-07
description: "Korte beschrijving voor SEO en social media"
thumbnail: "/images/thumbnails/s02e08-titel-van-aflevering.webp"
social_image: "social.png"
player: "https://share.transistor.fm/e/xxxxxxxx"
transistor_id: "1234567"
section: episodes
guests:            # optioneel
  - id: "guest_slug"
topics:            # optioneel, zie data/topics.yaml
  - "Java"
  - "AI"
---

Beschrijving van de aflevering.

## Show notes

- Shownotes gewoon hier in Markdown.
```

3. Zet de afbeeldingen (`thumbnail.webp`, `social.png`, eventueel `background.png`) in dezelfde folder.

4. Shownotes zijn optioneel en staan gewoon onderaan in `index.md` (een aparte `shownotes.md` wordt niet meer ingelezen).

### Special

Een aflevering die niet in een genummerd slot past (bijvoorbeeld een live special) krijgt `special: true`. Je kan `season` laten staan of weglaten, maar zet `episode` nooit op `0`. Het label op de badge is standaard "Special" en aanpasbaar met `special_label`. Specials staan op `/episodes/` onder hun eigen kop.

```yaml
special: true
special_label: "Special"   # optioneel
topics:
  - "Special"
```

---

## Blog artikel toevoegen

1. Maak een folder aan voor het artikel:

```bash
mkdir content/blog/2026-12-01-mijn-artikel-titel
```

2. Gebruik deze front matter:

```yaml
---
slug: "2026-12-01-mijn-artikel-titel"   # verplicht: gelijk aan de foldernaam
title: "Titel van het artikel"
date: 2026-12-01
authors:
  - id: "oumaima-zerouali"
  - id: "maarten-casteels"
image: "thumbnail.webp"
social_image: "social.png"
summary: "Korte samenvatting voor in de lijst en op social media"
cover_kicker: "van ... tot ..."            # optioneel: de handgeschreven regel boven de titel op de cover (JCast Studio)
cover_subtitle: "Korte ondertitel"         # optioneel: de ondertitel onder de titel op de cover (JCast Studio)
topics:
  - "Java"
  - "Community"
draft: false
---

Schrijf hier je artikel in Markdown...
```

3. Zet de afbeeldingen in dezelfde folder als `index.md`. Wil je ze in de tekst tonen, gebruik dan de picture partial;
   die maakt er automatisch kleinere versies van (320, 640 en 1024 pixels breed, als WebP en JPEG):

   ```html
   {#include partials/picture img=page.picture('mijn-afbeelding.png') alt="Wat er op staat" class="" sizes="(max-width: 768px) 100vw, 640px" /}
   ```

   Een gewone `![Alt-tekst](mijn-afbeelding.webp)` werkt ook, maar dan krijgt elke bezoeker het origineel. SVG's blijven
   altijd een gewone `<img>`.

   Het adres van een artikel is `/blog/<slug>/`; `SiteTest` controleert dat `slug` gelijk is aan de foldernaam.

4. **Leestijd** wordt automatisch berekend (~200 woorden per minuut).

5. Zet `draft: false` als je klaar bent om te publiceren.

---

## Onderwerpen (topics)

Afleveringen en blogposts worden gegroepeerd via de `topics:`-lijst in hun front matter. De onderwerppagina's onder `/topics/<id>/` worden gegenereerd uit `data/topics.yaml`:

```yaml
- id: clean-code          # adres: /topics/clean-code/
  name: "Clean Code"      # exact zoals in de front matter
  description: "Leesbare code, minder spaghetti, ..."
```

Gebruik je een nieuw onderwerp, voeg het dan toe aan `data/topics.yaml`, met een beschrijving: de front matter check en `SiteTest` falen zolang een onderwerp uit de content er niet in staat.

---

## Gast of auteur toevoegen

Alle mensen (hosts, gasten, blog-auteurs) worden gedefinieerd in `data/people/`.

1. Voeg `data/people/<slug>.yml` toe. De slug is die van de naam: kleine letters, accenten weg, woorden met
   koppeltekens (`Björn De Craemer` wordt `bjorn-de-craemer`). Dat is dezelfde slug die jcast-studio een gast geeft,
   zodat een profiel uit de studio het bestaande vervangt in plaats van er een tweede naast te zetten. De
   front matter-check weigert een andere bestandsnaam, een `.yaml`-bestand en sleutels die de site niet kent.
   Het portret staat in `public/images/avatars/<slug>-avatar.webp`.

2. Voorbeeld:

```yaml
name: "Jeroen Bastijns"
id: "https://jcast.dev/#person-jeroen-bastijns"
url: "https://jeroenbastijns.com"
image: "/images/avatars/jeroen-bastijns-avatar.webp"
description: "Softwarearchitect met een hart voor eenvoud en samenwerking."
socials:
  linkedin: "https://www.linkedin.com/in/jeroenbastijns/"
  github: "https://github.com/jeroen"
```

   De `socials` zijn de links die de site als icoontjes toont, en dat mag eender wat zijn. `sameAs` is iets anders:
   de canonieke lijst van de identiteiten van die persoon voor zoekmachines (JSON-LD), die je bewust samenstelt. Heeft
   iemand op de eigen website een identifier (een `Person` met `@id` in de JSON-LD), dan is dat de `id`; anders is het
   `https://jcast.dev/#person-<slug>`.

3. Verwijs ernaar vanuit een aflevering (`guests`) of blogpost (`authors`):

```yaml
guests:
  - id: "jeroen-bastijns"
```

**Note**: De oude `guest: "slug"` syntax (één string) werkt nog, maar is deprecated. Gebruik de `guests` array.

## Over de crew

Bios en sociale links van Oumaima, Viktor en Maarten staan op de **/about** pagina. De drie vaste co-hosts staan in:

- `data/people/oumaima-zerouali.yml`
- `data/people/viktor-van-steenweghen.yml`
- `data/people/maarten-casteels.yml`

Ze worden per seizoen gerefereerd in `data/podcast.yml` onder `seasons[].hosts`. Avatars staan in `public/images/avatars/`.

---

## Features in gebruik

* **Quarkus Roq** als static site generator, met Qute-templates en de regels (badges, gerelateerde content, onderwerpen, JSON-LD) in Java
* **Page bundles** voor afleveringen en blogposts, met afbeeldingen naast de content
* **Topics**: overzichts- en detailpagina's uit `data/topics.yaml`, topic-pills en gerelateerde content
* **Specials** naast genummerde afleveringen
* **Giscus comments** (GitHub Discussions) op afleveringen
* **Cookie consent**: eigen vanilla JS, Google Analytics laadt pas na toestemming
* **SEO**: centrale JSON-LD, sitemap, `robots.txt`, RSS en IndexNow
* **AI-agents**: `/llms.txt` als index van de site, en Content-Signal in `robots.txt`. Geef een aflevering `audio` (mp3 uit de podcastfeed) en `duration` (seconden) mee voor de JSON-LD, en `language: "en"` als ze niet in het Nederlands is
* **Nederlandse datums** via `Content.dutchDate`
* **Ingeplande publicatie**: een aflevering of artikel met een datum in de toekomst gaat kort na middernacht op die dag vanzelf live
* **Renovate** voor dependency-updates (Maven, Terraform en GitHub Actions)
* **Use cases en entity model** in `docs/` (AI Unified Process)
* Handgemaakte, responsive layout in pure CSS, met multi-author support en centrale people data

## URLs

* Homepage: [https://jcast.dev](https://jcast.dev)
* Afleveringen: [https://jcast.dev/episodes/](https://jcast.dev/episodes/)
* Blog: [https://jcast.dev/blog/](https://jcast.dev/blog/)
* Onderwerpen: [https://jcast.dev/topics/](https://jcast.dev/topics/)
* Over ons: [https://jcast.dev/about/](https://jcast.dev/about/)

### Een pagina verplaatsen

Verhuist een pagina, bijvoorbeeld wanneer we de site herstructureren, zet dan haar oude adres(sen) onder `aliases` in
haar front matter. Roq maakt op elk oud adres een doorverwijzing naar het nieuwe (UC-007 BR-012):

```yaml
aliases:
  - "/episodes/s01e01-oude-naam/"
```

* Gebruik alleen `aliases`, niet `redirect_from` of `redirect-from`: de front matter check kent maar die ene sleutel.
* Een alias is een pad van deze site, zonder bestandsextensie (`/oud/adres/`, niet `/oud/adres.html`): CloudFront
  serveert `/oud/adres` en `/oud/adres/` uit `oud/adres/index.html`.
* Vergeet je een alias, dan houdt de deploy de publicatie tegen: elk adres uit de live sitemap moet in de build zitten.
* IndexNow krijgt het nieuwe adres en het oude, zodat zoekmachines de verhuis zien.
  Welke adressen IndexNow kreeg en waarom, staat op de samenvattingspagina van elke deploy-run.
  Lokaal zie je hetzelfde zonder iets te versturen:
  `DRY_RUN=true PREVIOUS_SITEMAP=/tmp/live-sitemap.xml bash scripts/submit-indexnow.sh`.
* Pas ook de links in de tekst aan naar het nieuwe adres: de linkcheck meldt elke link naar een oud adres.
* De reacties (Giscus) hangen aan de titel, niet aan het adres: die verhuizen mee zolang de titel blijft.
* De RSS-feeds gebruiken het adres als id: een verhuisde pagina staat in een feedlezer één keer opnieuw als nieuw.

## Licentie

MIT — gebruik gerust, met liefde ✨


**JCast – Developers met een mening.**
[https://jcast.dev](https://jcast.dev)
