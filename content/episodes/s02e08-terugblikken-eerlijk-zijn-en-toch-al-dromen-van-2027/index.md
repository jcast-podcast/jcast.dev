---
season: 2
episode: 8
title: "Terugblikken, eerlijk zijn en toch al dromen van 2027"
date: 2026-12-07
description: "In deze jaareindaflevering blikken Oumaima, Viktor en Maarten terug op 2026: wat hebben ze geleerd, wat zouden ze liever terugdraaien, en hoe heeft AI hun manier van werken veranderd? Van een zelfgebouwde tool voor automatische documentatie over slimme MCP-integraties tot AI-burnout en de vraag wie er eigenlijk verantwoordelijk is voor code in productie, het is een eerlijk en gezellig gesprek geworden. Luister mee en denk ondertussen gerust na over jouw eigen moment van het jaar."
thumbnail: "/images/thumbnails/s02e08-terugblikken-eerlijk-zijn-en-toch-al-dromen-van-2027.webp"
social_image: "social.png"
player: "https://share.transistor.fm/e/f85f6b53"
transistor_id: "3786365"
section: episodes
topics:
  - "AI"
  - "Developer Life"
---

In deze jaareindaflevering gaan Oumaima, Viktor en Maarten eerlijk het jaar 2026 door. Geen LinkedIn-posts vol dankbaarheid, maar een open babbel over ups en downs, gemiste kansen en de dingen die ze toch maar beter anders hadden gedaan. De kerstborrel staat in de agenda en ergens in de backlog sluimert nog dat ene ticket van februari dat bijna klaar is.

AI is dit jaar voor alle drie een constante geweest, al verschilt de verhouding ermee sterk. Viktor is geëvolueerd van veel naar alles met AI doen, wat hem enorm veel ideeën opleverde maar ook een stapel halfafgewerkte projectjes. Oumaima werkte bij een klant waar AI voorlopig niet welkom is, wat ze omschrijft als een paar gemiste kansen. Maarten heeft zijn homelab eindelijk gerealiseerd en er zelfs een blogpost over geschreven, te lezen op [casteels.dev](https://casteels.dev).

Een van de hoogtepunten van het seizoen is het project `DocGen`, een tool die automatisch een eerste versie van documentatie genereert voor een codebase. Oumaima startte het vanuit haar eigen nood als developer bij klanten met tientallen repo's zonder enige documentatie, geïnspireerd door een talk van [Christian Heitzmann](https://www.youtube.com/embed/A8TBUalnfdc) op Devoxx. Maarten verfijnde het daarna door slimmer om te springen met context windows en een kleine graph toe te voegen om de codebase gerichter te doorlopen. De tool werkt voorlopig als IntelliJ-plugin en genereert Markdown, maar er zijn al plannen voor AsciiDoc generatie.

Viktor bouwde zijn eigen logging dashboard bovenop [Archon](https://archon.diy) om te kunnen zien wat zijn AI-agent effectief aan het doen is, welke prompts worden verstuurd, welke MCP-calls er gebeuren en welke scripts worden gebruikt. Hij legde ook uit hoe hij zijn OpenAPI-contract exposeert via een lokale MCP-server, zodat een agent in twee tool calls precies weet welke velden en methodes ergens gebruikt worden. Dat soort slimme koppeling van context maakt agentic development een stuk betrouwbaarder en transparanter.

Het gesprek gaat ook over verantwoordelijkheid en kwaliteit. Code die door een AI gegenereerd wordt, is maar zo goed als de instructies en de bestaande codebase die je meegeeft. Een agent past zich aan aan wat er al staat, ook als dat rommelig is. De hosts zijn het erover eens dat je als developer verantwoordelijk blijft voor wat er in productie belandt, een principe dat dit jaar op Devoxx weer flink werd benadrukt. Testen blijft een pijnpunt, want AI-agenten testen vaak implementatiedetails in plaats van gedrag.

Oumaima deed dit jaar ook mee aan [Coderdojo for Girls](https://coderdojobelgium.be/nl/events/4girlz), waar 65 meisjes uit heel België kennismaakten met Arduino en Scratch. Ze vertelt hoe ze in het begin gefrustreerd was als iets niet begrepen werd, maar al snel besefte dat het aan haar uitleg lag en niet aan de kinderen. Die oefening in geduld en toegankelijk communiceren bleek ook waardevol voor Viktor, die dit jaar voor het eerst trainingen gaf over AI aan mensen die er nog nooit van gehoord hadden. Het aanpassen aan je publiek is een van zijn belangrijkste lessen van het jaar.

Voor 2027 hebben de drie plannen voor meer coole gasten, waarvan er al een paar in de pipeline zitten, en hopen ze rustig maar gestaag verder te groeien. Er liggen ook open source releases in het verschiet, waaronder de huidige versie van Agent World, het creatieve project van Oumaima dat voorlopig enkel met lokale LLM werkt. Zin gekregen om zelf een jaar te reflecteren of gewoon mee te luisteren naar wat er volgend jaar allemaal komen gaat? Abonneer je en blijf op de hoogte.

## Show notes

- [Why Documentation Won't Write Itself, and AI Won't Save You door Christian Heitzmann](https://www.youtube.com/watch?v=A8TBUalnfdc)
- [S02E01 met Frank Delporte](/episodes/s02e01-van-commodore-64-tot-java-champion-code-begrijpelijk-maken/)
- [Special met Kevin Dubois](/episodes/s02-special-quarkus-ai-en-waarom-java-nog-lang-niet-klaar-is/)
- [CoderDojo Belgium](https://coderdojobelgium.be/nl/)
- [CoderDojo 4Girlz](https://coderdojobelgium.be/nl/events/4girlz)
- [JCast merch](/blog/2026-01-25-jcast-merch/)
- [Mijn GitOps homelab op casteels.dev](https://casteels.dev/posts/202609-mijn-gitops-homelab/)
- [BeJUG](https://bejug.github.io/)
- [AI Unified Process door Simon Martinelli](https://unifiedprocess.ai/)
- [Hugo](https://gohugo.io/)
- [Quarkus](https://quarkus.io/)
- [Agentic development is fundamentally changing: de getuigenis van Viktor bij Sopra Steria](https://careers.soprasteria.be/testimonial/2026-6/agentic-development-is-fundamentally-changing)
- [Archon](https://archon.diy)
- [Model Context Protocol](https://modelcontextprotocol.io/)
