---
season: 2
episode: 4
title: "Het werkt... maar is het goed?"
date: 2026-08-03
description: "In deze aflevering duiken Oumaima, Viktor en Maarten volop in een onderwerp waar elke developer vroeg of laat mee worstelt: clean code. Ze babbelen over technical debt, de spanning tussen snelheid en kwaliteit, legacy codebases vol handtekeningen van collega's die allang vertrokken zijn, en de vraag of clean code eigenlijk ooit botst met een harde deadline. Eerlijk, herkenbaar en met genoeg frustratie om zelf ook even in je eigen codebase te gaan kijken."
topics:
  - "Clean Code"
  - "Software Engineering"
  - "Developer Life"
thumbnail: "/images/thumbnails/s02e04-het-werkt-maar-is-het-goed.webp"
social_image: "social.png"
player: "https://share.transistor.fm/e/843970b0"
transistor_id: "3432914"
section: episodes
---

Wanneer is code clean, en wanneer is het gewoon perfectionisme? Oumaima, Viktor en Maarten babbelen over legacy code met tien namen in één klasse, afspraken die niemand opschreef, pair programming en die FIXME die er na jaren nog altijd staat.

## Show notes

### Wat komt aan bod?

- Wat is clean voor jou, en wat voor je collega?
- Legacy code: tien namen in één klasse en tien stijlen van testen
- Afspraken die niemand opschreef, en een consultant die het "even komt oplossen"
- Verouderde gewoontes: `get(0)`, `public` testmethodes en zwakke wachtwoorden op productie
- Opkuisen tijdens je werk: in dezelfde pull request of in een aparte?
- Formatter en linting op voorhand, in plaats van discussies over spaties in een review
- Trunk-based development: compileren en formatteren voor je pusht
- De gebroken ruit, of het ezelsoor in een geleend boek
- Elke taak voor twee personen: pair programming als ingebouwde code review
- Code reviews in de tijd van SVN, en code op papier
- Kritisch zijn over je eigen code
- Een harde deadline: minder tests, maar nooit geen tests
- Naamgeving is een kunst

### Tools en bronnen

- [JEP 431: Sequenced Collections](https://openjdk.org/jeps/431): sinds Java 21 bestaat `getFirst()`, je hoeft geen `get(0)` meer te schrijven
- [JEP 512: Compact Source Files and Instance Main Methods](https://openjdk.org/jeps/512): een `main`-methode zonder `public static`
- [JUnit: testklassen en testmethodes](https://docs.junit.org/current/writing-tests/test-classes-and-methods.html): sinds JUnit 5 hoeven ze niet meer `public` te zijn
- [Trunk-based development](https://trunkbaseddevelopment.com/): de manier van werken in Maartens laatste teams
- [Broken windows theory](https://nl.wikipedia.org/wiki/Broken_windows_theory): de theorie van de gebroken ruiten die Viktor aanhaalt
- [On Pair Programming](https://martinfowler.com/articles/on-pair-programming.html): Birgitta Böckeler en Nina Siessegger over de voor- en nadelen van samen programmeren

### Luister ook

- [S02E03: Wie is er eigenlijk in charge: jij of je agent?](/episodes/s02e03-wie-is-er-eigenlijk-in-charge-jij-of-je-agent/): Maarten komt daar terug op het idee dat een taak eigenlijk voor twee personen is

### Quick fire

Vanaf 45:41 in de aflevering.

| Wie | Vraag | Antwoord |
|---|---|---|
| Viktor | Comments in code of zelfverklarende code? | Zelfverklarende code |
| Viktor | Een lange functienaam of een korte met comment? | Een lange functienaam |
| Maarten | Een TODO met FIXME, of meteen fixen? | "Ik heb veel FIXME's geschreven in mijn leven." Ze staan er nog altijd. |
| Maarten | Eén grote pull request of 20 kleine? | 20 kleine, als ze nuttig zijn |
| Maarten | Code die jij snapt of code die je team snapt? | Code die het team snapt |

## Het gesprek in detail

In deze aflevering trekken Oumaima, Viktor en Maarten meteen voluit. Het vertrekpunt is simpel: wat betekent clean code eigenlijk, en wanneer houdt netjes werken op en begint perfectionisme? Iedereen heeft er een mening over, maar de realiteit op de werkvloer is zelden zo zwart-wit als de boeken het voorstellen.

Een groot deel van het gesprek draait rond de frustratie van werken op legacy projecten. Oumaima beschrijft een codebase waar ze tien namen tegenkomt in één klasse, telkens van iemand die intussen alweer vertrokken is. Viktor herkent de verwarring van een eerste project zonder duidelijke structuur. En Maarten kent het gevoel maar al te goed van ergens binnenkomen als consultant terwijl alles al in brand staat, met de verwachting dat hij het in twee dagen omgooit. Spoiler: zo werkt het niet.

De drie bespreken ook hoe afspraken over codekwaliteit vaak gewoon ontbreken. Niet omdat niemand het belangrijk vindt, maar omdat iedereen ervan uitgaat dat het toch wel duidelijk is. Linting tools, formatter configs, pull request conventies: ze bestaan, maar worden zelden consequent afgedwongen. Maarten stelt dat veel van die discussies overbodig zouden zijn als de tooling gewoon op voorhand goed was ingesteld. Over spaties en accolades in een pull request reviewen terwijl de formatter het probleem in één klik oplost, dat is gewoon energie verspillen.

Een van de interessantste wendingen in de aflevering is de discussie over pair programming. Maarten verdedigt het idee dat veel taken eigenlijk altijd al voor twee personen bedoeld waren, ook al worden ze ingeschat voor één. Als je samen werkt, heb je meteen een code review, leer je de codebase sneller kennen en is de kans op sluipende rommel een stuk kleiner. De theorie van de gebroken ruit komt ook langs: als er al een ezeloor in het boek zit, voelt een tweede er een heel stuk minder erg aan. Maar Viktor en Maarten zijn het erover eens dat dat eigenlijk geen excuus is, hoe begrijpelijk het psychologisch ook is.

Tijdens de quickfire ronde kiezen de drie voor zelfverklarende code boven comments, voor lange functienamen boven korte met toelichting, en voor kleine pull requests boven één grote. Maarten geeft ook eerlijk toe dat hij in zijn leven heel wat FixMe-comments heeft geschreven die er vandaag nog altijd staan. De moraal van het verhaal is misschien wel dat clean code minder een kwestie is van regels kennen, en meer van attitude en de bereidheid om er telkens opnieuw voor te kiezen.

Als je zelf ooit een FixMe hebt laten staan die je allang had willen oplossen, of als je weet hoe het voelt om code te erven van tien naamloze voorgangers, dan is deze aflevering precies wat je nodig hebt. Luister mee en laat weten hoe jij de balans probeert te bewaren.
