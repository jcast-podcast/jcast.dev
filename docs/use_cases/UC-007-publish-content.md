# Use Case: Publish Content

## Overview

**Use Case ID:** UC-007  
**Use Case Name:** Publish Content  
**Primary Actor:** Crew Member  
**Secondary Actors:** Search Engine  
**Goal:** Put a new or changed episode, article or person profile live on the site  
**Trigger:** Crew Member delivers a change to the main line of the site  
**Status:** Draft  

## Preconditions

- Crew Member may change the site's sources

## Main Success Scenario

1. Crew Member writes an episode or article, with its images, topics and the people involved.
2. Crew Member adds or updates the person profile of each new guest or author.
3. Crew Member delivers the change.
4. System checks the front matter of every episode and article, and the topics and person profiles it refers to.
5. System builds the whole site and checks that every page renders and keeps its address.
6. System checks that every expected image was produced.
7. System replaces the live site with the new build.
8. System tells the Search Engine which pages changed.

## Alternative Flows

### A1: Draft Content

**Trigger:** The content is marked as draft or dated in the future (step 5)  
**Flow:**

1. System leaves the content out of the build.
2. Use case continues at step 6.

### A2: Images Missing

**Trigger:** An expected image is missing from the build (step 6)  
**Flow:**

1. System stops the publication and reports the missing image.
2. Use case ends.

### A3: Only Layout Changed

**Trigger:** No episode, article or page text changed (step 8)  
**Flow:**

1. System notifies no page.
2. Use case ends.

### A4: Page Recently Notified

**Trigger:** A changed page was notified less than five minutes ago (step 8)  
**Flow:**

1. System skips that page.
2. Use case continues at step 8 for the remaining pages.

### A5: Front Matter Invalid

**Trigger:** The front matter breaks a rule of BR-006 (step 4)  
**Flow:**

1. System stops the publication and reports each error with the file it is in.
2. Use case ends.

## Postconditions

### Success Postconditions

- The live site shows the new content
- The Search Engine knows which pages changed

### Failure Postconditions

- The live site keeps the previous build when the front matter check, the build or the image check fails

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
An episode's folder starts with its season and episode code, and no two episodes share a number. An article's folder
starts with its date and equals its slug. Legacy differences are reported as warnings and never stop the publication.
