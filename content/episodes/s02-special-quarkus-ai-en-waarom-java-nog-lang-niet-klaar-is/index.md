---
season: 2
date: 2026-09-21
title: "Quarkus, AI en waarom Java nog lang niet klaar is"
description: "In deze aflevering schuift Kevin Dubois aan tafel, principal software engineer bij Red Hat en één van de drijvende krachten achter Quarkus en LangChain4j. We babbelen over zijn parcours van Cold Fusion en PHP tot cloud native Java, en over hoe AI zijn weg vindt naar de echte enterprise wereld. Een eerlijk en levendig gesprek over frameworkkeuzes, community bouwen en wat er écht blijft hangen als de hype voorbij is."
thumbnail: "/images/thumbnails/s02e22-van-cold-fusion-tot-ai-agents-java-lange-weg-naar-de-cloud.webp"
social_image: "social.png"
player: "https://share.transistor.fm/e/54974a3e"
audio: "https://media.transistor.fm/54974a3e/922467cf.mp3"
duration: 3419
transistor_id: "3243966"
section: episodes
special: true
special_number: 1
aliases:
  - "/episodes/s02e20-quarkus-ai-en-waarom-java-nog-lang-niet-klaar-is/"
guests:
  - id: "kevin-dubois"
topics:
  - "AI"
  - "Java"
  - "Community"
---

Quarkus of Spring, en waarom Java in de AI-boom net zijn kans krijgt: **Kevin Dubois**, principal software engineer bij Red Hat, vertelt over zijn omweg via ColdFusion en PHP, cloud native Java en agents die in productie zelf een rollback doen.

## Show notes

### Wat komt aan bod?

- Van Rome via ColdFusion en PHP terug naar Java
- Docker als antwoord op omgevingen die niemand lokaal kon opzetten
- Van interne advocacy naar conferentietalks en Red Hat
- Microservices die niet per se superklein hoeven te zijn
- Quarkus of Spring: bewust kiezen
- Snelle opstarttijd, weinig geheugen en de dev mode van Quarkus
- Java in de AI-boom: LangChain4j en Spring AI
- Een demo voor autoverhuur die foto's analyseert
- Een AIOps-plug-in op Argo Rollouts die zelf terugrolt
- Eigen en lokale modellen, en waar je data terechtkomt
- Conferenties bezoeken of achteraf de video kijken

### Het gesprek

Kevin Dubois is geen onbekende in de Java-wereld. Als principal software engineer bij Red Hat is hij nauw betrokken bij Quarkus en LangChain4j, en je vindt hem regelmatig op het podium van grote conferenties. Maar het begint zoals zo vaak met een lange omweg: studies in Rome, een eerste job in de States met het weinig gemiste Cold Fusion, een tussenstop bij PHP, en uiteindelijk de terugkeer naar Java. Die pijn van die andere talen heeft hem nooit meer verlaten, en het maakt zijn keuzes des te bewuster.

Toen Kevin later bij een bedrijf werkte met meerdere teams en microservices, was er nog geen sprake van containers. Elke omgeving draaide op dure, dedicated AWS-servers, en niemand kon de volledige stack lokaal opzetten. Het was die frustratie die hem naar Docker dreef, en van daaruit groeide zijn passie voor cloud native development. Wat begon als interne advocacy binnen zijn bedrijf, mondde uiteindelijk uit in conferentietalks en een carrière bij Red Hat. Niet gepland, maar wel heel logisch achteraf.

Een groot deel van het gesprek gaat over de eeuwige vraag: Quarkus of Spring? Kevin bekent lichtjes bevooroordeeld te zijn, maar schetst een genuanceerd beeld. Spring heeft een groter ecosysteem en een vertrouwd pad, en daar is niks mis mee. Quarkus heeft dan weer het voordeel van een frisse start, met focus op snelle opstarttijden, laag geheugengebruik en een geweldige developer experience dankzij de ingebouwde dev mode. Maarten houdt het bij Spring omdat hij het gewoon kent en zijn job daarmee gedaan krijgt, en ook dat is een volkomen valide reden. Het gaat er niet om welk framework wint, maar om bewust kunnen kiezen.

AI is het andere grote thema in deze aflevering. Kevin ziet een enorme kans voor Java in de AI-boom, precies omdat enterprise software stabiliteit, veiligheid en onderhoudbaarheid nodig heeft. Python heeft zijn verdiensten, maar voor wie weet wat de ellende van afhankelijkheidsversies in productie, klinkt Java als een verademing. Via LangChain4j en het agentic verhaal binnen Quarkus bespreekt Kevin concrete demo's: een autoverhuurapplicatie die via AI foto's analyseert en beslissingen neemt over onderhoud of afschrijving, en een AIOps-systeem dat als plug-in op Argo Rollouts werkt en automatisch rollbacks doet op basis van log- en metriekanalyse door een LLM. Niet meer alleen chatbots dus, maar echte, gedistribueerde agentensystemen in productiewaardige Java-omgevingen.

Tussenin is er ook ruimte voor de quick fire round, voor een zijsprongetje over Frans programmeren bij de overheid, en voor de nuance dat conferenties bezoeken iets fundamenteel anders is dan YouTube-video's kijken achteraf. Je weet niet wat je mist als je niet weet dat het bestaat. Kevin, Oumaima, Viktor en Maarten zijn het daar roerend over eens. Beluister deze aflevering als je wil weten waar cloud native Java naartoe gaat en waarom AI in Java veel meer is dan een hype.

### Tools en bronnen

- [Quarkus](https://quarkus.io/): het Java-framework van Red Hat waar Kevin aan meewerkt
- [Spring Boot](https://spring.io/projects/spring-boot): waar Kevin begon, en waar Maarten bij blijft
- [LangChain4j](https://docs.langchain4j.dev/): de Java-bibliotheek waar volgens Kevin bijna alles rond Java en AI begint
- [Quarkus LangChain4j](https://docs.quarkiverse.io/quarkus-langchain4j/dev/index.html): LangChain4j in Quarkus, waarmee Kevin zijn agents bouwt
- [Spring AI](https://spring.io/projects/spring-ai): het AI-verhaal binnen Spring, dat Kevin liever met LangChain4j zag samenwerken
- [Argo Rollouts](https://argoproj.github.io/rollouts/): de basis van de plug-in die logs en metrieken met een LLM analyseert en zelf terugrolt
- [Docker](https://www.docker.com/): waar Kevins passie voor cloud native begon
- [Local Development in the AI Era](https://www.youtube.com/watch?v=HeQErLzvnhc): Kevins Devoxx-talk met Roberto Carratalá over lokaal ontwikkelen met AI

### Quick fire

Vanaf 35:11 in de aflevering.

- Quarkus of Spring Boot? **Kevin:** Moet hij daar nog op antwoorden?
- Wat komt eerst: koffie of Kubernetes? **Kevin:** Kubernetes, want hij drinkt meer thee
- Kubernetes of serverless? **Kevin:** Serverless op Kubernetes
- Een bergwandeling of een conferentiepodium? **Kevin:** Een bergwandeling
- Een AI coding assistant: copilot of chaos? **Viktor:** Eerder chaos
- Kubernetes of serverless? **Viktor:** Kubernetes
- Eén Java-feature waar je nog altijd blij van wordt? **Maarten:** Switch expressions
