# Use Case: Review Analytics

## Overview

**Use Case ID:** UC-010  
**Use Case Name:** Review Analytics  
**Primary Actor:** Crew Member  
**Secondary Actors:** Podcast Host Platform, Analytics Provider, Listening Platform  
**Goal:** See in one place how each episode is doing, across every source of figures, on the Crew Member's own machine  
**Trigger:** Crew Member opens the analytics page of the development console while running the site locally  
**Status:** Draft  

## Preconditions

- The site runs locally in development mode
- The keys of the sources are in the production toolkit's environment file (BR-002)

## Main Success Scenario

1. Crew Member opens the analytics page of the development console.
2. System fetches the downloads per episode from the Podcast Host Platform, the page visits from the Analytics Provider
   and the plays from the Listening Platforms that offer them (BR-003).
3. System reads the latest exports of the Listening Platforms that offer no way to fetch them (BR-004).
4. System matches every figure to its episode (BR-005).
5. System shows one row per episode, newest first: its downloads, its plays per Listening Platform, the visits to its
   page and the total, with the moment each source was read.

## Alternative Flows

### A1: Source Not Available

**Trigger:** A source has no key, refuses the key or does not answer (step 2)  
**Flow:**

1. System shows the figures of the other sources and marks the missing source with the reason.
2. Use case continues at step 3.

### A2: No Export

**Trigger:** No export of a Listening Platform is present (step 3)  
**Flow:**

1. System marks that platform as missing and says where its export goes.
2. Use case continues at step 4.

### A3: Figure Without Episode

**Trigger:** A figure matches no episode (step 4)  
**Flow:**

1. System lists the figure apart, with the source and the name it came with, and leaves it out of the totals.
2. Use case continues at step 5.

### A4: Trend Over Time

**Trigger:** Crew Member chooses the trend over time (step 5)  
**Flow:**

1. Crew Member chooses weeks or months.
2. System shows the totals of every source per period (BR-006).
3. Use case ends.

### A5: Release Effect

**Trigger:** Crew Member chooses the release effect (step 5)  
**Flow:**

1. System shows, for every episode, its figures in the first days after its release, side by side (BR-007).
2. Use case ends.

### A6: Read Again

**Trigger:** Crew Member asks to read the sources again (step 5)  
**Flow:**

1. Use case continues at step 2.

## Postconditions

### Success Postconditions

- The Crew Member sees the figures of every available source per episode, over time or after release

### Failure Postconditions

- Nothing changes at any source, and nothing of the analytics reaches the generated site (BR-001, BR-008)

## Business Rules

### BR-001: Local Only

The analytics page exists only while the site runs locally in development mode. The generated site holds nothing of it:
no page, no script, no key and no figure.

### BR-002: Keys From The Production Toolkit

The keys are read from the production toolkit's environment file (`jcast-studio/.env`), the one the crew already keeps
for the episode pipeline. They are never written elsewhere, never shown on the page and never logged.

### BR-003: Sources That Are Fetched

The downloads come from the Podcast Host Platform (Transistor.fm), the page visits from the Analytics Provider (Google
Analytics), and the plays from the Listening Platforms that offer a way to fetch them (YouTube).

### BR-004: Sources That Are Exported

Listening Platforms that offer no way to fetch their figures (Spotify for Creators, Apple Podcasts Connect) are read
from the latest export the Crew Member downloaded from them.

### BR-005: Matching A Figure To Its Episode

A figure is matched on the most reliable key its source gives: the player address in the episode's front matter for the
Podcast Host Platform, the page address for the Analytics Provider, and the episode title for the Listening Platforms.

### BR-006: Periods

Weeks start on Monday and periods are counted in Brussels time.

### BR-007: Release Window

The release effect compares the first 7 and the first 30 days after an episode's date.

### BR-008: Read Only

The analytics page only reads: it never changes anything at a source.
