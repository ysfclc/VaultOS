# Backup manifest v2 relationship validation — 2026-12-25

## Finding

The current v2 manifest validator checked required fields and duplicate primary IDs, but it did not verify that organization relationship rows referred to entities present in the same backup. A malformed backup could therefore pass preflight with dangling `itemTags`, `collectionItems`, or `itemMetadata` references. Duplicate relationship rows were also accepted.

This matters because restore copies payload files before applying the catalogue transaction. The validator must reject inconsistent relationship data before restore begins.

## Change

- Validate that v2 `records` exist and pass the existing record ID, relative-path and SHA-256 checks.
- Require every `itemTags.itemId` to exist in records and every `itemTags.tagId` to exist in `userTags`.
- Require every `collectionItems.collectionId` to exist in `userCollections` and every `collectionItems.itemId` to exist in records.
- Require every `itemMetadata.itemId` to exist in records.
- Reject duplicate item/tag and collection/item relationship pairs.
- Keep v1 compatibility unchanged; these cross-section checks apply only to v2.

## Regression coverage

Added JVM cases for dangling item, tag and collection references, dangling metadata references, and duplicate relationship pairs. Existing format, path, digest, section-shape and index-only reference tests remain.

## Validation boundary

The source changes and tests are committed to the review branch. They are not yet considered validated until the exact-head GitHub Android workflow completes successfully. This is manifest preflight coverage, not an end-to-end SAF backup/restore round-trip or Room migration suite. Physical Redmi and external-storage acceptance remain open. No signing identity, package ID, database schema, backup format version or user data was changed.
