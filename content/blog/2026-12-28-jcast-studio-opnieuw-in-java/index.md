---
slug: "2026-12-28-jcast-studio-opnieuw-in-java"
title: "JCast Studio is terug in Java"
date: 2026-12-28
authors:
  - id: "maarten-casteels"
image: "thumbnail.webp"
image_alt: "Blogcover met het JCast-logo en de titel: JCast Studio is terug in Java"
social_image: "social.png"
cover_kicker: "van Bash, terug naar…"
cover_subtitle: "Eén commando, een terminal-UI voor de hele crew en 24 use cases."
summary: "In juni gooiden we onze Java-tooling weg voor Bash. Een half jaar later is JCast Studio opnieuw Java: één commando, een terminal-UI voor de hele crew, 24 use cases en ruim 2200 tests. Waarom we terugkwamen, en hoe het eruitziet."
topics:
  - "Java"
  - "Tooling"
  - "AI"
draft: false
---

In juni schreef ik [hoe we onze podcast-pipeline automatiseerden](/blog/2026-06-03-jcast-studio/). Met een zekere trots vertelde ik daarin dat we onze Java-tooling weggegooid hadden. Te zwaar. Alles werd Bash.

Dit is de post waarin ik dat terugneem.

JCast Studio is opnieuw Java. De volledige studio, van ruwe opname tot gepubliceerde aflevering. De Bash-scripts zijn helemaal weg.

## Wat er misliep met Bash

Op zich niets: de scripts werkten. Elke aflevering kwam eruit met een transcript, show notes, artwork, een avatar voor de gast en posts voor socials. Maar elke maand kwam er iets bij.

Een gast die terugkomt herkennen aan de naam, zodat we geen tweede avatar genereren. De haarkleur uit een referentiefoto samplen, zodat de trui op de avatar niet dezelfde kleur krijgt. Tekstblokken op een thumbnail dynamisch positioneren als de titel nét te lang is. Reels. Instagram. Een special zonder seizoensnummer.

Dat is geen scriptje meer, maar software met business rules en randgevallen.

En dat alles in Bash. Met Bats-tests en ShellCheck, dat wel. Maar zonder types, zonder IDE die meekijkt, en met een `sed` die op macOS anders werkt dan op Linux.

We maken een podcast over Java. We zijn alle drie Java-developers. En onze eigen tooling was Bash.

## Eerst een kaart, opnieuw

Net als bij [de verhuis van jcast.dev naar Quarkus Roq](/blog/2026-12-15-jcast-dev-draait-op-quarkus-roq/) ben ik niet met code begonnen, maar met opschrijven wat het oude systeem doet.

<aside class="side-note" aria-labelledby="side-note-aiup">
<div class="side-note-label"><span>Side note</span></div>
<h3 class="side-note-title" id="side-note-aiup">AI Unified Process</h3>
<p>De <a href="https://unifiedprocess.ai/">AI Unified Process</a> (AIUP) is een aanpak van <a href="https://martinelli.ch/">Simon Martinelli</a>. Je beschrijft wat een systeem moet doen in requirements en use cases, en gebruikt AI om van daaruit code, tests en documentatie te maken. De beschrijvingen blijven naast de code staan.</p>
<p>De Modernise-track is de variant voor een systeem dat al bestaat. Je begint dan niet met een leeg blad, maar met uitpluizen wat het oude systeem doet.</p>
</aside>

Met die Modernise-track heb ik de Bash-studio eerst uitgeplozen tot requirements, use cases en een entiteitenmodel. Daar kwamen er uiteindelijk 24 use cases uit: van "een interview voorbereiden" en "een opname transcriberen" tot "een aflevering naar de website synchroniseren". Elk met hun eigen business rules, en elk met een id.

Die specificaties zijn de bron van waarheid, niet de code. Verandert er iets aan hoe we een aflevering maken, dan verandert eerst de use case, en pas daarna de code en de tests.

## Eén commando, of de guided run

Er is nu één commando: `jcast-studio`. Wie van ons een aflevering afwerkt, hoeft niets te installeren: de JBang-wrapper haalt JBang op, JBang haalt Java 25 op, en je bent vertrokken:

```bash
./jbang jcast-studio.java                       # de guided run
./jbang jcast-studio.java produce episode.wav   # alles in één keer
```

Elke stap is ook een apart commando: `transcribe`, `show-notes`, `artwork`, `avatar`, `publish`, `social-posts`, `reels`, `sync` en nog een hele reeks. Handig in scripts, of als je maar één ding opnieuw wil doen.

Of alles klaarstaat, vertelt `jcast-studio status`: welke programma's gevonden zijn, welke diensten ingesteld zijn en welke afleveringen het laatst gemaakt werden. Keys of andere waarden toont het niet.

{#include partials/picture img=page.picture('status.png') alt="De uitvoer van jcast-studio status: ImageMagick, WebP converter, page renderer, video tools, lokale transcriptie en website tools gevonden; Deepgram, Claude, Ollama, OpenAI, Transistor, Cloudinary en GitHub ingesteld, Auphonic niet; daaronder de vrije schijfruimte en de vijf laatste afleveringen met hun datum" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 640px" /}

Maar ik ben nog altijd rampzalig in command-line parameters onthouden. En ik ben niet de enige die afleveringen afwerkt: Oumaima en Viktor moeten dat ook kunnen, zonder eerst een handleiding te lezen.

Daarom start `jcast-studio` zonder argumenten de guided run: een terminal-UI, gebouwd met TamboUI. Het eerste wat je ziet, is een overzicht van alle afleveringen en hoe ver ze staan.

<aside class="side-note" aria-labelledby="side-note-tamboui">
<div class="side-note-label"><span>Side note</span></div>
<h3 class="side-note-title" id="side-note-tamboui">TamboUI</h3>
<p><a href="https://github.com/tamboui/tamboui">TamboUI</a> is een Java-bibliotheek om terminal-UI's te bouwen. Ze brengt de aanpak van <a href="https://github.com/ratatui/ratatui">ratatui</a> uit Rust en <a href="https://github.com/charmbracelet/bubbletea">Bubble Tea</a> uit Go naar Java: widgets en een layoutsysteem, in plaats van zelf tekens op posities te zetten. Ze is nog experimenteel; wij gebruiken versie 0.7.</p>
</aside>

{#include partials/picture img=page.picture('guided-run-afleveringen.png') alt="De guided run van JCast Studio: een lijst met alle afleveringen van seizoen 1 en 2 en de specials, met per aflevering de datum, de gast en vinkjes voor transcript, show notes, publicatie, artwork, socials en website" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 640px" /}

De vinkjes rechts zijn de stappen: transcript, show notes, gepubliceerd, artwork, socials en website. Het puntje bij de oudere afleveringen? Daar heeft de studio geen social posts van, dus staat die stap voor haar nog open. Eén blik en je weet wat er nog moet gebeuren.

Open je een aflevering, dan zie je dezelfde stappen, met ernaast wat je ermee kan doen.

{#include partials/picture img=page.picture('guided-run-aflevering.png') alt="Een aflevering geopend in de guided run: links de stappen met een vinkje, rechts de acties zoals publiceren, artwork maken, posts voorbereiden en synchroniseren met de website" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 640px" /}

En met `m` krijg je het menu met alles wat de studio kan. Dat was een harde regel voor mezelf: alles wat de commando's kunnen, moet ook in de guided run zitten. Een taak die je alleen via de command line kan doen, is voor mijn co-hosts een taak die niet bestaat.

{#include partials/picture img=page.picture('guided-run-menu.png') alt="Het menu van de guided run, gegroepeerd in Production, Content, Visuals, Publish, Studio en Blog, met onder meer Produce episode, Transcribe, Show notes, Episode artwork, Guest avatar, Podcast host en Website sync" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 640px" /}

En ja, er is ook een about-scherm, met ons drie in Unicode-art.

{#include partials/picture img=page.picture('guided-run-about.png') alt="Het about-scherm van JCast Studio: de drie hosts en het JCast-logo in Unicode-art, met de versie, jcast.dev en de namen Oumaima Zerouali, Viktor Van Steenweghen en Maarten Casteels" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 640px" /}

## Wat eruit komt

Uiteindelijk telt het resultaat. Per aflevering houdt de studio één map bij. Zo ziet die eruit voor onze [special met Josh Long](/episodes/s02-special-josh-long-over-ai-de-jvm-en-vijftien-jaar-spring-developer-advocacy/). Een paar mappen met eerdere pogingen heb ik voor de duidelijkheid weggelaten.

{#include partials/picture img=page.picture('afleveringsmap.png') alt="De map van de special met Josh Long: source.mp3 als opname, daarna het transcript als JSON en tekst, de afleveringspagina index.md, de achtergrond, de cover in drie formaten, de social card, het Instagram-beeld, de posts voor Bluesky, LinkedIn en Instagram, een archief om te delen en een map met logs; apart de avatar van Josh in guests/josh-long" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 640px" /}

Eén bestand gaat erin, de rest komt eruit.

Het beeldmodel maakt alleen de achtergrond. Het logo, de titel en de naam van de gast zet de studio er zelf op, zodat de layout klopt, ook bij een lange titel.

<div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 1.5rem; margin: 2rem 0;">
  <div>
    {#include partials/picture img=page.picture('voorbeeld-achtergrond.png') alt="De achtergrond die het beeldmodel maakte: een lichte beige vlakte met een stippenraster, enkele zeshoeken en cirkels" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 320px" /}
    <p style="text-align: center; font-size: 0.9rem; color: #666; margin-top: 0.5rem;">De achtergrond van het beeldmodel</p>
  </div>
  <div>
    {#include partials/picture img=page.picture('voorbeeld-cover.png') alt="De afgewerkte cover van de special met Josh Long: dezelfde achtergrond met de drie JCast-hosts als illustratie, het JCast-logo, de titel van de aflevering en een label met de naam Josh Long" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 320px" /}
    <p style="text-align: center; font-size: 0.9rem; color: #666; margin-top: 0.5rem;">De cover die de studio ervan maakt</p>
  </div>
</div>

Voor de gast maakt de studio een avatar op basis van een referentiefoto, en voor socials een social card en een beeld voor Instagram.

<div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 1.5rem; margin: 2rem 0;">
  <div>
    {#include partials/picture img=page.picture('voorbeeld-avatar.png') alt="De gegenereerde avatar van Josh Long: een illustratie met bril en een bordeauxrode trui" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 320px" /}
    <p style="text-align: center; font-size: 0.9rem; color: #666; margin-top: 0.5rem;">De gastavatar</p>
  </div>
  <div>
    {#include partials/picture img=page.picture('voorbeeld-instagram.png') alt="Het Instagram-beeld van de special met Josh Long: het label Special, de titel, de naam van de gast en onderaan Nu op Spotify en @jcast_crew" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 320px" /}
    <p style="text-align: center; font-size: 0.9rem; color: #666; margin-top: 0.5rem;">Het beeld voor Instagram</p>
  </div>
</div>

{#include partials/picture img=page.picture('voorbeeld-social-card.png') alt="De social card van de special met Josh Long: het JCast-logo, het label Special, de titel van de aflevering en de naam van de gast" class="" style="max-width: 100%; height: auto; border-radius: 8px;" sizes="(max-width: 768px) 100vw, 640px" /}

En dit is de post die de studio voor Bluesky schreef, in mijn stem:

> Ik dacht dat AI en de JVM twee aparte verhalen waren. Josh Long, Spring Developer Advocate, zag dat anders. Met Oumaima en Viktor praatten we met hem over hype, abstractie en vijftien jaar Spring. Het gesprek is in het Engels, maar wel de moeite waard. 🎙️

Daarnaast maakt de studio de reels, en zet ze de aflevering op Transistor en op deze website. Het enige wat we nog zelf doen, is opnemen, nalezen en op "posten" drukken.

Zelfs voor deze blogpost: de cover en de social card bovenaan komen uit `jcast-studio blog-assets`.

## Hoe het gebouwd is

Voor wie het wil weten, de korte versie:

* **Java 25, Maven en [JBang](https://www.jbang.dev/).** Records waar het kan, sealed types voor uitkomsten, geen Spring en geen Quarkus. Het is een terminaltool die snel moet starten.
* **[PicoCLI](https://picocli.info/)** voor de commando's, **TamboUI** voor de guided run, **[avaje-inject](https://avaje.io/inject/)** voor dependency injection en **[Jackson 3](https://github.com/FasterXML/jackson)** voor JSON en YAML.
* **Eén klasse per use case**, met één `execute`-methode die een `Outcome` teruggeeft. Validatie volgt het [Notification-patroon van Martin Fowler](https://martinfowler.com/articles/replaceThrowWithNotification.html): alle fouten worden verzameld voor er iets gebeurt, in plaats van te stoppen bij de eerste exception.
* **Business rules staan in de code met hun id**, zoals `UC-015 BR-008`. Elke test verwijst naar de stap of de regel die hij bewaakt. Een use case gaat pas naar "Tested" als een audit bevestigt dat elke stap en elke regel echt getest is. Vandaag staan er 11 van de 24 op Tested.
* **Geen enkele test praat met een echte API.** Deepgram, Anthropic, OpenAI, Transistor en Cloudinary worden nagebootst met [WireMock](https://wiremock.org/). ImageMagick en ffmpeg worden vervangen door een nep-programma dat zijn argumenten bijhoudt. De end-to-end tests starten de echte applicatie, en de guided run wordt getest in een pseudo-terminal. Samen ruim 2200 tests.
* **Lokaal waar het kan.** Transcriberen met [faster-whisper](https://github.com/SYSTRAN/faster-whisper), tekst met een lokaal [Ollama](https://ollama.com/)-model, masteren met ffmpeg. Handig als je geen API-keys wil doorgeven aan je co-hosts.

## Samen met AI

Ik heb dit, net als de website, niet alleen gebouwd. Ik werkte met [Claude Code](https://claude.com/claude-code), maar met een duidelijke rolverdeling.

Het zwaarste model schrijft mee aan de specificaties, reviewt elke wijziging en stelt de vragen als iets niet duidelijk is. Mechanisch werk, zoals documenten gelijktrekken, gaat naar een klein model. En losse klassen tegen een vastgelegde interface laat ik schrijven door `qwen3-coder`, een model dat gewoon op mijn eigen machine draait.

Elke diff wordt nagekeken voor hij gecommit wordt, ook die van de AI.

Daarom krijgt elk model een use case met genummerde business rules, en geen vrije opdracht. Verwijst een test of een stuk code naar een regel die niet in de use case staat, dan valt dat op in de review.

## Wat Bash ons opleverde

Bash was een snelle manier om te ontdekken wat we nodig hadden. De regels die nu in de use cases staan, komen grotendeels uit die scripts: ik heb ze er bij de reverse engineering uitgehaald.

Nu staan ze op een plek waar een compiler meekijkt, waar elke regel een test heeft en waar Oumaima en Viktor via de guided run een aflevering kunnen afwerken zonder de commando's te kennen.

---

**Benieuwd naar de content achter deze tech?** Luister naar onze [laatste aflevering](https://jcast.dev/episodes/).

**Feedback of vragen?** Bereik ons via:
- **Instagram:** [@jcast_crew](https://www.instagram.com/jcast_crew/)
- **Email:** hello.jcast@gmail.com
