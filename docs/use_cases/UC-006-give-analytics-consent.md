# Use Case: Give Analytics Consent

## Overview

**Use Case ID:** UC-006  
**Use Case Name:** Give Analytics Consent  
**Primary Actor:** Listener  
**Secondary Actors:** Analytics Provider  
**Goal:** Decide whether the visit may be measured anonymously  
**Trigger:** Listener visits the site for the first time on a device  
**Status:** Implemented  

## Preconditions

- Listener has not answered the consent question on this device

## Main Success Scenario

1. Listener opens any page.
2. System asks whether the visit may be measured anonymously.
3. Listener accepts.
4. System remembers the answer on the device.
5. System starts measuring the visit with the Analytics Provider.

## Alternative Flows

### A1: Listener Declines

**Trigger:** Listener declines (step 3)  
**Flow:**

1. System remembers the refusal on the device.
2. System does not measure the visit.
3. Use case ends.

### A2: Listener Closes The Question

**Trigger:** Listener closes the question without answering (step 3)  
**Flow:**

1. System does not measure the visit.
2. Use case ends; the question is asked again on the next page.

## Postconditions

### Success Postconditions

- The answer is remembered on the device
- Visits are measured from now on

### Failure Postconditions

- No visit is measured without an explicit acceptance

## Business Rules

### BR-001: Opt-in Only

Analytics is loaded only after explicit acceptance; no answer means no measurement.

### BR-002: Remembered Answer

Once answered, the question is not asked again on that device, and an earlier acceptance starts measurement on every page.
