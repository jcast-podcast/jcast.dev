---
slug: "2026-12-11-jcast-dev-draait-op-quarkus-roq"
title: "jcast.dev draait nu op Quarkus Roq: van Hugo naar Java"
date: 2026-12-11
authors:
  - id: "maarten_casteels"
summary: "We zijn Java-developers met een website in Go-templates. Dat klopte niet. Daarom draait jcast.dev nu op Quarkus Roq: waarom we migreerden, hoe AI Unified Process ons eerst een kaart gaf, en wat we bij foojay.io gingen afkijken om onze build te bewaken."
image: "thumbnail.webp"
image_alt: "Het JCast-logo met de tekst: van Hugo naar Quarkus Roq, jcast.dev draait nu op Java"
social_image: "social.png"
topics:
  - "Java"
  - "Tooling"
  - "AI"
draft: false
---

In januari schreven we [hoe we jcast.dev bouwden met Hugo, Terraform en AWS](/blog/2026-01-11-ontstaan-van-jcast-dev/). Dat werkte. Snel, goedkoop en eenvoudig te hosten.

Maar er wrong iets.

We maken een podcast over Java. We zijn alle drie Java-developers. En onze eigen website hing aan elkaar met Go-templates.

Vandaag draait jcast.dev op [Quarkus Roq](https://iamroq.dev/). Je ziet er als bezoeker weinig van, en dat was ook de bedoeling. In deze blogpost vertel ik waarom we het toch deden, hoe we het aangepakt hebben en wat we onderweg schaamteloos bij anderen gingen afkijken.

## Waarom niet gewoon bij Hugo blijven?

Hugo is een uitstekende static site generator. Daar ligt het niet aan.

Het probleem was wat er in onze templates terechtgekomen was. Een website over een podcast lijkt simpel: wat Markdown, een paar lijstjes, klaar. Tot je begint op te tellen.

Afleveringen krijgen een badge als S02E05, maar een special niet. Gerelateerde content zoekt eerst afleveringen met dezelfde gast, daarna inhoud met overlappende onderwerpen. Datums moeten in het Nederlands. Elke pagina krijgt gestructureerde data voor zoekmachines, met hosts en gasten in de juiste rol.

Al die regels zaten in Go-templates. Het partial voor die gestructureerde data alleen al was 460 lijnen lang. Geen compiler die meekijkt. Geen tests. En elke keer als ik er iets in moest aanpassen, zat ik eerst tien minuten de syntax op te zoeken.

Ja, echt. Voor iets wat ik in Java in vijf minuten zou schrijven.

[Quarkus Roq](https://quarkus.io/extensions/io.quarkiverse.roq/quarkus-roq/) is een static site generator bovenop Quarkus. De content blijft Markdown met front matter, de templates worden Qute, en alles wat logica is, schrijf je gewoon in Java. Met een IDE die snapt wat je doet, en met tests.

Dat was voor ons de doorslag.

## Eerst een kaart, dan pas verhuizen

Een migratie begint niet met code. Ze begint met de vraag: wat doet het huidige systeem eigenlijk allemaal?

Bij een website die je zelf gebouwd hebt, denk je dat je dat weet. Tot je merkt dat er regels in zitten die je allang vergeten bent. Thumbnails die op een oud adres bereikbaar moeten blijven omdat iemand er ooit naar gelinkt heeft. Onderwerpen die op een kaartje maar met drie getoond worden. Een oude front matter-sleutel `guest:` die nog altijd gelezen werd.

Daarom zijn we niet begonnen met herschrijven, maar met reverse engineering. Met de [reverse-engineer skill](https://github.com/ai-unified-process/marketplace/tree/main/aiup-core/skills/reverse-engineer) van [AI Unified Process](https://unifiedprocess.ai/), de aanpak van Simon Martinelli, lieten we de bestaande site eerst in kaart brengen. Daar kwamen acht use cases uit, van "afleveringen bekijken" tot "een geplande aflevering releasen", met hun business rules. Plus een entiteitenmodel van een dozijn entiteiten: afleveringen, seizoenen, personen, onderwerpen, luisterplatformen en hoe ze samenhangen.

Dat was onze checklist tijdens de migratie. Elke business rule moest ergens terechtkomen: in een Java-methode, een template of een test.

En die checklist is gebleven. De use cases staan in de repository, naast de code. Elke use case heeft zijn eigen testklasse, en elke test verwijst naar de stap of de regel die hij bewaakt. Een use case krijgt pas de status "Tested" als een audit bevestigt dat elke stap en elke regel echt getest wordt. Verandert er later een regel, dan weet je meteen welke test mee moet.

## Hoe de verhuis verliep

Het meeste werk zat in wat je niet ziet.

**De content bleef zoals ze was.** Afleveringen en blogposts zijn nog altijd mappen met een `index.md` en hun afbeeldingen. JCast Studio, onze [podcast-pipeline](/blog/2026-06-03-jcast-studio/), hoeft daardoor nauwelijks iets anders te doen. Een paar kleine dingen veranderden wel: elk blogartikel heeft nu een `slug`, show notes staan gewoon onderaan de aflevering, en de onderwerpen in `data/topics.yaml` zijn een lijst met een id, een naam en een beschrijving.

**De templates werden Qute.** Layouts en partials, net als vroeger, maar zonder logica erin.

**De logica werd Java.** Badges, seizoenen, gerelateerde content, Nederlandse datums en die gestructureerde data van 460 lijnen: alles zit nu in een handvol Java-klassen. Leesbaar, refactorbaar en getest.

**Elk adres bleef hetzelfde.** Dat was de belangrijkste eis. Een link naar een aflevering die je vorig jaar deelde, moet blijven werken. We hebben de uitvoer van de oude Hugo-site naast de nieuwe gelegd, en een test genereert bij elke build de volledige site en controleert dat elke aflevering en elk artikel nog op zijn adres staat. Vlak voor de overstap hebben we de nieuwe build nog eens tegen de sitemap van de live Hugo-site gehouden: geen enkel adres kwijt.

Ik heb dit niet alleen gedaan. Ik werkte samen met [Claude Code](https://claude.com/claude-code): de reverse engineering, de migratie zelf en daarna een opkuisronde met de inspecties van IntelliJ, via de MCP-server van de IDE. Ik stuurde bij, keurde af en gaf de richting aan. Het voelde minder als code genereren en meer als pair programming met iemand die niet moe wordt van 460 lijnen JSON-LD.

## Goed gejat is half gewonnen

Een site bouwen is één ding. Ervoor zorgen dat ze heel blijft, is iets anders.

Daarvoor zijn we gaan kijken bij [foojay.io](https://foojay.io/). Hun website is ook een static site, met een stevige set [GitHub Actions-workflows](https://github.com/foojayio/website/tree/main/.github/workflows) eromheen. Onze front matter-check was al op hun aanpak geïnspireerd. Nu hebben we er nog een paar dingen bij genomen:

* **Een linkcheck op de gebouwde site.** Naar het voorbeeld van hun [BuiltSite-check](https://github.com/foojayio/website/blob/main/scripts/validate/BuiltSite.java) leest een script na elke build alle gegenereerde pagina's en controleert of elke interne link, afbeelding en speler naar iets bestaands wijst. Vandaag zijn dat er bijna 3000. Een kapotte link uit een template houdt de deploy tegen. Een tikfout in de tekst van een artikel geeft een waarschuwing. Die mag de release van de volgende aflevering niet blokkeren.
* **Publiceren op de juiste datum.** Een artikel met een datum in de toekomst bleef vroeger offline tot er toevallig iets anders gepusht werd. Nu kijkt een workflow elke ochtend of er iets zijn datum bereikt heeft dat nog niet live staat, en deployt dan.
* **Eén deploy tegelijk.** Twee pushes kort na elkaar konden twee uploads naar S3 starten die elkaar in de weg lopen. Nu wacht de tweede netjes.
* **Een eerlijke sitemap.** Elke pagina krijgt de datum van de laatste commit die haar veranderde, niet het moment van de build. Anders vertel je zoekmachines bij elke deploy dat je hele site net veranderd is.

Bedankt, foojay. Beter goed gejat dan slecht bedacht.

## Verhuizen zonder dode links

Dat elk adres bleef, is mooi voor deze migratie. Maar een site staat niet stil. Vroeg of laat willen we de structuur herbekijken: een andere indeling van de afleveringen, een betere naam voor een blogpost. En dan verhuist een pagina.

Daarvoor hebben we nu aliases. Verhuist een pagina, dan zet je haar oude adres in de front matter:

```yaml
aliases:
  - "/episodes/s01e01-oude-naam/"
```

Roq maakt op dat oude adres een kleine pagina die je meteen doorstuurt naar het nieuwe. Zoekmachines krijgen te horen dat ze die doorverwijzing niet moeten indexeren, maar de nieuwe pagina wel.

Het belangrijkste zit er rond. Een alias vergeten kan niet meer: voor elke pull request en elke deploy halen we de sitemap van de live site op, en elk adres dat daarin staat, moet in de nieuwe build terug te vinden zijn. Als pagina of als doorverwijzing. Is een adres weg, dan stopt de build en zegt ze welke alias er ontbreekt. De front matter-check weigert een alias die al het adres van een andere pagina is, of die op twee pagina's staat. En IndexNow krijgt zowel het nieuwe als het oude adres door, zodat zoekmachines de verhuis meteen zien.

Een link in onze eigen tekst naar een oud adres werkt nog, maar de linkcheck meldt hem. Je lezer verdient de kortste weg.

## Wat de tests nog bovenhaalden

Toen elke business rule een test kreeg, kwamen er een paar dingen boven die scheef zaten. Sommige zaten al in de Hugo-versie, andere waren tijdens de verhuis binnengeslopen:

* **De reacties onder een aflevering waren in het Engels.** Op een Nederlandstalige site. Nu in het Nederlands.
* **Een aflevering zonder seizoen hing nergens bij.** Ze hoort nu gewoon bij seizoen 1.
* **Samenvattingen knipten midden in een woord.** Nu stoppen ze bij het laatste volledige woord.
* **Lege links naar sociale profielen werden toch getoond.** Nu niet meer.
* **De beeldcheck keek maar naar één aflevering.** Nu controleert ze elke aflevering, in elke breedte.
* **Een release kon half lukken.** De nieuwe aflevering, het label en het opruimen van de branch gaan nu in één keer naar GitHub, of helemaal niet.

Niets daarvan was spectaculair. Maar het zijn net de dingen die je pas ziet als iets je er systematisch op wijst.

## Afbeeldingen: dan maar zelf

Eén ding miste ik meteen. Hugo maakte van elke afbeelding automatisch kleinere versies, in WebP en in JPEG, zodat je browser kan kiezen wat past. Roq doet dat niet. Zonder die stap downloadt je gsm een thumbnail van 1200 pixels om ze 120 pixels breed te tonen.

Dat wilden we niet live zetten. Dus hebben we het zelf gebouwd, in Java natuurlijk.

Elke thumbnail en elk portret bestaat nu in drie breedtes, als WebP en als JPEG. Een kleine Java-klasse maakt ze bij de eerste vraag aan en bewaart ze. Dezelfde code werkt in dev mode en bij het genereren van de site, dus wat je lokaal ziet, is wat er online komt. Onderweg hebben we ook de `sizes` rechtgezet, zodat de browser weet hoe groot een afbeelding echt getoond wordt. Daar zat Hugo bij ons trouwens ook naast. Op de lijst met afleveringen scheelt dat zo'n twee derde van de kilobytes, en bij de blogposts met veel foto's nog veel meer.

## Wat we onderweg kwijtspeelden

Eerlijk is eerlijk: niet alles kwam mee. De typografische aanhalingstekens zijn rechte geworden, en de aparte RSS-feed per onderwerp is weg. De feeds voor alles, voor de afleveringen en voor de blog bestaan nog.

Daar kunnen we mee leven. Een site waar we zonder schrik aan durven te werken, is meer waard.

## Zelf eens rondkijken

De code staat op [GitHub](https://github.com/jcast-podcast/jcast.dev). Wil je hem lokaal draaien, dan heb je Java 25 nodig, en verder niets:

```bash
./mvnw quarkus:dev
```

Dat start de site op `http://localhost:8080`, met live reload en inclusief drafts en geplande artikels. Maven hoef je niet te installeren, de wrapper regelt dat.

Werk je zelf aan een site in een taal die niet de jouwe is? Of heb je al ervaring met Roq? Laat het ons weten. We zijn benieuwd.
