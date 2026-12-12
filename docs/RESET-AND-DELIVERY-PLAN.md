# VaultOS reset and delivery plan

**Baseline:** `main` at `c10beabce194ebe5bee2127a6767b5f85d0c883b` (2026-12-07; verified current HEAD during the 2026-12-12 audit).
**Working rule:** one branch (`main`); preserve existing capabilities and historical decisions; no release APK until update safety and device acceptance are proven.

## Product contract

VaultOS is a local-first personal content-rescue layer. It deliberately captures, faithfully preserves, retrieves, and safely recovers a person's digital things. It is not a general file manager with a memory feature bolted on, a cloud assistant, or an automatic dumping ground.

The product sequence is:

1. **Capture** — deliberate share, import, text, link, note and explicitly enabled clipboard paths.
2. **Preserve** — exact bytes/text, hashes, source provenance, truthful preservation state, recoverable failure.
3. **Retrieve** — one coherent saved library with full-content search, useful filters, collections and item detail.
4. **Recover** — verified export/backup/restore, trash and integrity checks.
5. **Connect** — safe read-only device/USB discovery and explicit import boundaries.
6. **Intelligence** — only after the previous layers are dependable; deterministic, local, source-visible actions first.

## Product boundaries that must remain explicit

- **Library** contains things deliberately saved or imported into VaultOS.
- **Browse** explores existing device/USB storage. Indexing a file does not make it a saved Library item.
- **Capture events** record attempts and provenance; they are not duplicate content entities.
- **Review** is a user-facing queue for genuinely unknown or conflicting technical file classifications. Never invent semantic labels.
- **Preservation state** is visible and honest: a device reference is not a private copy.
- **Memo** owns broader meaning-making and cross-app automation; **Locco** owns app observation. VaultOS remains the local content-rescue layer.

## Delivery sequence

### M0 — Establish a trustworthy baseline
- Confirm main-only branch state, latest source, Gradle identity, signing workflow and current CI.
- Preserve all existing features; no broad cleanup or package/signing changes during UX work.
- Reconcile documentation drift without deleting historical records.
- Build from source and run JVM tests + lint before and after each code slice.

### M1 — Library experience (current implementation slice)
- Make Library feel like a deliberate personal library, not a generic indexed-file list.
- Keep saved-content boundary, filters, search, pinning and all existing actions intact.
- Use real data only; no fake dashboard statistics, sample records or decorative status.
- Keep Browse, Collections, Settings, USB, keyboard and file-management functionality reachable.
- Acceptance: existing data renders without migration; empty/filtered states remain useful; list actions and navigation remain unchanged; light/dark theme and accessibility semantics remain intact.

### M2 — Capture and Review end-to-end
- Trace every share/import/text/link/note/clipboard path through exact payload, event record, classification evidence, preservation state and visible result.
- Add a real Review queue for unknown/conflicting formats; user-selected technical classification only.
- Prove partial multi-file success/failure reporting and retry without losing source payload.
- Add repository and UI journey tests; no UI-only mock success.

### M3 — Item opening and provenance
- Distinguish thumbnail from viewer.
- Implement bounded in-app image, PDF, text and media experiences in staged slices, retaining Android “Open with…” fallback.
- Show source, time, exact preservation state, integrity and recovery actions.

### M4 — Recovery and Connect
- Exercise backup/restore round trips, corruption, interruption, path traversal and partial failures.
- Validate SAF/USB import as read-only against source media; test cancellation and permission loss.
- Verify recycle-bin restore and file-operation safety.

### M5 — Device acceptance and release
- Run migration, JVM, lint and instrumentation tests.
- Run a documented Redmi Note 12 Pro 5G acceptance matrix: install/update without uninstall, preserve app-private data, share/import, search, open, backup/restore, permissions, keyboard boundaries, USB, large files and accessibility.
- Verify exact signer lineage and package identity. A successful build or CI emulator is not physical-device acceptance.
- Publish no APK and give no uninstall instruction until update compatibility is proven.

## Engineering guardrails

- No destructive schema or package identity change without a migration and explicit evidence.
- No feature removal as a shortcut to simpler navigation.
- No fake/sample content in production screens.
- No claim of completion from compilation alone.
- Every user-facing workflow must have loading, empty, success, partial-success, failure and retry behavior appropriate to that workflow.
- Every meaningful screen change must have a test or a recorded, repeatable manual acceptance case.
- Update the state ledger and release gate only with verified facts.

## Baseline risks to keep visible

- Current `MainActivity.kt` concentrates navigation and many screens in one large file; incremental extraction is safer than a rewrite.
- Product foundation describes a Review queue and richer in-app viewers that are not yet fully surfaced/implemented.
- CI emulator startup has been unreliable; lack of screenshot/device evidence must be reported honestly.
- Release signing/update lineage and app-private data preservation are release blockers, not UX tasks.
