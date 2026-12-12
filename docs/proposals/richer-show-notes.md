# Richer Show Notes: how the episode layout was chosen

**Status:** Decided on 2026-12-11. The crew chose the layout described under "Team choice"; it is on every episode and
is a rule: UC-002 BR-007 describes it, and the front matter check enforces it (UC-007 BR-014). The rest of this document
records the experiment that led there (the variants tried on S02E07, S02E05, S02E06, S02E03 and S02E04), the links
checked and what was left out, and the questions still open.

**Scope:** the episode page on this site only. What Transistor and JCast Studio would need is collected at the end of
this document; Studio writing the layout is a separate change in jcast-studio.

## Team choice (2026-12-11)

The crew picked the S02E03 variant, in a slightly different order, and it now applies to all five episodes:

1. a short introduction paragraph;
2. `## Show notes`;
3. `### Wat komt aan bod?`: topics as bullets, without timestamps;
4. `### Het gesprek`: the recap, unchanged;
5. `### Tools en bronnen`: one flat list, each link with a one-line note on why it came up;
6. `### Quick fire`: the start time, then one bullet per question (`question **Name:** answer`).

What changed on the earlier variants to get there:

- **Quick fire is a list, not a table.** On a phone the three-column table squeezed each cell into a narrow,
  tall column. A list wraps like normal text at any width.
- **S02E05 and S02E07 lose their timestamps** (the timestamped topic list and the 23-row table). Only the
  Quick fire start time stays, as on S02E03.
- **Themed link groups are merged** into one "Tools en bronnen" list with notes (S02E05, S02E06, S02E07).
- **Episode links leave the show notes** (S02E05 → S02E07 and back), as on S02E03 and S02E04: "Verder lezen of
  luisteren" already covers them. The recap of S02E07 still links to S02E05 in its text.
- **Ansible stays on S02E05.** It was first dropped because a search of the transcript did not find it, but
  Deepgram writes it as "ansable" (11:06), next to PowerShell scripts for automating recurring tasks.

Since then the layout is on all 22 episodes and is a rule: UC-002 BR-007 names the parts, and the front matter check
refuses an episode that breaks it (UC-007 BR-014). The other 17 episodes were written from their Studio transcripts;
S01E01, S01E02 and S01E12 have no quick fire round, so they have no Quick fire section.

### Crew review of what was left out (2026-12-11)

The crew went through everything the conversions left out or guessed, and decided:

- **A guest's account stays as the guest told it.** S02E05 now names Pieter's two stories (the PBS broadcaster
  and the Australian pension fund at Google Cloud) and the distances between data centres as he gave them ("in
  the order of"). The page does not correct the guest. The one exception is DORA: its note says it is a European
  regulation, which Pieter tied to the ECB.
- **S02E07:** an article on an avocado laboratory in Israel stands in for the study Benjamin mentions. The imec
  material, the year of the Microsoft audit and Databricks stay off the page.
- **Quick fire:** the crew confirmed or corrected every answer that was guessed (the last three of S01E11 are
  Maarten's), and gave the answers that were missing (S01E04 over-design, S01E09 sprint goal). The S01E08 pizza
  question stays off: nobody finds it in the recording.
- **BeJUG is back on S02E08:** Deepgram writes it as "Beejak" (9:00), where Maarten tells he gave his talk there.
- **Recaps:** the S01E03 and S02E02 recaps now place the quick fire round where it is in the episode.
- **Still to do:** the recaps ("Het gesprek") need a better structure; they differ a lot between episodes. That is
  a separate change.

**Consequence for Studio:** the show notes Studio generates today do not have this layout, so a synced episode now
stops the publication until its text is reworked. Teaching Studio the layout is the next step, outside this PR.

The sections below describe the variants as they were tried, before this choice.

## Why this episode

S02E07 "Audit trails, AI en avocado's" (Benjamin Claes) has:

- a transcript with word and paragraph timestamps (`~/JCast/studio/episodes/s02e07-…/transcript.json`, Deepgram);
- a source recording whose length (3337.3 s) matches the published audio in the public feed (`<itunes:duration>`
  3338), so transcript times hold for listeners within about a second;
- a Quick Fire round that is clearly audible in the transcript;
- many named standards, bodies and tools that can be linked to their official sources;
- a hand-written narrative recap on the site, which the experiment keeps word for word.

No Transistor account was used: only the public feed and the local studio workspace.

## What the experiment adds

All in the Markdown body of the episode. No new front matter key, no change to a layout, a partial or the CSS.

| Part | Where | Source of evidence |
|---|---|---|
| Short introduction (2 sentences) | top of the body | transcript intro (0:16–0:54) and recap |
| `## In deze aflevering`: 8 topics | after the introduction | transcript; each topic has a timestamp below |
| `## Het gesprek` | heading above the existing recap | recap unchanged |
| `## Show notes` → `### …` link groups | end of the body (UC-002 BR-007) | each link names something said in the episode |
| `### Quick fire` | inside the show notes | transcript 47:14–47:44 |
| `### Tijdstempels`: 23 moments | inside the show notes | start of a transcript paragraph |

### Resources and how they were checked

Every link returned HTTP 200 on 2026-12-09, and its content was checked against what was said.

| Link | Said in the episode | Note |
|---|---|---|
| FDA, EMA | 8:37, 9:06 | home pages |
| 21 CFR Part 11 (eCFR) | 13:23 | eCFR blocks scripted requests; the path is confirmed by the eCFR API |
| FDA guidance "Data Integrity and Compliance With Drug CGMP" | ALCOA named at 31:09–31:43 | **editorial choice**: the guidance defines ALCOA but is not named in the episode |
| ETSI EN 319 142-1 (PAdES), EN 319 132-1 (XAdES) | 15:00 (Maarten) | the latest version, V1.3.1 |
| Microsoft Learn: GxP offering | 28:36 "publiceren heel veel … over hun systeem documentatie" | **editorial choice**: Benjamin does not name a specific page |
| S02E05 (internal) | 28:53 | also appears under related content |
| Softenon (nl.wikipedia, Thalidomide) | 10:43–11:57 | |
| imec, TensorFlow | 35:49, 40:57 | |
| Killed by Google | 45:49 "Google graveyard" (Maarten) | |

### Left out on purpose (uncertain or unsupported)

- The Israeli study on avocado ripeness (37:40): no author or title, so it cannot be found reliably.
- The imec research on GST phase-change material and moving holograms (44:13–45:35): the transcript garbles the
  material's name; no source was verified.
- The year Microsoft was audited ("in 2015 denk ik", 28:22): Benjamin is unsure himself.
- Databricks (27:39): a sharp opinion on a vendor, not a resource.
- Speaker attribution: the transcript's diarization is unreliable (S1 is sometimes Maarten, sometimes Benjamin).
  The Quick Fire answers are unambiguous, but no other quote is attributed on the page beyond what the recap already did.
- "4021" (40:44) is read as 2021, as the recap already does.

### Timestamps

The times are the start of a transcript paragraph, written mm:ss. They can be a few seconds early or late, and the page
says so. They are plain text: the Transistor embed is a cross-origin iframe, so a time cannot be made to seek the
player without a change to the layout (see departures below).

## Second episode: S02E05 (Pieter Vincken)

Same approach. Transcript `~/JCast/studio/episodes/s02e05-…/transcript.json`, 3362.6 s against 3363 s in the public
feed, so the times hold here too. The recap stays word for word.

**Timestamp variant.** S02E07 lists its moments in a separate table. S02E05 puts the time in front of each item of
"In deze aflevering" (15 items), so the topic list doubles as chapters. S02E06 has no timestamps at all. The three
pages show the three options side by side; the crew picks one. Timestamps stay optional in the data contract below.

Resources are grouped the same way: infrastructure as code (Terraform, OpenTofu, Ansible, Kubernetes), costs and
security (Azure Monitor pricing, AWS Foundational Security Best Practices, CIS Benchmarks), regulation and Belgian cloud
(DORA, G-Cloud, Cegeka), side topics (Killed by Google, BigQuery, Nexus Repository, and S02E07, which quotes this
episode). EUR-Lex shows bots a challenge page; the DORA link is its official ELI address (Regulation (EU) 2022/2554).

Quick Fire: OpenTofu, multicloud yes, AWS (42:08–42:34). The transcript puts the answers in the host's paragraph, but
the recap gives the same answers.

### Claims in the episode that differ from the public record (left off the page)

- **UniSuper / Google Cloud** (18:30). Pieter says the Australian pension fund lost its data because there was no
  backup outside Google. In May 2024 UniSuper restored its services from a backup it held with another provider.
- **Nine PBS** (16:16). Pieter says the provider went bankrupt, its hardware was sold and the data is gone for good.
  Reporting (2026) says the St. Louis station lost access to about 50 TB when its storage vendor stopped, and went to
  court to get it back; nothing says the hardware was sold.
- **ECB and DORA** (17:40). DORA is an EU regulation, not an ECB rule. The page links DORA without restating the claim.
- **200 km (ECB) and 16 km (NBB)** between data centres (24:13–24:37): Pieter is unsure himself; not on the page.

The page links none of these incidents, because a link would either back a wrong statement or correct the guest. Whether
show notes may carry a correction is an editorial decision for the crew.

## Third episode: S02E06 (crew only)

Same approach, no timestamps. Transcript 3223.1 s against 3224 s in the public feed. The recap stays word for word.
Speakers follow from the transcript: the host who opens is Oumaima, the Quick Fire starts with "bij jou beginnen,
Victor", and the other host is Maarten.

**Resources.** Viktor promises the Eurostat article for the show notes (4:19). The Eurostat news item of 27 May 2026
matches what is said: an actual working week of 35.9 hours for ages 20–64, and 42.0 hours for skilled agricultural,
forestry and fishery workers. Belgium's 34.3 hours is in its dataset (`lfsa_ewhan2`), not in the text. The 45 hours of
the self-employed (8:46) is not in that article; it is said, not linked. Bart Peeters (31:58) is the only side topic
with a clear name.

**Quick Fire.** Two people answer: Viktor (three questions) and Maarten (two). The table gets a "Wie" column.
Left out or flagged:

- Maarten's first question (49:02): the transcript reads "Kan je dat aan of kan je uit? Aan.", most likely "camera aan
  of uit?". The question is not certain, so the row is left out; the recap covers the camera discussion.
- Viktor answers "beide" before choosing 8 hours available (48:56); the page says so.

**Left out:** the podcast where someone predicts that everything is automated within 50 years (11:47) and the podcast
of a doctor about ADD (26:30): neither is named.

## Fourth variant: S02E03 (with a guest) and S02E04 (crew only)

These two pages follow the page order that came out of two outside reviews of the experiment (a ChatGPT conversation
about what show notes are, and a Codex plan): show notes first, the recap after them as the long version. S02E03 has a
guest (Jeroen Bastijns), S02E04 is the crew only. Both recaps stay word for word.

| Part | S02E07, S02E05, S02E06 | S02E03, S02E04 |
|---|---|---|
| Introduction | 2 sentences, no heading | the same |
| Topics | `## In deze aflevering`, before the recap | `### Wat komt aan bod?` inside the show notes |
| Show notes | `## Show notes` after the recap | `## Show notes` **before** the recap |
| Resources | links in groups by theme, name only | one flat list, `### Tools en bronnen`, each link with one line on why it is there |
| Related episodes | mixed in with the resources | none: the automatic "Verder lezen of luisteren" covers them |
| Quick Fire | a table | a table with a "Wie" column, and one timestamp: where the round starts |
| Timestamps | a separate table (S02E07), in the topic list (S02E05), none (S02E06) | only the start of the Quick Fire |
| Recap heading | `## Het gesprek` | `## Het gesprek in detail` |

**Timing.** The transcripts match the public feed: S02E03 3582.6 s against 3583 s, S02E04 3434.2 s against 3435 s.

**Resources.** Every link returned HTTP 200 on 2026-12-10, and its content was checked against what was said.

| Link | Said in the episode | Note |
|---|---|---|
| Harness engineering for coding agent users (Birgitta Böckeler, martinfowler.com) | S02E03 14:26–18:09 | the article names guides and sensors, computational and inferential, as Jeroen explains |
| martinfowler.com, Thoughtworks Technology Podcast | S02E03 14:04–14:11 | |
| ArchUnit, SonarQube | S02E03 18:48, 16:07 | examples of sensors in the episode |
| Model Context Protocol | S02E03 35:34 | |
| Qwen Code | S02E03 11:51 | the transcript reads "QQN code … Quen"; read as Qwen Code |
| Gas Town | S02E03 31:56 | the repository moved to `gastownhall/gastown`; the quote about reading is not attributed on the page |
| Zen Browser | S02E03 42:20 | |
| JEP 431 (`getFirst()`) | S02E04 12:30 | the transcript garbles the context; `get(0)` against `getFirst` is clear |
| JEP 512 (instance main methods) | S02E04 12:39 | **reading**: Oumaima says "public static … niet meer nodig" without naming a Java version |
| JUnit: test classes and methods | S02E04 12:51 | the page says they need not be `public` |
| Trunk-based development | S02E04 20:17 | |
| Broken windows theory (nl.wikipedia) | S02E04 24:33 | |
| On Pair Programming (martinfowler.com) | S02E04 27:05–29:17 | **editorial choice**: pair programming is discussed, this article is not named |

**Related episodes.** A first version had a hand-picked `### Luister ook` list (S02E03 and S02E04 pointing to each
other). It was dropped: the page already has "Verder lezen of luisteren", and a second related list on the same page
reads as a duplicate.

**Layout fix.** The site CSS laid out every list after an `h3` as a two-column grid whose items were flex rows, made for
bare links. A link followed by a note, or inline code, fell apart into narrow columns. `web/app/styles.css` now lets
those items flow as text; lists of bare links (S02E05, S02E07 and older episodes) look the same as before.

**Quick Fire.** S02E03 from 43:58: Jeroen one question, Viktor three. S02E04 from 45:41: Viktor two, Maarten three.

**Left out:**

- S02E03, Jeroen's first Quick Fire question (44:06–44:33): the answer is garbled ("misschien eerst eens met de AI" …
  "maar liever het 2e") and the transcript seems to miss a question in between.
- S02E03, the Martin Fowler article on over-engineering skills (29:38) and the token analyzer article (37:21): not
  named, no source found reliably. The links Jeroen promised to send are not known yet.
- S02E03, the Azure service for local models (12:25) and the "OAS plug-in" (17:20, probably OWASP): too vague.
- S02E04, "Refactoren of herschrijven?" (46:01): the answer drifts into naming. "Clean code of werkende code op vrijdag
  om 5 uur?" (47:06): Oumaima does not answer it clearly.
- S02E04, "postkamer gevoel" (17:42, probably the boy scout rule) and "editors config" and "printer conflict file"
  (18:19–18:49, probably EditorConfig and Prettier): the transcript is too garbled to link.

## Departures from the current use cases, to discuss

1. **UC-002 step 4 / BR-007.** The use case knows the episode text and a `## Show notes` section at its end. The
   experiment adds structure inside the text (an introduction, a topic list, a `## Het gesprek` heading) and inside the
   show notes (Quick Fire, timestamps). This fits BR-007 as written, but the use case does not describe it, so a test
   cannot hold it. If the team keeps it, BR-007 (or a new rule) should name the parts and their order.
2. **The player comes after the body** (`templates/layouts/episode.html`). With timestamps the listener scrolls past
   23 moments before finding the player. Options: move the player above the body, or repeat it near the timestamps.
   This is a shared-template change, not part of the experiment.
3. **The introduction overlaps the front matter `description`.** BR-007 hides the description on the page. The
   description is already a good introduction (written for search engines). Either show it as the introduction
   (changes BR-007) or keep writing a separate, shorter introduction.
4. **The introduction overlaps the recap's first paragraph.** Both introduce Benjamin. If the team keeps the
   introduction, the recap could start at its second paragraph in future episodes.
5. **Chapters in the feed.** The public feed has no `<podcast:chapters>` and no `<podcast:transcript>`. That concerns
   Transistor, outside the scope of this experiment.
6. **Show notes before the recap.** BR-007 puts the `## Show notes` section at the end of the episode text. In the
   order the team chose, `## Show notes` follows the introduction and holds the recap, so BR-007 changes: it should
   name the six parts and their order (see "Team choice").
7. **No hand-picked related episodes.** The page already shows "Verder lezen of luisteren". Related episodes stay
   out of the show notes; if one is worth a reason, the recap can name it.

## Later, not now: JCast Studio and Transistor (proposed data contract)

Out of scope for this round: the crew judges the episode page first. This is a proposal only. The experiment was
assembled by hand to judge whether it is worth automating.

The validator keeps front matter keys closed (UC-007 BR-006), so structured data would need new keys and a layout that
reads them. Two options:

**Option A, Markdown only (no contract change).** Studio writes the extra sections into `index.md` the way this
experiment does. Cheap and allowed today, but the site cannot render timestamps as player links and tests can only look
for headings.

**Option B, structured front matter (contract change).** For example:

```yaml
intro: "Wat als 'het werkt' niet genoeg is…"      # or: reuse description
highlights:                                         # "In deze aflevering"
  - "Wat GxP is, en hoe …"
quickfire:
  - { question: "Python of Excel?", answer: "Python", at: "47:35" }
chapters:                                           # timestamps, mm:ss or h:mm:ss
  - { at: "02:30", title: "Benjamin stelt zich voor" }
resources:
  - { group: "Regelgeving en toezicht", title: "21 CFR Part 11", url: "https://…", at: "13:23", verified: 2026-12-09 }
```

The Codex plan proposes the same data under one optional, versioned block (`listener_notes:` with `discussed_topics`,
`resources` with a relevance note, `related_episodes` with a reason, `quick_fire`, `moments`, `transcript`), which
keeps the new keys apart from `topics` and from Studio's `showNotes` and needs one validator change.

Production steps Studio would need:

1. **Timestamped segments.** Keep the Deepgram paragraphs (start time, text) next to `transcript.txt`; they already exist
   in `transcript.json`.
2. **Offset check.** Compare the source length with the published length (public feed `<itunes:duration>`, or the
   Auphonic output) and fail or shift when they differ by more than a few seconds, for example after an added intro
   jingle.
3. **Draft extraction (LLM).** From the timestamped transcript: highlights, chapter candidates, Quick Fire Q&A and named
   entities (standards, tools, bodies, people, earlier episodes). Every item carries the timestamp it is based on.
4. **Link resolution with verification.** For each named entity, propose an official URL, fetch it, and keep it only
   when it answers 200 and its title matches. Mark an item as `editorial` when the episode names the topic but not that
   page. Never invent a link for an item without a clear name (like the avocado study).
5. **Human review step.** A Crew Member accepts, edits or drops each item before sync. Diarization is too unreliable
   to attribute quotes automatically.
6. **Sync.** `sync-to-website.sh` writes the accepted items (option A: Markdown sections; option B: front matter keys).
7. **Optional:** export the same chapters to Transistor so podcast apps show them too. Unverified: the Transistor API
   documents `summary`, `description` and `transcript_text`, but no field to write chapters.

## How to judge the experiment

- Does a listener find the Quick Fire and the resources faster than in the recap alone?
- Are the timestamps useful without a clickable player, or only after departure 2?
- Is the review effort per episode (step 5) acceptable for the crew?
- Show notes before the recap (S02E03, S02E04) or after it (S02E05, S02E06, S02E07)?
- Do the one-line notes on each link help, or are bare names enough?
