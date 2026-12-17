# Use Case: Publish Due Content

## Overview

**Use Case ID:** UC-009  
**Use Case Name:** Publish Due Content  
**Primary Actor:** Release Scheduler  
**Goal:** Put an episode or article live on its date when it was delivered ahead of that date  
**Trigger:** Every half hour, at minutes 7 and 37  
**Status:** Tested  

## Preconditions

- The content is on the main line, not marked as draft, and was left out of the live site because its date had not come (UC-007 A1)

## Main Success Scenario

1. Release Scheduler starts at the scheduled time.
2. System lists the episodes and articles on the main line whose date has come.
3. System reads which pages the live site lists in its sitemap.
4. System finds the due pages that the live site does not list.
5. System publishes the site (UC-007).

## Alternative Flows

### A1: Nothing Due

**Trigger:** Every due page is already on the live site (step 4)  
**Flow:**

1. System ends without action.
2. Use case ends.

### A2: Live Sitemap Unreadable

**Trigger:** The live sitemap cannot be read or lists no page (step 3)  
**Flow:**

1. System reports the failure and publishes nothing.
2. Use case ends.

### A3: Manual Start

**Trigger:** A Crew Member starts the check by hand (step 1)  
**Flow:**

1. Use case continues at step 2.

### A4: Unreadable Date

**Trigger:** The front matter of an episode or article cannot be read, or its date cannot be read (step 2)  
**Flow:**

1. System reports a warning for that page and leaves it out of the due pages.
2. Use case continues at step 2 for the other pages.

## Postconditions

### Success Postconditions

- Every due episode and article is live on the site

### Failure Postconditions

- The live site is unchanged when the live sitemap cannot be read

## Business Rules

### BR-001: Due Moment

Content is due from the start of its date in Brussels time, or from its date and time when a time is given.

### BR-002: Compare With The Live Site

What is due is compared with the live site, not with a window of dates, so a missed or failed run is caught up by the next one.

### BR-003: Article Address

An article is found on the live site by its slug, an episode by its folder name in lowercase.
