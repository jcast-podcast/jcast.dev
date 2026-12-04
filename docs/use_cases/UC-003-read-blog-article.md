# Use Case: Read Blog Article

## Overview

**Use Case ID:** UC-003  
**Use Case Name:** Read Blog Article  
**Primary Actor:** Listener  
**Goal:** Read an article by the crew and find related episodes and articles  
**Trigger:** Listener opens the blog  
**Status:** Implemented  

## Preconditions

- At least one blog article is published

## Main Success Scenario

1. Listener opens the blog.
2. System lists the articles newest first, three per page, each with its publication date, title, image, summary, reading time and up to three topics. A summary longer than 250 characters is cut at a word boundary and marked with "...".
3. Listener selects an article.
4. System shows the title, publication date, up to three topics and the article image.
5. System shows each author with portrait, name, short bio and social profiles.
6. System shows the article text with its images, in the sizes of UC-001 BR-007.
7. Listener reads the article.
8. System shows related episodes and related blog articles.

## Alternative Flows

### A1: Article Without Summary

**Trigger:** The article has no summary of its own (step 2)  
**Flow:**

1. System shows the start of the article text: its first 70 words, cut at 250 characters at a word boundary, and
   marked with "..." when either limit cuts it.
2. Use case continues at step 3.

### A2: Author Known Only By Name

**Trigger:** An author is given by name instead of by person profile (step 5)  
**Flow:**

1. System shows the author's name only.
2. Use case continues at step 6.

### A3: Nothing Related

**Trigger:** No other content qualifies as related (step 8)  
**Flow:**

1. System shows no related section.
2. Use case ends.

## Postconditions

### Success Postconditions

- Listener has read the article

### Failure Postconditions

_None — the use case changes no data._

## Business Rules

### BR-001: Reading Time

Reading time is the word count divided by 200, rounded up, in minutes.

### BR-002: Related Episodes For An Article

An episode is related to an article when it shares at least one of the article's first three topics. Related articles follow UC-002 BR-002.

### BR-003: Page Size

The blog overview shows three articles per page, newest first.

### BR-004: Article Description

When an article has no description, its summary is used as the description shown to search engines and social media.
