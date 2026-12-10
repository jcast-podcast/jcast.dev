---
season: 2
episode: 3
title: "Wie is er eigenlijk in charge: jij of je agent?"
date: 2026-07-06
description: "In deze aflevering schuift software architect Jeroen Bastijns aan voor een tweede keer en babbelen we over hoe AI stilletjes maar zeker in elke ontwikkelworkflow is geslopen. We hebben het over agent-harnesses, token-gebruik, het belang van goede skills en sensors, en de vraag wie er eigenlijk nog de baas is als je agents voor je aan het werk zet. Een eerlijk en herkenbaar gesprek voor iedereen die al eens zijn AI-setup heeft overengineered of gewoon benieuwd is waar dit allemaal naartoe gaat."
topics:
  - "AI"
  - "Tooling"
  - "Architectuur"
thumbnail: "/images/thumbnails/s02e03-wie-is-er-eigenlijk-in-charge-jij-of-je-agent.webp"
social_image: "social.png"
player: "https://share.transistor.fm/e/77b9598c"
transistor_id: "3325914"
section: episodes
guests:
  - id: "jeroen-bastijns"
---

Hoe werk je goed samen met AI, en wie houdt er dan nog de touwtjes in handen? Software architect **Jeroen Bastijns** schuift voor de tweede keer aan en praat met ons over agent-harnesses, skills, token-gebruik en waarom kritisch denken belangrijker wordt, niet minder.

## Show notes

### Wat komt aan bod?

- Waarom organisaties nog worstelen met AI op teamniveau
- AI als sparringpartner: referenties vragen, en opties in plaats van één antwoord
- Eén orchestrator met subagents, of één agent met telkens een nieuwe context
- Lokale en kleinere modellen voor specifieke taken
- Harness engineering: guides die je agent sturen en sensors die feedback geven
- Beginnen met skills in een project, en ze niet overengineeren
- Lezen als belangrijkste skill, en een team dat zijn agents begrijpt
- Token-gebruik, MCP-servers en welke skill een agent echt gebruikte
- Maakt AI een team sterker of luier?
- Kritisch denken en meedenken met de business

### Tools en bronnen

- [Harness engineering for coding agent users](https://martinfowler.com/articles/harness-engineering.html): het artikel van Birgitta Böckeler (Thoughtworks) over guides en sensors, het kader dat Jeroen uitlegt
- [martinfowler.com](https://martinfowler.com/): de blog die Jeroen volgt
- [Thoughtworks Technology Podcast](https://www.thoughtworks.com/insights/podcasts/technology-podcasts): de podcast die Jeroen aanraadt
- [ArchUnit](https://www.archunit.org/): je Java-architectuur testen als unit test, een sensor die snel feedback geeft
- [SonarQube](https://www.sonarsource.com/products/sonarqube/): statische analyse die bijvoorbeeld een te lange methode of te veel parameters meldt
- [Model Context Protocol](https://modelcontextprotocol.io/): de standaard achter de MCP-servers, waarvan elke tooldefinitie tokens kost
- [Qwen Code](https://github.com/QwenLM/qwen-code): de coding agent die Maarten lokaal draait
- [Gas Town](https://github.com/gastownhall/gastown): een omgeving waarin een zwerm agents samenwerkt
- [Zen Browser](https://zen-browser.app/): de rustige, op Firefox gebaseerde browser van Maarten

### Luister ook

- [S02E04: Het werkt... maar is het goed?](/episodes/s02e04-het-werkt-maar-is-het-goed/): Maarten werkt daar het idee uit dat elke taak eigenlijk een taak voor twee personen is

### Quick fire

Vanaf 43:58 in de aflevering.

| Wie | Vraag | Antwoord |
|---|---|---|
| Jeroen | Architectuur bespreek je met mensen of met AI? | Met mensen |
| Viktor | Goede prompts aan AI of goede vragen aan mensen? | Goede vragen aan mensen: daar leert hij het meest van |
| Viktor | Beter programmeren met een mens of met AI? | Met een mens |
| Viktor | Maakt AI teams sterker of luier? | Sterker |

## Het gesprek in detail

Jeroen Bastijns is geen onbekende voor de JCast-luisteraars: de software architect bij Sopra Steria is voor de tweede keer te gast en dat merkte je meteen aan het vlotte gesprek dat op gang kwam. Deze keer duiken Oumaima, Maarten en Viktor samen met hem in de wereld van AI-agents, prompt engineering en de vraag hoe je dat allemaal op een gezonde manier integreert in je dagelijkse werk als developer of architect. Want AI is niet meer weg te denken, maar hoe je er goed mee samenwerkt, dat is nog lang niet voor iedereen even duidelijk.

Een groot deel van het gesprek gaat over hoe organisaties worstelen met het implementeren van AI op teamniveau. Individuele enthousiastelingen zijn er genoeg, maar duidelijke richtlijnen, do's en don'ts op organisatieniveau ontbreken vaak nog. Jeroen en Viktor benoemen ook hoe snel alles verandert: wat vorige week nog de standaard was, is vandaag al achterhaald. Dat maakt het moeilijk om een vaste werkwijze te hanteren, en zorgt er ook voor dat je als developer snel verdwaalt in een zee van tools, modellen en aanpakken.

Jeroen brengt een interessant kader aan op basis van artikels van Birgitta Böckeler uit het ThoughtWorks-team, die AI-agents beschouwt als een soort ui met lagen. De kern is het taalmodel zelf, daarrond zit je tooling zoals GitHub Copilot of Cursor, en de buitenste laag is je eigen harnas dat je zelf bouwt. Dat harnas bestaat uit twee delen: guidelines die je agent richting geven, en sensors die feedback teruggeven. Die sensors kunnen deterministisch zijn, zoals je compiler, linting of unit tests, maar ook niet-deterministisch, zoals checks op domeinconcepten of security guidelines die moeilijk automatisch te valideren zijn. Het is een manier van denken die het gesprek een mooie structuur geeft en meteen veel praktische vragen oproept.

Viktor en Maarten delen ook hun eigen ervaringen, van het opzetten van een volledig geautomatiseerde podcast-workflow met meerdere AI-agents tot het draaien van lokale modellen en het experimenteren met MCP-servers. Een terugkerend pijnpunt is token-gebruik: hoe meer tools en agents je aan elkaar koppelt, hoe sneller de kosten oplopen. Jeroen haalt aan dat je model bewust moet kiezen en dat een groot deel van je winst zit in hoe je je context opbouwt, niet enkel in welk model je gebruikt. Viktor merkt ook op dat het in Copilot moeilijk te valideren is welke skills een agent effectief heeft gebruikt, wat de roep om betere observability in agent-workflows alleen maar groter maakt.

Een rode draad die door het hele gesprek loopt, is de vraag wat er menselijk blijft in dit werk. Kritisch denken, sparren met collega's, begrijpen wat je agent nu eigenlijk aan het doen is: het zijn skills die belangrijker worden, niet minder. Jeroen benoemt dat de beste skill die je nu kunt hebben misschien wel gewoon lezen is, en durven vragen stellen bij wat er gevraagd wordt door een klant. Viktor geeft eerlijk toe dat hij zelf soms moeite heeft om een oplossing in vraag te stellen als die er op het eerste gezicht goed uitziet. En Maarten sluit mooi af met de gedachte dat AI teams sterker kan maken, maar ook luier, en dat het uiteindelijk jouw eigen verantwoordelijkheid is wat je doet met de tijd die vrijkomt.

Luister zeker mee en laat je inspireren door een gesprek dat zowel praktisch als eerlijk is over waar we nu staan met AI in softwareontwikkeling.
