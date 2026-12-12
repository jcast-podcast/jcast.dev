# Use Case: Listen To Episode

## Overview

**Use Case ID:** UC-002  
**Use Case Name:** Listen To Episode  
**Primary Actor:** Listener  
**Secondary Actors:** Podcast Host Platform, Comment Service  
**Goal:** Listen to one episode and learn who was in it and what it covered  
**Trigger:** Listener selects an episode  
**Status:** Tested  

## Preconditions

- The episode is published

## Main Success Scenario

1. Listener selects an episode.
2. System shows the episode label (UC-001 BR-003: "S02E05", or the special's own label), title, publication date in Dutch, up to three topics, and the episode thumbnail.
3. System shows each guest of the episode with portrait, name, description and social profiles.
4. System shows the episode text, with its show notes when they were written, and links to the listening platforms.
5. System shows an audio player for the episode provided by the Podcast Host Platform.
6. Listener plays the episode in the player.
7. System shows related episodes and related blog articles.
8. System shows the discussion of the episode from the Comment Service, where the Listener can react.

## Alternative Flows

### A1: Episode Without Guests

**Trigger:** The episode has no guest (step 3)  
**Flow:**

1. System shows no guest section.
2. Use case continues at step 4.

### A2: Guest Without Profile

**Trigger:** A guest of the episode has no person profile (step 3)  
**Flow:**

1. System leaves that guest out.
2. Use case continues at step 4.

### A3: Episode Without Show Notes

**Trigger:** No show notes were written for the episode (step 4); the publication refuses such an episode (UC-007
BR-014), so this only happens to a page built outside it  
**Flow:**

1. System shows only the episode text.
2. Use case continues at step 5.

### A4: Nothing Related

**Trigger:** No other content qualifies as related (step 7)  
**Flow:**

1. System shows no related section.
2. Use case continues at step 8.

### A5: Open Related Content

**Trigger:** Listener selects a related episode or article (step 7)  
**Flow:**

1. System opens the selected episode (this use case) or article (UC-003).
2. Use case ends.

## Postconditions

### Success Postconditions

- Listener has listened to the episode
- A reaction the Listener posted is stored by the Comment Service

### Failure Postconditions

_None — the use case changes no data on the site itself._

## Business Rules

### BR-001: Related Episodes By Guest

Episodes that share a guest with the current episode are related, and come first.

### BR-002: Related Content By Topic

Other content is related when it shares at least two of its first three topics with the current episode.

### BR-003: Related Limit

At most three related episodes and three related blog articles are shown, newest first, without duplicates.

### BR-004: Guest Portrait

A guest portrait is taken from the guest's image, or else from the guest's thumbnail; a guest without either is shown without portrait. Thumbnails and portraits follow UC-001 BR-007.

### BR-005: Discussion Per Episode

Each episode has its own discussion, matched on the episode title, and shown in Dutch like the rest of the site.

### BR-006: Dutch Dates

Dates are written in Dutch, as day, full month name and year ("2 november 2026").

### BR-007: Episode Text And Description

The episode text is the body of the episode: a short introduction, then a `## Show notes` section that holds, as `###`
headings in this order:

1. `Wat komt aan bod?`: at least three topics as a list, without timestamps;
2. `Het gesprek`: the story of the episode;
3. `Tools en bronnen`: the links that came up, each `[name](address): why it came up`;
4. `Quick fire`: only when the episode has a quick fire round; first `Vanaf mm:ss in de aflevering.` (from one
   hour `Vanaf h:mm:ss in de aflevering.`), then one list item per question, `question? **Name:** answer`.

The text has no other headings and no tables: a table does not fit on a phone. The short description
in the episode's front matter is not shown on the page; it is the description shown to search engines and social media.
