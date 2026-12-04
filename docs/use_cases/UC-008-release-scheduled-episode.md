# Use Case: Release Scheduled Episode

## Overview

**Use Case ID:** UC-008  
**Use Case Name:** Release Scheduled Episode  
**Primary Actor:** Release Scheduler  
**Goal:** Put the prepared episode live on the first Monday of the month without manual work  
**Trigger:** The first Monday of the month, 08:00 Brussels time  
**Status:** Implemented  

## Preconditions

- A Crew Member has prepared the next episode apart from the main line

## Main Success Scenario

1. Release Scheduler starts at the scheduled time.
2. System finds the one prepared episode.
3. System replays the prepared episode on top of the main line.
4. System checks the front matter (UC-007 BR-006).
5. System advances the main line to the prepared episode, marks the release with the tag `released/<branch>` and
   removes the separate preparation, all three at once: if one of them fails, none of them happens.
6. System publishes the site (UC-007).

## Alternative Flows

### A1: No Prepared Episode

**Trigger:** No prepared episode exists (step 2)  
**Flow:**

1. System checks whether an episode was released in the last twelve hours.
2. If so, System ends without action; otherwise System reports the missing episode.
3. Use case ends.

### A2: More Than One Prepared Episode

**Trigger:** Several prepared episodes exist (step 2)  
**Flow:**

1. System refuses to choose and reports the conflict.
2. Use case ends.

### A3: Manual Release

**Trigger:** A Crew Member starts the release by hand (step 1)  
**Flow:**

1. System skips the date check.
2. Use case continues at step 2.

### A4: Episode Does Not Fit

**Trigger:** The prepared episode cannot be replayed on the main line without conflicts (step 3)  
**Flow:**

1. System leaves the main line and the preparation unchanged and reports the conflict.
2. Use case ends.

### A5: Front Matter Invalid

**Trigger:** The front matter check reports an error (step 4)  
**Flow:**

1. System leaves the main line and the preparation unchanged and reports the errors.
2. Use case ends.

## Postconditions

### Success Postconditions

- The episode is part of the main line and live on the site

### Failure Postconditions

- The main line is unchanged when no single prepared episode is found, when it does not fit or when its front matter is invalid

## Business Rules

### BR-001: Release Moment

Episodes are released on the first Monday of the month, from 08:00 Brussels time.

### BR-002: Prepared Episode Name

A prepared episode is recognised by its season and episode code (`sXXeXX`): it is prepared on a branch named `feat/sXXeXX` or `feature/sXXeXX`, nothing more.

### BR-003: One Release At A Time

Only one release runs at a time.

### BR-004: Linear Main Line

The main line only moves forward to the released episode; a release never adds a merge.
