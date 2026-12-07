# Use Case: Browse Episodes

## Overview

**Use Case ID:** UC-001  
**Use Case Name:** Browse Episodes  
**Primary Actor:** Listener  
**Secondary Actors:** Podcast Host Platform  
**Goal:** Find an episode worth listening to, starting from the newest one  
**Trigger:** Listener opens the home page or the episode overview  
**Status:** Tested  

## Preconditions

- At least one episode is published

## Main Success Scenario

1. Listener opens the home page.
2. System shows the podcast introduction, an audio player for the latest episode, and the three most recent episodes with their thumbnail and episode label.
3. Listener asks for the full episode overview.
4. System lists the episodes newest first, three per page, each with its episode label, title, thumbnail, summary, publication date, up to three topics, and links to the listening platforms.
5. System groups the listed episodes under a heading per season, and specials under their own heading (BR-004).
6. Listener moves to the next or previous page of the overview.
7. System shows the requested page with its page number and the total number of pages.
8. Listener selects an episode.
9. System opens the episode (UC-002).

## Alternative Flows

### A1: Listen Directly On The Home Page

**Trigger:** Listener starts the latest episode in the home page player (step 2)  
**Flow:**

1. System plays the latest episode through the player of the Podcast Host Platform.
2. Use case ends.

### A2: Listen On An External Platform

**Trigger:** Listener chooses a listening platform on an episode card (step 4)  
**Flow:**

1. System opens the podcast on the chosen platform in a new window.
2. Use case ends.

### A3: Single Page Of Episodes

**Trigger:** All published episodes fit on one page (step 4)  
**Flow:**

1. System shows no page navigation.
2. Use case continues at step 8.

### A4: Filter By Topic

**Trigger:** Listener selects a topic on an episode card (step 4)  
**Flow:**

1. System opens the topic (UC-004).
2. Use case ends.

## Postconditions

### Success Postconditions

- Listener sees the chosen episode

### Failure Postconditions

_None — the use case changes no data._

## Business Rules

### BR-001: Episode Order

Episodes are always ordered by publication date, newest first.

### BR-002: Page Size

The episode overview shows three episodes per page; the home page shows the three most recent episodes.

### BR-003: Episode Label

A numbered episode is labelled with season and episode number (`S02E05`) on its own page and on the home page, and as
"Aflevering N" on the cards of the episode overview. A special has no number and is labelled "Special", or with its own special label when one is set.

### BR-004: Season Grouping

An episode without a season belongs to season 1. Specials are grouped apart from the seasons. The grouping keeps the
newest-first order of BR-001: a heading starts every run of episodes of the same season, or of specials, so a special
released between two episodes of a season shows that season's heading twice on its page.

### BR-005: Topic Limit On Cards

A card shows at most the first three topics of an episode.

### BR-006: Listening Platforms

The listening platforms are Spotify, Apple Podcasts, Amazon Music, iTunes, Deezer, Player FM and Podcast Addict; a platform without a configured link is not shown.

### BR-007: Picture Sizes

Every thumbnail, article image and portrait on the site is offered in several widths, as WebP with a JPEG fallback, with
its width and height stated. The browser loads the smallest version that is sharp at the size the picture is shown on
that screen. A picture that cannot be resized, such as an SVG, is shown as it is. The widths are those of UC-007 BR-007.
