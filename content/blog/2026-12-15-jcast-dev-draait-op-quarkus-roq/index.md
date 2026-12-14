---
slug: "2026-12-15-jcast-dev-draait-op-quarkus-roq"
title: "jcast.dev draait nu op Quarkus Roq: van Hugo naar Java"
date: 2026-12-15
aliases:
  - "/blog/2026-12-11-jcast-dev-draait-op-quarkus-roq/"
authors:
  - id: "maarten-casteels"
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

Vandaag draait jcast.dev op [Quarkus Roq](https://iamroq.dev/). Als bezoeker zie je daar weinig van, en dat was ook de bedoeling. In deze post vertel ik waarom we het toch deden, hoe ik het aangepakt heb en wat we onderweg schaamteloos bij anderen gingen afkijken.

## Waarom niet gewoon bij Hugo blijven?

Aan [Hugo](https://gohugo.io/) zelf lag het niet. Het is snel, het doet wat het belooft, en het heeft ons goed gediend.

Het probleem zat in wat er in onze templates terechtgekomen was. Een website over een podcast lijkt simpel: wat Markdown, een paar lijstjes, klaar. Tot je begint op te tellen.

Afleveringen krijgen een badge als S02E05, maar een special niet. Gerelateerde content zoekt eerst afleveringen met dezelfde gast, daarna inhoud met overlappende onderwerpen. Datums moeten in het Nederlands. Elke pagina krijgt gestructureerde data voor zoekmachines, met hosts en gasten in de juiste rol.

Al die regels zaten in Go-templates. Het partial voor die gestructureerde data alleen al was 460 lijnen lang. Geen compiler die meekijkt. Geen tests. En telkens als ik er iets in moest aanpassen, zat ik eerst tien minuten de syntax op te zoeken.

Ja, echt. Voor iets wat ik in Java in vijf minuten schrijf.

[Quarkus Roq](https://quarkus.io/extensions/io.quarkiverse.roq/quarkus-roq/) is een static site generator bovenop Quarkus. De content blijft Markdown met front matter. De templates worden Qute, de template-engine van Quarkus. En alles wat logica is, schrijf je gewoon in Java. Met een IDE die snapt wat je doet, en met tests.

Dat gaf voor ons de doorslag. Niet omdat Java beter is dan Go, wel omdat wij er elke dag in werken.

## Eerst een kaart, dan pas verhuizen

Een migratie begint voor mij niet met code. Ze begint met een vraag: wat doet het huidige systeem eigenlijk allemaal?

Bij een site die je zelf gebouwd hebt, denk je dat je dat weet. Tot je regels tegenkomt die je allang vergeten was. Thumbnails die op een oud adres bereikbaar moeten blijven, omdat iemand er ooit naar gelinkt heeft. Onderwerpen die op een kaartje maar met drie getoond worden. Een oude front matter-sleutel `guest:` die nog altijd gelezen werd.

Daarom ben ik niet begonnen met herschrijven, maar met reverse engineering: de bestaande site uitpluizen tot je op papier hebt wat ze doet. Daarvoor gebruikte ik de [reverse-engineer skill](https://github.com/ai-unified-process/marketplace/tree/main/aiup-core/skills/reverse-engineer) van [AI Unified Process](https://unifiedprocess.ai/), de aanpak van [Simon Martinelli](https://martinelli.ch/). Daar kwamen acht use cases uit, van "afleveringen bekijken" tot "een geplande aflevering releasen", elk met hun business rules. Plus een entiteitenmodel met dertien entiteiten: afleveringen, seizoenen, personen, onderwerpen, luisterplatformen en hoe ze samenhangen.

Dat werd mijn checklist tijdens de migratie. Elke business rule moest ergens terechtkomen: in een Java-methode, een template of een test.

En die checklist is gebleven. De use cases staan in de repository, naast de code. Elke use case heeft zijn eigen testklasse, en elke test verwijst naar de stap of de regel die hij bewaakt. Een use case krijgt pas de status "Tested" als een audit bevestigt dat elke stap en elke regel echt getest wordt. Verandert er later een regel, dan weet je meteen welke test mee moet.

Dat is voor mij de echte winst. Niet de nieuwe generator, wel dat de regels van onze site nu ergens opgeschreven staan.

## Hoe de verhuis verliep

Het meeste werk zat in wat je niet ziet.

**De content bleef zoals ze was.** Afleveringen en blogposts zijn nog altijd mappen met een `index.md` en hun afbeeldingen. Daardoor moet JCast Studio, onze [podcast-pipeline](/blog/2026-06-03-jcast-studio/), nauwelijks iets anders doen. Een paar kleine dingen veranderden wel: elk blogartikel heeft nu een `slug`, show notes staan gewoon onderaan de aflevering, en de onderwerpen in `data/topics.yaml` zijn een lijst met een id, een naam en een beschrijving.

**De templates werden Qute.** Layouts en partials, net als vroeger. Maar zonder logica erin.

**De logica werd Java.** Badges, seizoenen, gerelateerde content, Nederlandse datums en die gestructureerde data van 460 lijnen: alles zit nu in een handvol Java-klassen. Leesbaar, refactorbaar en getest.

**Elk adres bleef hetzelfde.** Dat was de belangrijkste eis. Een link naar een aflevering die je vorig jaar deelde, moet blijven werken. We legden de uitvoer van de oude Hugo-site naast de nieuwe, en bij elke build genereert een test de volledige site en controleert dat elke aflevering en elk artikel nog op zijn adres staat. Vlak voor de overstap hielden we de nieuwe build nog eens tegen de sitemap van de live Hugo-site. Geen enkel adres kwijt.

Ik heb dit niet alleen gedaan. Ik werkte samen met [Claude Code](https://claude.com/claude-code): voor de reverse engineering, voor de migratie zelf en daarna voor een opkuisronde met de inspecties van IntelliJ, via de MCP-server van de IDE. Ik stuurde bij, keurde af en gaf de richting aan. Het voelde minder als code genereren en meer als pair programming met iemand die niet moe wordt van 460 lijnen JSON-LD.

## Goed afgekeken

Een site bouwen is één ding. Ervoor zorgen dat ze heel blijft, is iets anders.

Daarvoor moesten we niet ver zoeken. [Frank Delporte](https://webtechie.be/), die je misschien nog kent uit [S02E01](/episodes/s02e01-van-commodore-64-tot-java-champion-code-begrijpelijk-maken/), is een goede vriend. We komen hem een paar keer per jaar tegen, op conferenties en op [BeJUG](https://bejug.github.io/)-avonden, waar hij mee organiseert. Hij verhuisde [foojay.io](https://foojay.io/) van WordPress naar Hugo, en vertelde ons dat hij flink wat werk in de GitHub Actions errond had gestoken.

Dus gingen we kijken. Ook foojay.io is nu een static site, met een stevige set [GitHub Actions-workflows](https://github.com/foojayio/website/tree/main/.github/workflows) eromheen. Onze front matter-check was al op die aanpak geïnspireerd. Nu namen we er nog een paar dingen bij:

* **Een linkcheck op de gebouwde site.** Naar het voorbeeld van hun [BuiltSite-check](https://github.com/foojayio/website/blob/main/scripts/validate/BuiltSite.java) leest een script na elke build alle gegenereerde pagina's en controleert of elke interne link, afbeelding en speler naar iets bestaands wijst. Vandaag zijn dat er bijna 3000. Een kapotte link uit een template houdt de deploy tegen. Een tikfout in de tekst van een artikel geeft een waarschuwing, want die mag de release van de volgende aflevering niet blokkeren.
* **Publiceren op de juiste datum.** Een artikel met een datum in de toekomst bleef vroeger offline tot er toevallig iets anders gepusht werd. Nu kijkt een workflow elke ochtend of er iets zijn datum bereikt heeft dat nog niet live staat, en deployt het dan.
* **Eén deploy tegelijk.** Twee pushes kort na elkaar konden twee uploads naar S3 starten die elkaar in de weg liepen. Nu wacht de tweede netjes.
* **Een eerlijke sitemap.** Elke pagina krijgt de datum van de laatste commit die haar veranderde, niet het moment van de build. Anders vertel je zoekmachines bij elke deploy dat je hele site net veranderd is.

Bedankt, Frank. Beter goed afgekeken dan slecht bedacht.

## Verhuizen zonder dode links

Dat elk adres bleef, is mooi voor deze migratie. Maar een site staat niet stil. Vroeg of laat willen we de structuur herbekijken: een andere indeling van de afleveringen, een betere naam voor een blogpost. En dan verhuist een pagina.

Daarvoor hebben we nu aliases: de oude adressen van een pagina, die naar het nieuwe doorverwijzen. Verhuist een pagina, dan zet je haar oude adres in de front matter:

```yaml
aliases:
  - "/episodes/s01e01-oude-naam/"
```

Roq maakt op dat oude adres een kleine pagina die je meteen doorstuurt naar het nieuwe. Zoekmachines krijgen te horen dat ze die doorverwijzing niet moeten indexeren, maar de nieuwe pagina wel.

Het belangrijkste zit errond. Een alias vergeten kan niet meer. Voor elke pull request en elke deploy halen we de sitemap van de live site op, en elk adres dat daarin staat, moet in de nieuwe build terug te vinden zijn. Als pagina of als doorverwijzing. Is een adres weg, dan stopt de build en zegt ze welke alias er ontbreekt. De front matter-check weigert een alias die al het adres van een andere pagina is, of die op twee pagina's staat. En [IndexNow](https://www.indexnow.org/), de manier waarop we zoekmachines laten weten wat er veranderde, krijgt zowel het nieuwe als het oude adres door. Zo zien zoekmachines de verhuis meteen.

Een link in onze eigen tekst naar een oud adres werkt nog, maar de linkcheck meldt hem. Je lezer verdient de kortste weg.

## Wat de tests nog bovenhaalden

Toen elke business rule een test kreeg, kwamen er een paar dingen boven die scheef zaten. Sommige zaten al in de Hugo-versie, andere waren tijdens de verhuis binnengeslopen:

* **De reacties onder een aflevering waren in het Engels.** Op een Nederlandstalige site. Nu in het Nederlands.
* **Samenvattingen knipten midden in een woord.** Nu stoppen ze bij het laatste volledige woord.
* **Lege links naar sociale profielen werden toch getoond.** Nu niet meer.
* **De beeldcheck keek maar naar één aflevering.** Nu controleert ze elke aflevering, in elke breedte.
* **Een release kon half lukken.** De nieuwe aflevering, het label en het opruimen van de branch gaan nu in één keer naar GitHub, of helemaal niet.

Niets daarvan was spectaculair. Maar het zijn net de dingen die je pas ziet als iets je er systematisch op wijst.

## Afbeeldingen: dan maar zelf

Eén ding miste ik meteen. Hugo [maakte van elke afbeelding automatisch kleinere versies](https://gohugo.io/content-management/image-processing/), in WebP en in JPEG, zodat je browser kan kiezen wat past. Roq doet dat niet. Zonder die stap downloadt je gsm een thumbnail van 1200 pixels om ze 120 pixels breed te tonen.

Dat wilden we niet live zetten. Dus bouwden we het zelf, in Java natuurlijk.

Elke thumbnail en elk portret bestaat nu in drie breedtes, als WebP en als JPEG. Een kleine Java-klasse maakt ze bij de eerste vraag aan en bewaart ze. Dezelfde code werkt in dev mode en bij het genereren van de site: wat je lokaal ziet, is wat er online komt.

Onderweg zetten we ook de `sizes` recht, zodat de browser weet hoe groot een afbeelding echt getoond wordt. Daar zat Hugo bij ons trouwens ook naast. Op de lijst met afleveringen scheelt dat zo'n twee derde van de kilobytes, en bij de blogposts met veel foto's nog veel meer.

## Wat we onderweg kwijtspeelden

Eerlijk is eerlijk: niet alles kwam mee. De typografische aanhalingstekens zijn rechte geworden, en de aparte RSS-feed per onderwerp is weg. De feeds voor alles, voor de afleveringen en voor de blog bestaan nog.

Daar kunnen we mee leven. Een site waar we zonder schrik aan durven te werken, is voor ons meer waard.

## Zelf eens rondkijken

De code staat op [GitHub, in de repository jcast-podcast/jcast.dev](https://github.com/jcast-podcast/jcast.dev). Wil je de site lokaal draaien, dan heb je Java 25 nodig, en verder niets:

```bash
./mvnw quarkus:dev
```

Dat start de site op `http://localhost:8080`, met live reload, inclusief drafts en geplande artikels. Maven hoef je niet te installeren, de wrapper regelt dat.

Wat ik uit deze verhuis meeneem, gaat eigenlijk niet over Hugo of Roq. Een migratie wordt pas beheersbaar als je eerst opschrijft wat het oude systeem doet. Die kaart hebben we nu. En de volgende keer dat er iets moet veranderen aan jcast.dev, begin ik daar.
