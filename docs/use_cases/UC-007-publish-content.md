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
4. System builds the whole site, including resized images in modern and classic formats.
5. System checks that every expected image was produced.
6. System replaces the live site with the new build.
7. System tells the Search Engine which pages changed.

## Alternative Flows

### A1: Draft Content

**Trigger:** The content is marked as draft (step 4)  
**Flow:**

1. System leaves the content out of the build.
2. Use case continues at step 5.

### A2: Images Missing

**Trigger:** An expected image is missing from the build (step 5)  
**Flow:**

1. System stops the publication and reports the missing image.
2. Use case ends.

### A3: Only Layout Changed

**Trigger:** No episode, article or page text changed (step 7)  
**Flow:**

1. System notifies no page.
2. Use case ends.

### A4: Page Recently Notified

**Trigger:** A changed page was notified less than five minutes ago (step 7)  
**Flow:**

1. System skips that page.
2. Use case continues at step 7 for the remaining pages.

## Postconditions

### Success Postconditions

- The live site shows the new content
- The Search Engine knows which pages changed

### Failure Postconditions

- The live site keeps the previous build when the build or image check fails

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

Guests, authors and hosts refer to a person profile by its identifier; a reference without profile is not shown.
