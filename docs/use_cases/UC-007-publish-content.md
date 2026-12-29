# Use Case: Publish Content

## Overview

**Use Case ID:** UC-007  
**Use Case Name:** Publish Content  
**Primary Actor:** Crew Member  
**Secondary Actors:** Search Engine  
**Goal:** Put a new or changed episode, article or person profile live on the site  
**Trigger:** Crew Member delivers a change to the main line of the site  
**Status:** Tested  

## Preconditions

- Crew Member may change the site's sources

## Main Success Scenario

1. Crew Member writes an episode or article, with its images, topics and the people involved.
2. Crew Member adds or updates the person profile of each new guest or author.
3. Crew Member delivers the change.
4. System checks the front matter of every episode and article, the topics and person profiles it refers to, and the
   show notes of every episode (BR-014).
5. System builds the whole site and checks that every page renders and keeps its address; a page that moved keeps
   its earlier addresses as redirects to the new one (BR-012).
6. System checks that every expected image was produced, in every width, at its legacy address too (BR-002), and that
   sample pages point at the right social media image.
7. System checks that every link, image, script and player on the built pages, and every address in the sitemap and
   the feeds, points at a file of the build, and that every address of the live sitemap is still in the build
   (BR-012).
8. System replaces the live site with the new build, and waits until the live site serves the new build to readers:
   every page of its sitemap, the sitemap, the feed and the files at the root.
9. System tells the Search Engine which pages changed, which pages are new since the live sitemap, and which
   addresses left it because their page moved; a page changed when its date in the sitemap moved (BR-009). Without
   the live sitemap, the pages of the content files changed since the live build are told instead. System reports
   every address it told, with the reason, and every address it left out, on the summary of the publication.
   Every change delivered for review shows the same report beforehand, without telling the Search Engine.

## Alternative Flows

### A1: Draft Content

**Trigger:** The content is marked as draft or dated in the future (step 5)  
**Flow:**

1. System leaves the content out of the build; a page that was live and is marked as draft again is taken offline
   (BR-015).
2. Use case continues at step 6; content dated in the future goes live on its date (UC-009).

### A2: Images Missing

**Trigger:** An expected image is missing from the build (step 6)  
**Flow:**

1. System stops the publication and reports the missing image.
2. Use case ends.

### A3: Only Layout Changed

**Trigger:** No episode, article or page text changed (step 9)  
**Flow:**

1. System notifies no page.
2. Use case ends.

### A4: Page Recently Notified

**Trigger:** A changed page was notified less than five minutes ago (step 9)  
**Flow:**

1. System skips that page.
2. Use case continues at step 9 for the remaining pages.

### A5: Front Matter Invalid

**Trigger:** The front matter or a person profile breaks a rule of BR-006, BR-011, BR-013 or BR-014 (step 4)  
**Flow:**

1. System stops the publication and reports each error with the file it is in.
2. Use case ends.

### A6: Broken Link

**Trigger:** A link, image, script or player made by the site's templates points at a file that is not in the build (step 7)  
**Flow:**

1. System stops the publication and reports each broken link with the page it is on.
2. Use case ends.

### A7: Publication Already Running

**Trigger:** Another publication is still running (step 3)  
**Flow:**

1. System waits until the running publication has finished.
2. When an even newer publication arrives while this one waits, System drops this one; the newer one builds the
   newest main line, which holds this change too.
3. Use case continues at step 4 for the publication that waited last.

### A8: Notify Every Page

**Trigger:** A Crew Member asks to notify every page, for example after moving the site (step 9)  
**Flow:**

1. System tells the Search Engine every address of the live sitemap, without looking at changes or at BR-003.
2. Use case ends.

### A9: Live Address Lost

**Trigger:** An address of the live sitemap is not in the build, as a page or as a redirect, and is not the address
of a draft (step 7, BR-015)  
**Flow:**

1. System stops the publication and names each lost address, to be added to the aliases of the page that replaces
   it.
2. Use case ends.

### A10: Live Sitemap Not Read

**Trigger:** The live sitemap cannot be fetched (step 7)  
**Flow:**

1. System reports that the addresses of the live site were not checked.
2. Use case continues at step 7 with the other checks.

### A11: Live Site Not Updated

**Trigger:** The live site still serves another version of a page of the new build after five minutes (step 8)  
**Flow:**

1. System names each address that differs and tells the Search Engine nothing.
2. Use case ends.

## Postconditions

### Success Postconditions

- The live site shows the new content
- The Search Engine knows which pages changed

### Failure Postconditions

- The live site keeps the previous build when the front matter check, the build, the image check or the link check
  fails, or when the build would lose an address of the live site
- The Search Engine is told nothing when the live site does not serve the new build (A11)
- A failed check leaves its test reports, and a screenshot and a trace of each failing browser test, for a few days

## Business Rules

### BR-001: Source Files Stay Private

Recordings, transcripts, high-resolution artwork and social media source files kept with an episode are never published.

### BR-002: Legacy Image Addresses

Episode thumbnails and blog images remain reachable at their earlier image addresses.

### BR-003: Notification Debounce

A page is notified to the Search Engine at most once every five minutes.

### BR-004: Special Episodes

A special has no episode number; it is never given episode number zero.

### BR-005: Person Reference

Guests, authors and hosts refer to a person profile by its identifier; a reference without profile stops the publication.

### BR-006: Front Matter Rules

An episode or article carries only known keys and the required ones, and lists one to three topics of the topic list.
Every episode, a special too, has a season: a whole number above zero, never guessed when it is missing. An episode's folder starts with its season and episode code, and no two episodes share a number. An article's folder
starts with its date and equals its slug. Legacy differences are reported as warnings and never stop the publication.

### BR-007: Image Widths

Episode thumbnails and article images are published in 320, 640 and 1024 pixels wide, portraits in 96, 192 and 320,
each as WebP and as JPEG; the browser chooses the width it needs. An image that cannot be resized, such as an SVG, is
published as it is.

### BR-008: Links In Article Text

A link that a Crew Member typed in the text of an article and that points nowhere is reported as a warning; it does not
stop the publication.

### BR-009: Last Change Date

The sitemap dates every episode and article at the last committed change a reader can see: its text (show notes
included), the front matter it shows (such as its title, date, summary, topics and people) or an image it shows. A
change only the build reads (such as its slug or aliases), white space, an image written another way, a moved or
renamed file, or a source file the page does not show leaves the date as it is. A page is never dated before its own
date; an overview or topic page is dated at the newest item it shows. Of an overview that spans several pages, the
sitemap lists the first page only: the next pages shift at every release and hold nothing it does not name already.

### BR-010: One Publication At A Time

Publications run one after the other, never at the same time. A running publication is never cancelled; of the
publications waiting, only the newest is kept, as it builds the newest main line.

### BR-011: Further Front Matter Rules

Besides BR-004 to BR-006: a special carries a special number, unique among the specials, and only a special does; an
episode bundle holds its `thumbnail.webp`; the player is an `https` address, and an episode broadcast without a player
is a warning. The topic list gives every topic an id that is its address (UC-004 BR-001), a name and a description,
each id once; a topic no page uses is a warning. A person profile has a name and an image that exists (BR-013); a
social profile that is not an `https` address is a warning. Values have their form:
`special` and `draft` are true or false, a date is `yyyy-mm-dd`, and an episode's `section` is `episodes`. An episode's
`audio` is an `https` address, its `duration` a whole number of seconds and its `language` a code such as `en`.

### BR-012: Moved Page Keeps Its Address

An episode or article that moves, for example when the site is restructured, lists its earlier addresses under `aliases` in its front
matter; each one then redirects to the new address, and is left out of the sitemap, the feeds and the listings. An
alias is a path of this site without a file extension, is not the address of a page, and belongs to one page only;
another key for it (such as `redirect_from`) is not used. The alias of a draft or of content dated in the future
redirects only once the page is published. A link on the site to an earlier address works, and is reported as a warning
that names the new address.

### BR-013: Person Profile

A person profile, of a host, guest or author, is the file `data/people/<slug>.yml`, where the slug is the slug of the
person's name: lower case, accents dropped, words joined by hyphens (`bjorn-de-craemer` for Björn De Craemer). The
slug is the identifier episodes, articles and seasons refer to the person by, and the same guest slug the production
studio gives the guest, so a profile the studio delivers replaces the one on the site instead of adding a second one.
The portrait is `/images/avatars/<slug>-avatar` with its image extension. A profile carries only the known keys:
`name`, `id`, `url`, `image`, `thumbnail` (UC-002 BR-004), `bio`, `about_blurb`, `description`, `socials` and
`sameAs`. The `socials` are the links the site shows, of any kind; `sameAs` is the canonical list of the person's
identities for search engines (JSON-LD), kept apart from them. A person's identifier for structured data is the
identifier their own website gives them, if it has one; otherwise it is `https://jcast.dev/#person-<slug>`.

### BR-014: Show Notes Of An Episode

Every episode text follows UC-002 BR-007: an introduction, then `## Show notes` with `Wat komt aan bod?`,
`Het gesprek`, `Tools en bronnen` and, when the episode has a quick fire round, `Quick fire`, each in its own form. A
text that breaks it stops the publication, with every difference reported.

### BR-015: Withdrawn Page

An episode or article that is live and is marked as draft again is withdrawn on purpose: it leaves the live site and
returns at the same address once it is no longer a draft. Its address leaving the live site does not stop the
publication (A9); the link check reports it as a warning that names the draft.
