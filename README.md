# PaperSI

Proof-of-concept system for automated **expediente** (case file) processing: staff submit a name plus supporting documents, the system gathers and organizes the relevant data using a document-reading SI (Gemini API), and a human reviewer approves the final result.

## Core idea

- **Workflows** are JSON definitions (ordered steps: input, source, extract, match, fill, validate, review, approve, notify), authored through a block-based designer in the app.
- **Canonical fields** give every piece of data one meaning across the system; mappings connect source fields to canonical fields and canonical fields to form fields. No matching is done by name.
- **Sources** are pluggable connectors (mock APIs, real APIs, document uploads).
- The SI (Gemini API) extracts structured data from documents and drafts forms; a human always reviews and approves before anything is finalized.
- Failures are classified, retried when transient, and recoverable: a run can be fixed and retried without losing completed work.

## Challenge requirements (Equity Link)

- **Problem to solve**: given a name and an expediente (case file), produce the document already filled in, with the source of each datum shown, and alerts for whatever is missing or doesn't add up — ready for a person to review and sign. It does not have to be legally binding.
- **Deployment rule**: no static HTML, Canva landing pages, Claude Artifacts, or localhost-only demos are acceptable deliverables. The result must run live, at a URL anyone can open. If a real constraint makes that impossible, that has to be raised with the organizers beforehand, not substituted silently.

## Status

Early POC. Backend is Java 21 + Spring Boot (Maven). Identity provider and form template format are still open decisions; auth for now is a single HTTP Basic admin account (see below).

## What's implemented so far

- A trimmed workflow engine (`input` → `source` → `extract` → `fill`) that loads a workflow JSON definition and runs it against supplied input, producing a filled form (`PersonForm` or `JobApplicationForm`, dispatched by the fill step's `"form"` value).
- A **mock CURP source** (`src/main/resources/fixtures/curp-mock.json`), standing in for the RENAPO CURP registry lookup.
- **Gemini-backed document extraction** for the `extract` step, for reading fields off an uploaded ID/license image.
- **Single admin user** HTTP Basic auth, so the whole API requires a credential when hosted publicly.

### Why the CURP source is mocked, not scraped

The RENAPO CURP lookup (`gob.mx/curp`) is a public form protected by Google reCAPTCHA — there is no official read API. Scraping it would mean bypassing that CAPTCHA, which this project won't do, and it also doesn't fit the source access ladder in the design notes (document upload / mock source is the correct fallback, browser automation is last-resort and needs written client permission). `MockCurpSourceConnector` implements the same `SourceConnector` interface a real connector would, so if the office later gets a genuine RENAPO API or export, swapping it in is a config change, not a rewrite.

### Document extraction (Gemini)

The `extract` step first checks for a manual/test override (`extractedDocuments` in the request body) and only calls Gemini if none is supplied. To extract from a real image, send it under `documents.<docType>` as base64:

```json
{
  "fullName": "Maria Fernanda Lopez Hernandez",
  "documents": {
    "id-card": { "data": "<base64 image bytes>", "mimeType": "image/jpeg" }
  }
}
```

Requires `GEMINI_API_KEY` to be set (see below); extraction results are cached in memory per document hash + field-schema version, so re-running the same image/field-set doesn't re-call the API.

## Running it

```bash
export ADMIN_PASSWORD=change-me
export GEMINI_API_KEY=your-key   # optional; only needed for real document extraction
./mvnw spring-boot:run
```

The app refuses to start without `ADMIN_PASSWORD` set. All endpoints require HTTP Basic auth as `admin` / `$ADMIN_PASSWORD`. Put this behind HTTPS before exposing it publicly — Basic auth sends the password on every request.

```bash
curl -u admin:change-me -X POST http://localhost:8080/api/workflows/curp-lookup-demo/run \
  -H 'Content-Type: application/json' \
  -d @examples/curp-lookup-found.json
```

See `examples/` for sample request bodies (a clean match, an ambiguous match, a not-found case, and a job-application form variant).

## Repository layout

This repository tracks this README, the application source, and example/test fixtures (`examples/`, `src/test/resources`). Planning documents, design notes, and local scratch files are kept out of version control.
