---
season: 2
episode: 5
title: "AWS is Lego, Azure is Playmobil"
date: 2026-09-07
description: "In deze aflevering schuiven we aan met Pieter Vincken, public cloud solution architect bij Cegeka, voor een eerlijk en onverbloemd gesprek over alles wat de cloud écht inhoudt. We hebben het over infrastructuur als code, stille kostenvallen zoals logs en datatransfer, de grote drie cloudproviders vergeleken, en de vraag of cloud nu eigenlijk veilig is. Een aflevering die zowel de beginnende developer als de doorgewinterde architect aan het denken zet."
thumbnail: "/images/thumbnails/s02e05-aws-is-lego-azure-is-playmobil.webp"
social_image: "social.png"
player: "https://share.transistor.fm/e/2a5d4bcf"
transistor_id: "3513922"
section: episodes
guests:
  - id: "pieter-vincken"
topics:
  - "Architectuur"
  - "Tooling"
  - "Software Engineering"
---

Wat is de cloud nu eigenlijk, wanneer is ze goedkoper dan je eigen serverruimte, en wanneer net niet? **Pieter Vincken**, public cloud solution architect bij Cegeka, haalt de magie eraf: van infrastructuur als code en verborgen kosten tot security, soevereiniteit en een nachtje Nexus-recovery.

## In deze aflevering

- **01:22** Hoe Pieter via een startup in Geel, en een server op zolder die Iejoor heette, in de cloud belandde
- **05:12** Wat is cloud eigenlijk? IJzer plus automatisatie, en waarom hardware vandaag mag falen
- **10:32** Infrastructuur als code met Terraform en OpenTofu, en de droom van cloud-agnostische code
- **15:24** Eén cloud of meerdere, back-ups buiten je cloudprovider en exitplannen
- **20:58** Belgische cloudproviders en datasoevereiniteit
- **25:10** Wanneer cloud geen goed idee is: lage latency en enorme datastromen
- **27:51** Kosten: stabiele workloads, 's nachts afzetten en datatransfer
- **31:21** Logs: zo goed als gratis op je eigen servers, duur in de cloud
- **35:05** Is de cloud veilig?
- **38:25** Baseline security: de best practices van je provider en CIS-benchmarks
- **39:33** Laat je AI je infrastructuurcode schrijven?
- **42:08** Quick fire
- **42:39** AWS is Lego, Azure is Playmobil, en Google Cloud dat snel deprecateert
- **48:37** Welke cloud voor welke use case, en waar je best begint
- **51:56** Het Nexus-oorlogsverhaal en een postmortem zonder schuldigen

*De tijden komen uit het automatische transcript en kunnen een paar seconden afwijken.*

## Het gesprek

In deze aflevering verwelkomen we **Pieter Vincken**, public cloud solution architect bij Cegeka. Pieter rolde de cloud in via een startup in Geel waar hij als enige technische medewerker al snel merkte dat een server op zolder bij de baas, liefkozend *Iejoor* gedoopt, nu eenmaal geen solide basis vormt voor klanten. Sindsdien heeft hij alle grote cloudproviders van binnenuit leren kennen en droomt hij nog van de dag dat iemand hem vraagt een Alibaba Cloud project te begeleiden.

Het gesprek begint bij de fundamenten: *wat is cloud eigenlijk?* Pieter omschrijft het als een combinatie van ijzer en automatisatie. De hardware ligt er altijd aan ten grondslag, maar wat cloud onderscheidt van een gewone server is de laag van diensten en automatisatie die ervoor zorgt dat jij als developer nooit hoeft na te denken over wat er gebeurt als een stuk hardware ermee stopt. **Google** was daar een van de eersten in: hun infrastructuur moest zo gebouwd zijn dat het uitvallen van een volledig rek geen impact had op Gmail of YouTube. Dat principe kleurt vandaag nog altijd de hele cloudindustrie.

Een groot deel van het gesprek gaat over **infrastructuur als code**. Vroeger volstond het om een handvol servers manueel te configureren via runbooks of PowerShell-scripts. Met de explosie aan managed services groeide de nood aan herhaalbare, betrouwbare automatisatie. **Terraform** en **OpenTofu** laten je infrastructuur beschrijven als code, zodat wat in je testomgeving werkt met dezelfde garanties in productie terechtkomt. De droom van volledig cloudprovider-agnostische code is mooi, maar in de praktijk bijna altijd een brug te ver: de abstracties worden zo generiek dat ze meer problemen creëren dan oplossen.

**Kosten** zijn een thema dat in elke cloudmigratie terugkomt. Pieter maakt duidelijk dat de veronderstelling dat cloud altijd goedkoper is, lang niet altijd klopt. Stabiele workloads die 24 op 7 draaien zijn vaak voordeliger on-premise. Maar workloads die je 's nachts en in het weekend kunt afzetten, kunnen tot *60 procent* goedkoper uitvallen in de public cloud. Wat veel developers onderschatten zijn de verborgen kosten van datatransfer en logging. Op een eigen datacenter is logging vrijwel gratis, in de public cloud betaal je per gigabyte. Pieter schat dat Azure Log Analytics rond de *twee en een halve euro per gigabyte* kost voor verwerking. Debug-logs in productie aanlaten is dus niet alleen een securityrisico, het is ook gewoon erg duur.

Over **security** bestaat er lang een hardnekkig misverstand: publieke cloud is ofwel totaal onveilig ofwel per definitie veiliger dan on-premise. Pieter nuanceert beide standpunten. De grote cloudproviders bieden krachtige beveiligingsfunctionaliteiten aan, van DDoS-bescherming tot web application firewalls, maar je moet ze wel bewust aanzetten en correct configureren. In een traditioneel datacenter zijn netwerk, firewall en VM-beheer drie aparte teams. In de cloud wordt van developers verwacht dat ze dat allemaal zelf doen. Dat is een cultuurverschil dat niet genoeg wordt erkend, en het is precies waar dingen misgaan.

In de **quick fire ronde** kiest Pieter voor OpenTofu boven Terraform, zegt hij ja op multicloud en kiest hij uiteindelijk voor AWS. Zijn vergelijking is meteen een klassieker: **AWS is Lego**, je kunt alles aan elkaar knutselen en zelf bouwstenen combineren die niet voor elkaar gemaakt zijn. **Azure is Playmobil**, je kunt er mooie dingen mee bouwen maar het dak van het ene huis past niet op een ander huis. Google Cloud heeft hij nog geen goede metafoor voor gevonden, al is het wel de provider die het snelst diensten lanceert én deprecateert, soms met een aankondigingstermijn van amper *zes maanden*.

Pieter sluit af met een eerlijk oorlogsverhaal over een script dat per ongeluk alle interne Nexus-repositories wegveegde, en hoe een goed team tot halftwee 's nachts aan de slag ging om alles te reconstrueren op basis van een backup die *drie maanden* oud bleek te zijn. De les? Een goede **postmortem zonder schuldigen**, actieve backups die ook getest worden, en altijd goed nadenken over wat er gebeurt als een centraal systeem uitvalt. Want als je Nexus wegvalt en Kubernetes een container opnieuw wil inladen, moet die container ergens vandaan komen. Luister naar deze aflevering voor een gesprek dat je kijk op de cloud gegarandeerd wat scherper maakt.


## Show notes

### Infrastructuur als code

- [Terraform](https://developer.hashicorp.com/terraform)
- [OpenTofu](https://opentofu.org/)
- [Ansible](https://www.ansible.com/)
- [Kubernetes](https://kubernetes.io/)

### Kosten en security

- [Azure Monitor: prijzen van Log Analytics](https://azure.microsoft.com/en-us/pricing/details/monitor/)
- [AWS Foundational Security Best Practices](https://docs.aws.amazon.com/securityhub/latest/userguide/fsbp-standard.html)
- [CIS Benchmarks](https://www.cisecurity.org/cis-benchmarks)

### Regelgeving en Belgische cloud

- [DORA (Verordening (EU) 2022/2554)](https://eur-lex.europa.eu/eli/reg/2022/2554/oj)
- [G-Cloud](https://www.gcloud.belgium.be/)
- [Cegeka](https://www.cegeka.com/)

### Zijsporen

- [Killed by Google](https://killedbygoogle.com/)
- [BigQuery](https://cloud.google.com/bigquery)
- [Sonatype Nexus Repository](https://www.sonatype.com/products/sonatype-nexus-repository)
- [S02E07: Benjamin Claes haalt deze aflevering aan](/episodes/s02e07-audit-trails-ai-en-avocados-een-babbel-over-gereguleerde-software/)

### Quick fire

| Vraag | Pieter |
|---|---|
| Terraform of OpenTofu? | OpenTofu |
| Multicloud, ja of nee? | Ja |
| AWS, Azure of Google Cloud? | AWS |
