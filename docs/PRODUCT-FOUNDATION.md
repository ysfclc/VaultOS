# VaultOS Product Foundation — UX, Design System & Capture Schema

**Status:** Design baseline for review. This is not a claim that the current app passes the visual or data-integrity gates. Pixel implementation is deliberately held until this model is accepted.

## 1. Goals, users and entity model

### Product promise

VaultOS is a private, dependable place to deliberately save, preserve, retrieve and recover personal digital things. It should feel like a personal library, not a storage-administration console, CRM or automatically populated dumping ground.

The first-use questions must be immediately answerable:

1. What have I saved?
2. Is the original content actually preserved, or is VaultOS only pointing to a file elsewhere?
3. How do I save something deliberately?
4. How do I find it again?

### Jobs to be done

- Save a file or a piece of text from another app without changing its contents.
- Keep a link as a link, rather than burying it in a generic text record.
- Write a note intentionally.
- Know where an item came from and whether it is still available.
- Find, group, export and restore saved items.
- Browse device/USB files without silently importing everything.

### Explicit entity types

A capture event is not itself a content type. Each captured payload receives exactly one discriminator.

| Entity | Created when | Required fields | Optional fields / relationships |
|---|---|---|---|
| **FileAsset** | User shares, picks or imports a file | id, type=FILE, displayName, detectedMime, extension, byteCount, preservationState, createdAt | sha256, sourceUri, privatePath, formatFamily, sourceEventId, user tags, collections |
| **TextSnippet** | User deliberately saves selected/shared/clipboard text | id, type=TEXT, exactBody, encoding=UTF-8, byteCount, sha256, createdAt | source app, source event, title, tags, collections |
| **LinkBookmark** | User shares a URL or explicitly chooses Save link | id, type=LINK, rawUrl, normalizedUrl, createdAt | title, domain, preview metadata, source event, tags, collections |
| **Note** | User chooses New note inside VaultOS | id, type=NOTE, title, exactBody, format, createdAt, updatedAt | tags, collections |
| **CaptureEvent** | Every capture attempt, including failures and partial batches | id, source, action, startedAt, status | source app, MIME evidence, classifier version, decision method, linked item IDs, failure code/message |
| **ClipboardEvent** | A clipboard change is recorded by the optional keyboard history feature | id, capturedAt, content kind, content hash, source app when available | linked payload id, pin state; event history is distinct from content identity |

FileAsset.formatFamily is a technical format, not a guess about what the file means: IMAGE, VIDEO, AUDIO, DOCUMENT, ARCHIVE, CODE, TEXT_FILE, ANDROID_PACKAGE, or UNCLASSIFIED.

**Unclassified is a review state, not a catch-all entity.** It is permitted only when evidence is insufficient or contradictory. The item remains a FileAsset with its original bytes and metadata, receives classificationStatus=NEEDS_REVIEW, and appears in a visible Review queue. The app must not silently label it “Other” and pretend the classification is complete.

No semantic business types such as Offer, Invoice, Lead, Task or Contact are inferred from arbitrary text. They are out of scope until there is an explicit user-created schema and workflow for them.

### Relationships and invariants

- A CaptureEvent can produce zero, one or many ContentItems. Failed attempts still have an event record.
- A ContentItem has exactly one discriminator: FILE, TEXT, LINK or NOTE.
- A ClipboardEvent is an event/provenance record; it is not a second copy of the content entity.
- Payload bytes are immutable after capture. Metadata edits do not rewrite payload bytes.
- Duplicate payloads may share a verified blob by SHA-256, but each capture event and source reference remains independently traceable.
- Every item has a preservation state: PRIVATE_COPY, DEVICE_REFERENCE, METADATA_ONLY, MISSING, PENDING, or FAILED. A URI reference is never presented as a preserved private copy.
- Every classification stores its evidence: USER_SELECTED, SIGNATURE, MIME, EXTENSION, or UNRESOLVED, plus classifier version and review state.

### Classification contract

1. **File**: classify the technical format from filename extension, declared MIME and file signature. Extension/MIME/signature conflict is not silently resolved by guessing; mark for review. application/octet-stream by itself is weak evidence.
2. **URL**: a single valid URL shared on its own may become LinkBookmark. Text containing a URL plus other words remains TextSnippet unless the user chooses Save link.
3. **Text**: preserve exact text as TextSnippet. Never infer that arbitrary text is an offer, invoice, task or note.
4. **Note**: only the explicit New note flow creates a Note.
5. **Unknown file**: retain the bytes and provenance as FileAsset / UNCLASSIFIED and request user triage. Never discard it or silently coerce it to “Other”.
6. **Validation**: validate URI readability, size, MIME, byte count and hash before marking a private copy successful. Preserve input and show a recoverable error on failure.
7. **Duplicates**: compare hashes, but do not erase capture history or source provenance.

### Findings from the current source

- FileClassifier.classify() returns "Other" for every file whose extension and MIME do not match its supported sets. FileClassifierTest.classifiesSharedTextAndUnknownFiles() explicitly expects blob.bin to become "Other". This is the catch-all behavior to remove.
- VaultRepository.importUri() substitutes application/octet-stream when Android's ContentResolver has no MIME type, and substitutes a generated filename when the provider supplies no display name. Together with an unknown extension, this makes the fallback common for provider-backed files.
- VaultItem.category is a free-form string. The database does not currently have an explicit content discriminator, classification evidence, confidence/review status, or a CaptureEvent table.
- Shared text is saved as a generic Text item. There is no LinkBookmark or Note discriminator in the current item schema.
- The keyboard clipboard listener is registered on service creation and auto-captures clipboard changes when KEY_AUTO_CAPTURE is true; the current default is true. That is a privacy-sensitive implicit capture path and should be opt-in, with a visible explanation and a manual save action.
- Device scanning and user capture are separate concepts in the code, but the current library presentation can make indexed device references look like deliberately saved content. The product must keep Browse (device contents) separate from Library (user-saved content).

## 2. Design tokens

Tokens are the only source of visual values. Components consume Material theme roles and Vault semantic tokens; component files must not contain literal color values or ad-hoc spacing/radius constants.

### Color roles

| Semantic token | Light | Dark | Use |
|---|---|---|---|
| surface | #F6F8F5 | #101612 | Main app canvas |
| surfaceRaised | #FFFFFF | #19221C | Sheets, dialogs, raised panels |
| surfaceSubtle | #EEF2ED | #202B23 | Quiet grouped backgrounds |
| border | #DCE4DC | #344137 | Dividers and outlines |
| textPrimary | #17231B | #E8F0E9 | Main content |
| textSecondary | #58675D | #AAB8AD | Supporting content |
| textDisabled | #89958C | #718076 | Disabled content |
| accent | #285C43 | #A8D8B9 | Primary action / selected state |
| onAccent | #FFFFFF | #14251B | Text/icons on accent |
| success | #247448 | #79C99A | Confirmed success |
| warning | #8A5A16 | #E6B96F | Needs attention |
| danger | #B13C3C | #F08B86 | Destructive/error |
| info | #315F86 | #8DBCE5 | Informational state |

These are proposed starting values. Before screen acceptance, compute contrast for actual foreground/background pairs and adjust any failing pair to WCAG 2.2 AA (4.5:1 normal text, 3:1 large text and non-text controls).

### Typography

Use system sans (Roboto) with a five-role scale. Use font weights 400, 500 and 600 only.

| Role | Size / line height | Use |
|---|---:|---|
| Display | 28 / 36sp | One key first-run or empty-state message |
| Title | 22 / 28sp | Screen and section titles |
| Body | 16 / 24sp | Main content and descriptions |
| Label | 14 / 20sp | Controls, chips, secondary actions |
| Meta | 12 / 16sp | Timestamps, provenance and supporting metadata |

Respect system font scaling. Do not shrink content to fit.

### Spacing, shape, elevation and motion

- Spacing scale: 4, 8, 12, 16, 24, 32, 40dp. Default screen gutter 20dp compact / 24dp expanded.
- Radii: 8dp controls, 12dp small surfaces, 18dp cards/sheets, 24dp modal surfaces, pill for chips.
- Elevation: 0dp base, 1dp subtle raised, 3dp menu/sheet, 6dp modal. Prefer tonal separation over shadows.
- Motion: 120ms pressed feedback, 180ms control transition, 240ms screen/section transition, 320ms sheet enter/exit; ease-out on enter, ease-in on exit. Respect system animator/reduced-motion settings.
- Layer order: base 0, sticky navigation 10, menus/popovers 20, sheets 30, blocking dialogs 40, transient announcements 50.
- Breakpoints: compact 0–599dp, medium 600–839dp, expanded 840dp+. No core horizontal scrolling.
- Density: Comfortable is default; Compact is an explicit preference for users who choose higher list density. Do not change text touch targets with density.
- Layout: single content column up to 600dp; centered max content width 720dp on expanded windows; 20–24dp gutters.

### Theme architecture

Implement one VaultTheme with light and dark ColorScheme, Typography, Shapes and a CompositionLocal for non-Material semantic roles (success, warning, danger, info, disabled text, spacing and motion). Every screen and the clipboard-history activity must use the same theme. No per-screen darkColorScheme() copies and no literal component colors.

## 3. Component inventory and state contract

| Component | Required states |
|---|---|
| Primary / secondary / text button | default, pressed, focused, disabled, loading, success, error |
| Text field / search field | empty, focused, filled, validation error, disabled, read-only |
| Type selector / format picker | unselected, selected, focused, disabled, needs-review |
| Filter chip / tab | default, selected, focused, disabled, count/badge |
| Item row | file/text/link/note, archived/reference/missing, pinned, selected, unavailable |
| Capture source tile | ready, permission-required, unavailable, processing, failed |
| Review banner / triage row | needs-review, conflict, confirmed, dismissed |
| Empty state | first-use guidance, filtered-empty, permission-empty, search-empty |
| Skeleton | list loading, detail loading; fixed geometry to prevent layout shift |
| Snackbar / banner | success, partial success, retryable failure, persistent warning |
| Bottom sheet | open, dismissing, blocking confirmation, submitting |
| Dialog | confirm, destructive confirm, conflict resolution, permission rationale |
| Progress indicator | indeterminate, determinate, complete, failed |
| Collection tile | empty, populated, selected, unavailable |
| Provenance block | source known, source partially known, source unknown |

All interactive controls must have visible focus, meaningful TalkBack labels, minimum 48dp touch targets, and disabled/loading semantics. Do not use a card as a generic clickable surface when a button or list item semantic is available.

## 4. Screen-by-screen information architecture

Primary navigation: **Library · Collections · Browse · Settings**. A persistent Save action is available from Library and other non-modal destinations. Search is a first-class top-bar action. No duplicate Library destination inside Browse.

### Library — goal: see and retrieve things deliberately saved

- Ready: recent saved items, search, type filters (All / Files / Links / Text / Notes), Review count only when triage is required.
- Empty: explain how to save from another app, import a file, save a link or create a note; one primary Save action.
- Loading: stable list skeletons, not a blank screen or spinner-only page.
- Error: preserve current query/filter; show the failing source and retry.
- Filtered-empty: explain the active filter and provide Clear filter.
- Success: after capture, show the new item at the top and a short confirmation with its type and preservation state.
- Partial success: show how many items saved and which failed; open the failed items in the Review/Retry queue.
- No storage metrics, USB diagnostics or large operational cards on this screen.

### Save — goal: deliberately choose what to preserve

Entry: Save action or Android share sheet.

Explicit choices: Import file(s), Save text, Save link, New note. USB import is under Browse/Import, not mixed with ordinary capture.

- Ready: source name and content preview; user can confirm type and destination.
- Loading: show copy/read progress and preserve the source selection.
- Error: state whether bytes were not read, hash validation failed, permission expired or storage is full; offer retry or choose another source.
- Success: show item type, name/title and whether a private copy exists.
- Ambiguous file: route to Review with evidence shown; never label it “Other”.
- Multiple files: show per-item outcomes; never report full success when some items failed.

### Review — goal: resolve genuinely unknown or conflicting types

- Ready: each item shows filename, MIME, extension, detected signature and why the system needs help.
- User action: select a technical file format or leave unresolved. Semantic labels are not offered as guesses.
- Loading: retain selection while validating.
- Error: preserve item and allow retry/skip without losing payload.
- Success: classification evidence becomes USER_SELECTED and item leaves the queue.
- Empty: state that everything is classified; do not show an empty dashboard card.

### Open, view and play — goal: consume preserved content without leaving VaultOS by default

Capture and preservation are not the same capability as opening. A file can be safely stored and correctly classified while still lacking an in-app viewer. The current candidate implementation has a detail dialog with limited static previews; its generic **Open** action sends an Android `ACTION_VIEW` intent to another application. That is not an in-app viewer.

The intended behavior is type-aware and explicit:

| Content / format | Default VaultOS behavior | External fallback |
|---|---|---|
| Images | Full-screen viewer; fit/actual-size, pinch zoom, pan, rotate where safe, swipe between nearby images; apply EXIF orientation | Open with another image app |
| Video | In-app playback with play/pause, seek, duration, volume and rotation; recover gracefully when the device lacks a decoder | Open with an installed video player |
| Audio | In-app playback controls, seek, track metadata and embedded artwork; background playback is a separate, deliberate scope | Open with an installed audio player |
| PDF | Multi-page viewer with page navigation, zoom and text search where available | Open with a PDF app |
| Plain text / code | Full-content reader with search, select/copy, encoding and large-file safeguards | Open with an editor |
| Office documents / ebooks | Show reliable metadata and an honest preview state; do not pretend a thumbnail is the complete document | Open with a compatible document reader |
| Archives | Inspect entries and offer safe, bounded extraction; never execute archive contents | Open with an archive manager |
| APK / Android packages | Show package identity, version and components; offer an explicit install flow with Android confirmation | Android package installer |
| Unknown / unsupported | Preserve and show metadata, size, hash, classification evidence and Review state | Open with another app, share or export |

A static thumbnail is not a viewer: video keyframes are not playback, audio artwork is not audio playback, and a PDF first-page render is not a document reader. Every viewer must have loading, unsupported-format, corrupt-file, missing-payload and decoder-error states. Keep an **Open with…** escape hatch where Android can handle the file, but do not make an external app a hidden prerequisite for basic image, video, audio or PDF consumption.

Opening is gated by preservation state and content verification. Resolve only a regular file inside the private vault or a still-authorized source URI; verify private-copy length/hash before claiming integrity; never treat a stale URI as an archived copy. Viewer rendering must be bounded and lifecycle-aware: do not decode full-resolution images or whole videos into memory, and release media/PDF resources when the viewer closes.

**Current implementation gap recorded during audit:** the detail UI shows a small image bitmap, one video frame, optional embedded audio artwork and the first PDF page. The Open action delegates through `ACTION_VIEW`; there is no in-app video/audio player or full-screen image/PDF viewer yet.

### Item detail — goal: understand, open, share, organize or recover one item

- Ready: exact content/preview where safe; type; source; captured time; preservation state; size/hash when relevant; tags/collections.
- Loading: content skeleton; do not imply content is available until integrity checks pass.
- Error: distinguish missing source, inaccessible URI, corrupt private copy and unsupported preview; retain metadata and recovery actions.
- Actions: Open, Share, Add to collection, Edit title/tags, Verify integrity, Export, Move to trash. Destructive action states its scope and is reversible where possible.
- Success: confirm the exact action and resulting state.

### Collections — goal: create useful personal groupings

- Ready: user-created collections, item counts and recent activity.
- Empty: explain that collections are optional; allow Create collection.
- Loading/error/success: standard skeleton, retry and confirmation.
- Collection detail: search/filter within the collection, add/remove items; removal never deletes the underlying item.

### Browse — goal: find files already on the device or attached storage

- Ready: device folders and explicit USB/SAF import.
- Empty: explain permission/device state; no implied VaultOS copy.
- Loading: show folder scan progress and cancellation.
- Error: permission denied, source unavailable, USB not detected and file read failure are distinct states.
- Success: user explicitly chooses Add to Library / Import; browsing alone does not capture or archive.
- Device references stay outside Library until the user chooses to add them.

### Search — goal: retrieve across saved content

- Ready: results grouped by File, Link, Text and Note; match context highlighted without modifying original text.
- Empty: suggestions to change query/type filter.
- Loading: skeleton rows.
- Error: preserve query and retry.
- Scope control: VaultOS Library by default; Browse/device index is an explicit separate scope.

### Settings — goal: control privacy, capture and preservation

Sections: Capture sources, Clipboard history, Device indexing, Archive and storage, Backup/restore, Keyboard, Appearance & density, Permissions, About.

- Clipboard auto-capture defaults OFF. Enabling it requires a plain-language explanation of what is observed, what is stored, retention and how to pause/clear it.
- Device auto-archive defaults OFF. Device browsing/indexing does not silently populate Library.
- Every permission has granted/denied/restricted states and a recovery path.
- Backup/restore displays last result, integrity verification and recoverable failure.

## 5. Implementation order and migration plan

Implementation is gated in this order; do not skip ahead to screens.

1. **Data contract**: add sealed/domain types and stable discriminator enums; define Room entities for CaptureEvent and explicit content type fields; keep file format family separate from semantic entity type.
2. **Classification**: replace "Other" with UNCLASSIFIED plus NEEDS_REVIEW; add MIME/extension/signature evidence and conflict handling; create a visible review queue. Never guess semantic meaning.
3. **Capture provenance**: create CaptureEvent before processing; update its status through pending/success/partial/failure; record per-item result and source. Do not swallow exceptions.
4. **Clipboard privacy**: make automatic clipboard capture OFF by default; retain explicit manual capture; keep event history distinct from saved payloads.
5. **Storage boundaries**: device scan is browse/index only and does not add every file to Library; only explicit Add to Library / Import creates a content item.
6. **Migration**: migrate existing category strings to technical format family; preserve unknown legacy values and mark them for review; do not delete, overwrite or silently coerce records. Preserve all payload paths, hashes, source strings and clipboard history.
7. **Token layer**: add one light/dark VaultTheme, semantic tokens and spacing/shape/motion tokens. Remove inline colors from all screens, including ClipboardHistoryActivity.
8. **Primitives and components**: implement the inventory above with state previews/tests and accessibility semantics.
9. **Flows**: implement Save, Review, Item detail, Search, Collections, Browse, Settings.
10. **Visual and data acceptance**: screenshots on the target Redmi device, font scaling, TalkBack, 320/600/840/1440dp layouts, light/dark, exact-byte round trips, migration fixtures, failure injection, duplicate/provenance tests.

### Data migration safety

Current Room database is version 4. The current items.category column is a free-form technical category and current clipboard records are in a separate clipboard_history table. A migration must be additive and reversible at the data level: add explicit discriminator/evidence/status columns and CaptureEvent tables; map known technical categories deterministically; map legacy "Other" and unknown values to UNCLASSIFIED / NEEDS_REVIEW; retain original legacy category in a migration field until verification. No existing item or payload is deleted as part of migration. Backup manifests need versioned schema handling and round-trip tests before rollout.

### Capture acceptance matrix

| Input | Expected entity | Expected behavior |
|---|---|---|
| PDF / office document | FileAsset | Technical format detected; byte/hash verified |
| Image / audio / video | FileAsset | Technical format detected; no semantic guess |
| ZIP / APK / source file | FileAsset | Correct format family; source untouched |
| Unknown extension + octet-stream | FileAsset / UNCLASSIFIED | Visible review queue; never “Other” |
| MIME and extension conflict | FileAsset / NEEDS_REVIEW | Explain conflicting evidence |
| Shared plain text | TextSnippet | Exact bytes and text preserved |
| Single standalone valid URL | LinkBookmark | Preserve raw URL and normalized URL |
| Paragraph containing a URL | TextSnippet | Do not convert to link automatically |
| New note | Note | Explicit user-created title/body |
| Clipboard auto capture disabled | No content item | No silent capture |
| Clipboard manual save | TextSnippet or FileAsset | User action and source event recorded |
| Multi-share with one failure | Successful items + failed CaptureEvent details | Partial outcome is visible |
| Duplicate payload from another app | New capture event, existing verified payload may be reused | Both provenance records remain |

## 6. Self-audit and gate status

### Data foundation implementation note

Draft PR #20 adds `rawUrl` and `canonicalUrl` separately for LinkBookmark, and `METADATA_ONLY` as its preservation state. Link records are metadata-only; they do not claim to contain a privately archived file payload. The v4→v5 migration maps legacy `Other` records to `Unclassified / UNCLASSIFIED / NEEDS_REVIEW` and retains their prior category in migration evidence. Text snippets created from the known Clipboard / Selected text sources are migrated as `TEXT`; ambiguous legacy Text records remain file assets rather than being guessed.

### Gate A — visual and interaction quality

**Not passed yet; no new screen is being presented as accepted.** This document establishes the visual system, component states and IA before pixel implementation. The current app still has multiple independently defined dark themes, hardcoded colors in components, a statistics-first legacy HomePage, and duplicated/fragmented interaction patterns. Those are known redesign targets.

### Gate B — semantic and data integrity

**Not passed yet.** The data foundation is now being implemented in stacked draft PR #20: schema v5, a v4→v5 migration, explicit item discriminators, capture-event provenance, URL metadata, and opt-in clipboard capture. CI, migration/backup round-trip coverage, signature-based classification, and end-to-end UI flows remain unverified; this is not an accepted or releasable build.

### Product completeness checklist

- [ ] Token system implemented and used end-to-end.
- [x] Design tokens specified for light and dark themes.
- [x] Entity model and discriminators specified.
- [x] Unknown classification is an explicit triage state in the proposed model.
- [ ] Room migration and backup compatibility implemented and tested.
- [ ] Capture provenance and per-item partial failures implemented.
- [ ] Clipboard auto-capture default changed and privacy UX added.
- [ ] Every screen has implemented empty/loading/error/success states.
- [ ] Components have implemented focus, disabled, loading and error states.
- [ ] Keyboard and TalkBack verified on primary flows.
- [ ] Responsive behavior verified at 320 / 600 / 840 / 1440dp.
- [ ] Light and dark themes verified on device.
- [ ] Contrast measured for actual rendered token pairs.
- [ ] Destructive actions confirmed/reversible.
- [ ] No hardcoded component colors or ad-hoc visual values remain.
- [ ] Real-device visual acceptance completed.

### Self-critique

- **What looks dated today?** Independent dark palettes, large operational cards, multiple nested navigation destinations, card-heavy lists and screens mixing diagnostics with personal content.
- **What data is being coerced?** Unsupported file types become "Other"; shared text is always stored as generic Text; MIME absence is replaced by octet-stream; clipboard changes can become saved content without a fresh user action.
- **What state is missing?** Explicit item type, unclassified/review state, source capture event, partial batch outcome, classification evidence, preservation state distinctions and recoverable failure reasons.

**Release decision:** no merge, production APK or release signing from this design work. The next implementation starts only after the entity model and Library/Save/Review navigation are agreed. The existing candidate remains unaccepted until both gates pass.
