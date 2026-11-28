# PaperSI

Proof-of-concept system for automated **expediente** (case file) processing: staff submit a name plus supporting documents, the system gathers and organizes the relevant data using a document-reading AI (Gemini API), and a human reviewer approves the final result.

## Core idea

- **Workflows** are JSON definitions (ordered steps: input, source, extract, match, fill, validate, review, approve, notify), authored through a block-based designer in the app.
- **Canonical fields** give every piece of data one meaning across the system; mappings connect source fields to canonical fields and canonical fields to form fields. No matching is done by name.
- **Sources** are pluggable connectors (mock APIs, real APIs, document uploads).
- The SI (Gemini API) extracts structured data from documents and drafts forms; a human always reviews and approves before anything is finalized.
- Failures are classified, retried when transient, and recoverable: a run can be fixed and retried without losing completed work.

## Status

Early POC planning stage. Backend language/framework, identity provider, and form template format are still open decisions.

## Repository layout

This repository tracks only this README and the application source as it is built. Planning documents, design notes, and local scratch files are kept out of version control.
