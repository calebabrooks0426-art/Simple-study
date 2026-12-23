# Build 49 scope

Build 49 starts from the verified Build 48 commit and preserves all existing PDF reading, extraction, internal material storage, offline study-set generation, flashcards, quiz, notes, and glossary features.

This increment adds the first editable Personalize Your Learning screen:
- Optional country, state/province/region, county, school district, school, general grade/learning level, and curriculum/program fields.
- Automatic curriculum-alignment preference.
- Independent grade/learning-level overrides for each built-in subject.
- Restore automatic settings, save/return, skip, and a replayable help dialog.
- Preferences are stored locally and do not delete study materials or progress.

Important: personalization preferences are now stored and editable. Curriculum-aware content selection still needs to be connected to the future independent-practice and regulated-practice engines; this UI does not claim to provide verified jurisdiction-specific content yet.

Storage policy remains unchanged: imported originals and extracted text remain in Simple Study's private app storage. No extracted text is automatically exported to Android Files.

## Material removal controls — restore missing functionality

The library and every subject folder must expose clear removal controls:
- In a subject folder: "Remove from this subject" / "Move to My Study Materials". This removes only that subject assignment; the master-library item and original remain intact.
- In My Study Materials: "Remove from My Study Materials" with a clear confirmation. Do not silently destroy a source file in Android Files.
- Use a recoverable in-app Recently Removed/Trash area for items removed from the master library, with Restore and explicit permanent-delete controls. Keep this separate from ordinary subject removal.
- Removing a material must also handle its app-private extracted-text entry and associated generated study sets coherently; do not leave broken links or silently discard study resources.
- The user must be able to distinguish removing an assignment, removing an app-library item, and permanently deleting an app-stored item.
