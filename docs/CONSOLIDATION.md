# VaultOS consolidation — 2026-12-06

## Source of truth

- `main` is the only retained working branch.
- Feature and experiment branches are retired only after their current implementation and planning material have been reconciled into the main tree.
- Historical planning snapshots are retained under `docs/archive/`; they are not active implementation specifications.

## Preserved product areas

- Capture, library, device-file browsing, safe external handoff and source provenance.
- Clipboard history, payload integrity, local typing memory and keyboard tools.
- Archive access, backup/restore, manifest preflight and path-containment checks.
- USB/OTG diagnostics and safe SAF import.
- Native content viewing, source-access resolution and API 34 provider test fixture.
- Signing-key safety boundaries and the prohibition on treating a debug preview as a production release.

## Preserved design and planning material

- Product foundation, UX redesign, keyboard benchmark and language-resource plans remain in active docs.
- Superseded north-star, keyboard V2, status, state, task and risk snapshots remain in `docs/archive/`.
- USB/OTG implementation plan and acceptance requirements remain in `docs/USB-OTG-PLAN.md`.

## Release boundary

The current CI artifact is an installable debug-signed preview APK, not a production release. Production signing remains blocked pending verified update-key lineage and real-device acceptance. A successful CI build does not by itself establish release readiness.
