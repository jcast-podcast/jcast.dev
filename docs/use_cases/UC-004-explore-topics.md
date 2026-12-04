# Use Case: Explore Topics

## Overview

**Use Case ID:** UC-004  
**Use Case Name:** Explore Topics  
**Primary Actor:** Listener  
**Goal:** Find all episodes and articles about one subject  
**Trigger:** Listener opens the topic directory or selects a topic  
**Status:** Implemented  

## Preconditions

- At least one episode or article has a topic

## Main Success Scenario

1. Listener opens the topic directory.
2. System lists every topic alphabetically, with the number of items and its description.
3. Listener selects a topic.
4. System shows the topic with the number of items about it, a choice of all other topics, the episodes about the topic and the articles about the topic, newest first.
5. System shows the first three items and the page navigation.
6. Listener moves to the next or previous page.
7. System shows the next three items, hiding a group that has no item on that page.

## Alternative Flows

### A1: Switch Topic

**Trigger:** Listener chooses another topic from the choice of topics (step 4)  
**Flow:**

1. System opens the chosen topic.
2. Use case continues at step 4.

### A2: Few Items

**Trigger:** The topic has three items or fewer (step 5)  
**Flow:**

1. System shows all items without page navigation.
2. Use case ends.

## Postconditions

### Success Postconditions

- Listener sees the content about the chosen topic

### Failure Postconditions

_None — the use case changes no data._

## Business Rules

### BR-001: Topic Address

A topic is addressed by its name in lowercase, without accents, with every run of spaces or punctuation replaced by one hyphen and none at the start or end ("Developer Life" becomes `developer-life`, "Café & Code" becomes `cafe-code`); its description is looked up by that same key.

### BR-002: Page Size

A topic page shows three items per page, counting episodes and articles together, episodes first.

### BR-003: Topic Description For Search Engines

The description of a topic is used as the description shown to search engines.

### BR-004: Every Topic Has A Description

Every topic in the topic list has a name and a description; a topic without one stops the publication (UC-007 BR-011).
