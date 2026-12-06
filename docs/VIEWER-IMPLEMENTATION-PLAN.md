# VaultOS Native Viewer Implementation Plan

**Status:** Locked implementation plan. This document defines the next product milestone; it does not claim that any native viewer is implemented or that the current app passes the acceptance gates.

**Parent baseline:** `product/vaultos-data-foundation` at `fd7ad567a501ce66e3c88aa557be76989594180f` (PR #20). This plan is intentionally stacked on that data-foundation work and does not change its schema or release status.

## 1. Product outcome

A saved item must be consumable from VaultOS whenever the format and device capabilities make that practical. The default action for supported content is an in-app viewer. An external application is an explicit fallback, not the hidden implementation behind a button labelled “Open”.

The user must always be able to tell:

- what kind of content VaultOS believes this is;
- whether the bytes are a private preserved copy or a reference to content elsewhere;
- whether the source is currently readable;
- whether VaultOS is rendering the actual content, a limited preview, or only metadata;
- why an item cannot be opened, and what recovery action is available.

A thumbnail, keyframe, album image or first PDF page is a preview only. It must never be represented as full playback or a complete document viewer.

## 2. Current baseline — verified from source

At the parent branch:

- The item detail is an `AlertDialog` in `MainActivity.kt`; images, video, audio and PDF show limited static previews.
- Video preview uses a single frame, audio preview can show embedded artwork, and PDF preview renders the first page. There is no native playback surface.
- `openItem()` sends `Intent.ACTION_VIEW` to Android and starts an external app chooser. This does not open content inside VaultOS.
- `ItemPreview` derives a `File` from `Uri.path`. That is not a valid general reader for `content://` URIs and must not be reused for full viewing.
- The app currently uses Compose, Navigation Compose, lifecycle-aware coroutines, Room, and AndroidX ExifInterface. The app module has no Media3 dependency at this baseline.
- App configuration: minSdk 33, targetSdk 35, compileSdk 35, Kotlin/JVM 17.

These findings are implementation constraints. Re-check the actual branch head and source before each code phase; do not assume this baseline remains unchanged after PR #20 is merged or updated.

## 3. Non-negotiable architecture

### 3.1 Route by explicit content identity

The viewer router must use the persisted discriminator and technical format family, with MIME as supporting evidence. It must not infer the destination from a display label or filename alone.

| Persisted identity | Destination |
|---|---|
| `FILE + IMAGE` | Native image viewer |
| `FILE + VIDEO` | Native video player |
| `FILE + AUDIO` | Native audio player |
| `FILE + DOCUMENT + application/pdf` | Native PDF reader |
| `FILE + CODE` or `FILE + TEXT_FILE` | Native text/code reader |
| `FILE + ARCHIVE` | Archive inspector where the archive format is supported |
| `FILE + ANDROID_PACKAGE` | Package details, then explicit Android installer handoff |
| `FILE + UNCLASSIFIED` or unresolved evidence conflict | Review / technical details; never guess a viewer |
| `TEXT` | Exact text reader |
| `NOTE` | Note reader/editor |
| `LINK` | Link details and explicit open-in-browser action; no automatic page fetch |

A family alone is not sufficient when stronger evidence conflicts. A conflicted or `NEEDS_REVIEW` item must retain its bytes and provenance and surface the evidence to the user. It may still be exported or explicitly handed to Android when the source is readable, but VaultOS must not silently reinterpret it.

### 3.2 One source-access boundary

Introduce a single source-access abstraction before implementing viewers. Candidate package: `com.vaultos.app.viewer.source`.

It must return a typed result, not a nullable filesystem path. It must support:

- managed private copies, after verifying the resolved canonical file is a regular readable file inside the VaultOS vault root;
- authorized `content://` sources through `ContentResolver`, preserving provider-granted access and handling expired/revoked permissions;
- file-backed references only after validating their authority and readability;
- explicit missing, revoked, unsupported and unsafe-source outcomes.

The abstraction should expose the operations each renderer needs (for example, open an input stream, open a file descriptor, or provide an authorized playback URI) and own the corresponding close/release lifecycle. Do not convert a content URI to `Uri.path`, copy every source to a temporary file by default, or assume a URI permission will remain valid forever.

For private copies, compare recorded byte length and SHA-256 when present before claiming integrity. Do not claim a hash was verified when no hash exists or a source could not be read. Avoid re-hashing large files on every playback when a verified preservation record can be trusted; define and test invalidation when the underlying file changes.

### 3.3 Viewer routing and UI state

Move viewer behavior out of the large `MainActivity.kt` detail-dialog branch into a dedicated viewer feature package. Keep navigation, data access, decoding/playback and presentation separated.

Every viewer has explicit states:

- Loading — source resolution or initial render is in progress.
- Ready — content is actually available to consume.
- Unavailable — missing payload or lost provider permission, with recovery guidance.
- Unsupported — content exists but this device/renderer cannot decode it.
- Corrupt — the decoder confirms invalid or damaged content.
- Failed — an unexpected recoverable operation failed; allow retry or explicit external handoff.

Do not collapse these into a blank surface, an endless spinner, a generic “can't open” toast, or a fake success. State changes must be lifecycle-aware and cancellation-safe.

### 3.4 Local-first and privacy boundary

The native viewer milestone is for local files and authorized local content-provider URIs. It must not fetch remote media, crawl a URL, upload content, or introduce analytics on file contents. Reject HTTP(S) sources in the media playback source layer; a saved `LINK` remains a link and is opened only through an explicit user action.

Do not add `INTERNET` permission solely for viewer playback. Do not add a background playback service in the first audio/video milestone. Do not execute files or archive contents.

## 4. Delivery sequence

Each phase is a separate reviewable implementation slice. A later phase must not be used to hide a failure in an earlier one.

### Phase 0 — Source access and viewer routing foundation

**Deliverables**

- Typed source resolver for private copies, authorized content URIs and validated file references.
- Explicit outcomes for unavailable, revoked, unsafe and unsupported sources.
- Viewer-route resolver based on `itemType`, `fileFamily`, MIME evidence and review/preservation state.
- A minimal viewer host/navigation contract so each viewer does not reimplement source lookup.
- External handoff as a distinct “Open with…” action, retaining read grants and using the best resolved MIME type.

**Acceptance**

- Unit tests cover every source kind, missing files, non-regular files, revoked provider access, unsupported schemes, generic MIME fallback and classification conflicts.
- Instrumentation tests use a test `ContentProvider` to prove that a `content://` source is read as a provider stream/descriptor, never as a path.
- A private-copy test proves that path traversal or a symlink outside the vault is rejected.
- The UI can distinguish “preserved private copy” from “device reference” and “metadata only”.
- No schema migration is introduced by this phase.

### Phase 1 — Native image viewer

**Deliverables**

- Full-screen image surface opened from the item detail and image rows.
- Fit-to-screen and actual-size modes; pinch zoom and pan; reset; orientation-aware rendering using ExifInterface where applicable.
- Previous/next navigation only when the caller provides a stable, ordered image context. Do not invent a gallery from an arbitrary database order.
- Bounded decoding for large images. Use sampled decoding and a tiled/region strategy where required; never decode an unbounded full-resolution bitmap onto the UI thread.
- Clear loading, unsupported format, corrupt image and source-unavailable states.
- Preserve the explicit “Open with…” fallback.

**Acceptance**

- Tests cover JPEG, PNG, WebP and device-supported HEIF/HEIC paths; unsupported AVIF/SVG or device decoder limitations are shown honestly.
- EXIF orientation is validated with fixtures.
- Large-image tests demonstrate bounded memory behavior and no main-thread decode.
- Gesture controls, system back, orientation changes, TalkBack descriptions and light/dark presentation are checked.
- The viewer displays image pixels from the selected source, not a thumbnail substituted as the final image.

### Phase 2 — Native video and audio playback

**Implementation direction**

Use AndroidX Media3 ExoPlayer as the playback engine, subject to a dependency/version and API compatibility check at implementation time. Pin one compatible Media3 version across its modules. Keep playback UI and state in the VaultOS Compose feature; a native player surface may be hosted with `AndroidView` where needed. Do not adopt a third-party player wrapper without a clear maintenance and lifecycle reason.

**Video deliverables**

- In-app playback with play/pause, seek, elapsed/total duration, volume and supported rotation/full-screen behavior.
- Visible buffering, ended, decoder/codec failure and source-unavailable states.
- No autoplay outside the explicit viewer route. Leaving the route pauses and releases the player.
- Device/codec capability failures offer a deliberate “Open with…” fallback.

**Audio deliverables**

- In-app play/pause, seek, elapsed/total duration, track title/artist where metadata exists, and embedded artwork when it can be decoded safely.
- Missing metadata is omitted, not fabricated.
- Playback is foreground-only in this milestone: pause and release when the viewer leaves or the app is backgrounded. Background playback, media notification and audio focus service behavior require a separately scoped milestone.

**Acceptance**

- Unit tests cover player state transitions and cleanup; instrumentation tests cover local `content://` and private-file playback.
- Tests cover unsupported codecs, corrupt/truncated media, zero-byte files, revoked access, seek boundaries and rapid route changes.
- A player is released exactly once and cannot continue playing after its owning viewer is dismissed.
- No remote source or new network permission is introduced.
- Manual playback checks are performed on the Redmi Note 12 Pro 5G / Android 14 (API 34), including real device codec behavior. Emulator success alone is not codec acceptance.

### Phase 3 — Native PDF reader

**Deliverables**

- Multipage PDF reader using Android `PdfRenderer` as the initial engine.
- Page navigation, zoom/pan, current-page indicator and bounded page rendering/cache.
- Page rendering off the main thread with renderer/page/file-descriptor lifecycle safely closed.
- Explicit password-protected, encrypted, corrupt and unsupported PDF states.
- Text search is not a launch blocker unless a reliable text extraction/search engine is deliberately selected; never imply that raster page rendering provides searchable text.

**Acceptance**

- Instrumented tests cover multi-page documents, page boundaries, rotation, large pages, invalid PDFs and lifecycle recreation.
- Memory remains bounded when paging through long documents.
- A source with no permission or missing bytes enters the correct unavailable state rather than a blank reader.
- Manual checks cover zoom, navigation and system back on API 34.

### Phase 4 — Text, links and remaining file families

**Deliverables**

- Full text/code reader with encoding detection policy, bounded loading for large files, search, selection and copy; no forced full-file allocation for huge text assets.
- Link detail/open flow that preserves raw and canonical URL values and performs no implicit network preview fetch.
- Archive inspector for supported formats, beginning with ZIP if it is the only safely supported format. Show entry names, sizes and paths; extraction must defend against path traversal, symlinks, zip bombs, excessive entry counts and total expanded size.
- APK/package metadata view with explicit Android installer confirmation. VaultOS does not install or execute packages itself.
- Office documents, ebooks and unsupported archive formats keep honest metadata and an explicit compatible-app fallback until a vetted renderer is selected. Never label a thumbnail as a complete preview.

**Acceptance**

- Text tests cover UTF-8, BOM, invalid byte sequences, long lines, large files and exact-content preservation.
- Archive tests cover traversal entries, absolute paths, symlink entries, duplicate names, oversized expansion and cancellation.
- Link tests prove no request is made just by viewing a bookmark.
- APK tests verify metadata display and that installation is delegated to Android's confirmation flow.
- Every unsupported type remains recoverable through export/share or an explicit external handoff when readable.

## 5. Cross-cutting quality gates

### Gate A — Product and interaction quality

- A viewer opens from the user's selected item and clearly identifies that item.
- Controls use VaultOS design tokens and work in light/dark themes and with system font scaling.
- Minimum 48dp touch targets, TalkBack labels/roles/state descriptions, keyboard/focus behavior where applicable, system Back, and reduced-motion behavior are covered.
- Loading, empty, unavailable, unsupported, corrupt and retry states are designed rather than improvised.
- No clipping on compact screens; test expanded widths/orientation where the viewer supports them.
- No modal item-detail dialog is stretched into a full viewer. Full-screen consumption gets a dedicated route/surface.

### Gate B — Semantic and preservation integrity

- Item type, technical family, MIME, classification evidence, preservation state and source identity remain distinct.
- Opening never mutates original payload bytes.
- The renderer never silently changes an item classification to make a viewer work.
- A preview cannot be mistaken for the full asset.
- A stale URI cannot be presented as a preserved private copy.
- A private-copy integrity claim requires actual verification against recorded metadata.
- All failures preserve the source item and offer an honest recovery or fallback route.
- No implicit network request, content upload, execution or background media behavior is introduced.

### Engineering and release gate

A phase is complete only when all of the following are true:

1. Code is committed to its feature branch and the exact head SHA is recorded.
2. Relevant JVM tests, Android lint and API 34 instrumentation tests pass on that SHA.
3. New error/edge cases have regression coverage; tests are not skipped to obtain a green build.
4. The PR contains source-level evidence, screenshots or a test matrix as appropriate, and a clear list of unsupported formats.
5. The physical-device acceptance relevant to the phase is recorded separately from emulator CI.
6. Gate A and Gate B are both explicitly marked PASS with evidence. Otherwise the phase remains open.

No production APK/AAB or release claim is authorized by this plan. A preview artifact may be produced only when the relevant phase's code and automated gates pass, and it must be labelled as a preview. Release signing, update continuity and production release remain separate gates.

## 6. Implementation rules

- Keep the data-foundation PR #20 independently reviewable; do not rewrite its migrations as part of viewer work.
- Rebase/retarget this work only after checking the actual merged parent SHA. Never assume a stacked branch is safe because GitHub reports it mergeable.
- Prefer small, testable files over adding more viewer logic to `MainActivity.kt`.
- Do not choose libraries by guess. Verify current official AndroidX documentation, compatibility and licensing at implementation time; pin versions and keep dependency changes minimal.
- Do not introduce fake sample media or hardcoded demo items into the product. Test fixtures belong only in automated tests.
- Do not claim “supported” based only on extension mapping. A supported format must be opened and exercised by the actual decoder/player on at least one supported API/device, with unsupported-device behavior tested.
- Keep a concise per-phase implementation log in the PR description, including exact commit SHA, CI run, test evidence, known limitations and remaining device checks.

## 7. Locked order and immediate next action

The order is **Phase 0 source access/routing → Phase 1 images → Phase 2 video/audio → Phase 3 PDF → Phase 4 text and remaining formats**.

The immediate next implementation task is Phase 0. Do not start Media3 playback or add a gallery UI before the source-access and routing tests pass. Do not start PDF or archive work in parallel with Phase 0; a single clear source-access contract must serve all viewers.
