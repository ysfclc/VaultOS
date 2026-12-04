# VaultOS experience and capture reset

Status: product audit and first behavior correction. This document records observed source behavior, not a claim that the full redesign is complete.

## Product promise

VaultOS should feel like a quiet, dependable personal library: save something deliberately, preserve it exactly, and find it again. It is not a storage-administration dashboard, CRM, or semantic lead classifier.

## Evidence from the current candidate

- `MainActivity.kt` is a 1,786-line Compose screen and workflow container.
- The bottom navigation exposed Home, Library, Files, Organize and More. Settings and Apps were hidden behind More; Files contained another Library view.
- Home led with item counts, archived bytes and device free-space metrics, followed by a prominent USB diagnostics card. These are secondary operational details.
- The share-intent path used `runCatching` without surfacing success or failure to the user.
- `StorageScanWorker` indexed the initial shared-storage tree and then automatically copied every newly detected/modified eligible file into the private archive.
- `FileClassifier` is deterministic file-type classification only. It has no Offer category, semantic lead classifier, or rule that can distinguish a quotation, invoice, job offer, personal note, or random text by meaning.

## First correction in this branch

- Keep device scanning/indexing separate from archiving.
- Default newly discovered files to indexed references; preserve their original location.
- Make copying new files into the private archive an explicit opt-in setting.
- Give Android share intents visible saved/failed feedback instead of silently swallowing errors.
- Simplify primary navigation to Library, Browse, Collections and Settings.
- Remove the duplicate Library view from Browse; Browse is for device folders and Recycle Bin.

## Target information architecture

1. **Library** — one calm, searchable stream of things VaultOS has saved or indexed, with clear source and preservation status.
2. **Browse** — navigate existing device folders without implying that every file has been copied into VaultOS.
3. **Collections** — user-created groupings, tags, saved searches and duplicates; do not make users organize everything before it is useful.
4. **Settings** — permissions, capture sources, archive policy, keyboard, backup/restore and USB diagnostics.

Capture should be a clear primary action, not an icon whose behavior users must guess. The next UI increment should replace the statistics-first home with a focused Library landing view, contextual empty states, visible capture results and a single item-detail experience.

## Capture and classification contract

- A share, clipboard action, file picker selection, or explicit user action is a capture event.
- A device scan is indexing, not capture. Indexing must not silently imply that bytes were copied.
- Archiving is a separate preservation action and must be clearly disclosed/opt-in.
- File type is derived from filename signature and MIME type. Semantic meaning is not guessed into labels such as Offer, Invoice, Lead or Task.
- Unknown or ambiguous types remain **Other / Unclassified** until the user chooses a type or tag.
- Keep original payload bytes, hash, filename, timestamp and source/provenance; report partial failures and never display success for a failed operation.

## Required regression matrix

| Input | Expected behavior |
|---|---|
| Shared PDF/image/video/audio | Preserve exact bytes; show file-type category and share source |
| Shared text or URL | Preserve exact text; do not invent a semantic category |
| Shared file with text plus attachment | Preserve both only when both are distinct payloads; report the count |
| Unknown binary / missing extension | Keep as Other / Unclassified; do not guess semantic meaning |
| Initial device scan | Index existing files; do not copy them |
| New file detected while auto-archive is off | Index a reference; leave original untouched |
| New file detected while auto-archive is on | Copy, hash-verify and report archive state |
| Permission denied, URI expired, source removed, copy interrupted | Show a useful failure; do not claim it was saved |
| Duplicate content from different sources | Preserve provenance/capture events without duplicate payload loss |

## UI acceptance

- First screen answers: what is here, how do I save something, and how do I find it?
- No large storage metrics or USB diagnostics on the main Library screen.
- Primary navigation has no duplicate destinations and Settings is directly reachable.
- Every item makes its state obvious: indexed reference vs private archived copy.
- Capture and import outcomes are visible, including partial failure.
- Touch targets meet 48dp minimum; typography, contrast, TalkBack labels, font scaling and dark/light themes are tested.
- Validate on the Redmi Note 12 Pro 5G before calling the redesign accepted.

## Platform design references

- Android core quality guidelines: https://developer.android.com/docs/quality-guidelines/core-app-quality
- Adaptive layouts and window size classes: https://developer.android.com/develop/adaptive-apps/guides/adaptive-dos-and-donts


## Library UI increment

- The app now opens directly into Library rather than the statistics-first Home dashboard.
- The Library has simple All / Saved / On device / Pinned filters and uses a quieter, divider-based list rather than a stack of heavy cards.
- Item rows distinguish a private VaultOS copy from a reference to a file that remains on the device.
- A single **Save** action opens a bottom sheet with two explicit actions: Paste clipboard and Import files. Clipboard history and search remain separate top-bar actions.
- The former duplicate Library tab under Browse was removed in the previous increment; Browse is for device folders and Recycle Bin.

This is a first UI direction, not final visual acceptance. Detail presentation, accessibility, light/dark theme behavior and target-device usability still require review.
