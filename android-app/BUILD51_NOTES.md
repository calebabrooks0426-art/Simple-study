# Build 51 implementation plan

Build 51 is developed only on `simple-study-build51`, based on the installed Build 50 source. Build 50 remains the user's installed, known-good version until Build 51 is built, signature-verified, downloaded, and installed as an update.

## Scope

### 1. Master-library removal and recovery
- Add a clear master-library Remove action, separate from subject-only assignment removal.
- Require confirmation before moving an item to Recently Removed.
- Keep trashed files inside the app's private storage; do not delete Android Files originals.
- Preserve assignment metadata so Restore can return the material to its prior master-library and subject state.
- Offer deliberate permanent deletion only from Recently Removed, with a second confirmation.
- Do not automatically delete extracted study sets or unrelated user data.

### 2. Personalize Your Learning
- Keep country, state/province/region, city, optional county, district, optional school, general grade/level, and curriculum/program editable.
- Provide guided, discoverable subject-level settings; changing one subject must not change another.
- Keep automatic alignment optional, with a clear way to restore it.
- Keep the Driver's Permit subject folder unchanged.
- Rename only the existing Driver's Permit Grade Level setting to Driver's Ed Class; make it optional, hide it for elementary learners, show it for middle-school/high-school/adult or other learners, and use a simple currently-taking-Driver's-Ed selection without a grade selector.

### 3. Curriculum-aware study generation
- Combine user-provided source material with the saved curriculum/location/grade profile.
- Use only verified curriculum standards and clearly identify the source and coverage.
- Prefer district-level standards when verified and available; otherwise transparently fall back to verified state/provincial or national standards, then user-provided materials.
- Never invent a district curriculum or claim alignment that has not been verified.
- Apply curriculum context to lessons, explanations, study guides, flashcards, quizzes, practice tests, recommendations, difficulty, and progression.
- Keep generation free and offline-first where feasible; no mandatory paid AI/API.

## Safety and acceptance checks
- Never uninstall the installed app to update it.
- Preserve application ID, signing key, app-private data, source originals, and learning progress.
- Master-library removal must not be confused with removing one subject assignment.
- Restore must recover the original file and assignment metadata.
- Permanent deletion must be deliberate and confirmed.
- Changing personalization must not delete materials or progress.
- Test actual UI flows and verify the APK build and signing before calling Build 51 complete.
- Cleanup is a separate postponed milestone; do not delete Android Files or repository items as part of Build 51.

## Implementation honesty
A UI field or saved preference alone does not count as curriculum integration. If a reliable district curriculum source is unavailable, the app must display that limitation and use only a clearly identified verified broader standard or user-uploaded curriculum.
