# Use Case: Meet The Crew

## Overview

**Use Case ID:** UC-005  
**Use Case Name:** Meet The Crew  
**Primary Actor:** Listener  
**Goal:** Learn who makes the podcast and how to reach them  
**Trigger:** Listener opens the about page  
**Status:** Implemented  

## Preconditions

- The hosts have a person profile

## Main Success Scenario

1. Listener opens the about page.
2. System shows who the podcast is for, where to listen, and how to contact the crew.
3. System shows the main topics of the podcast.
4. System shows each host with portrait (UC-001 BR-007), name, a short introduction and links to their website and social profiles.
5. Listener follows a link to a host, a topic or a contact channel.

## Alternative Flows

### A1: Host Without Introduction

**Trigger:** A host has no about text (step 4)  
**Flow:**

1. System shows the host's bio, or else the host's description.
2. Use case continues at step 5.

## Postconditions

### Success Postconditions

- Listener knows the crew and how to contact them

### Failure Postconditions

_None — the use case changes no data._

## Business Rules

### BR-001: Host Order

Hosts are shown in the order the about page lists them.

### BR-002: Host Links

A host shows only the website, LinkedIn and Instagram links that are filled in.
