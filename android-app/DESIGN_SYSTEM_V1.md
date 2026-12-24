# Simple Study Design System — v1.0

Status: approved visual direction; foundation added on the isolated `simple-study-design-v1` branch.

## Product personality
Simple Study should feel welcoming, capable, calm, encouraging, and easy to navigate. It should feel appropriate for middle-school learners, high-school learners, adults, and anyone returning to education—not childish and not like a dense textbook.

## Signature visual direction
- Deep navy for identity, headers, and strong navigation.
- Bright blue for primary actions and active states.
- Teal for supportive actions and positive learning cues.
- Warm gold for highlights and encouragement.
- Soft blue/teal/gold/purple/green/orange tints for subject and feature cards.
- White surfaces on a very light blue-gray page background.
- Rounded cards, clear spacing, readable typography, and restrained shadows.
- A friendly owl may be explored as a mascot; it must remain optional and should never make the interface feel childish or crowded.

## Shared navigation concept
Home · Library · Progress · Dictionary · Settings

Navigation labels and destinations must be checked against the app's actual implemented features before being presented as active controls. Do not add decorative buttons that do nothing.

## Home screen priorities
1. Brand header and clear online/offline status when that capability is implemented.
2. Personal welcome and learning focus.
3. Honest progress summary based only on tracked data; never invent percentages.
4. Primary actions: Add Study Material, Start Learning, Flashcards, Quiz, Practice Test.
5. My Study Materials overview.
6. Subject shortcuts.
7. Helpful next-step or study-tip cards, only when supported by real app state.

## Reusable component rules
- Use shared color, typography, shape, spacing, and component tokens.
- Cards and buttons should have consistent corner radii and touch targets.
- Maintain strong contrast and scalable text.
- Support narrow Android screens and vertical scrolling.
- Every interactive element must have a working action and accessible label.
- Use icons consistently; emoji may be used sparingly, not as the only visual language for critical navigation.

## Implementation safeguards
- Build #51 remains untouched.
- All work happens on `simple-study-design-v1`, based on `simple-study-build51`.
- Keep existing library files, assignments, Recently Removed/restore behavior, personalization preferences, and Driver's Permit subject.
- Do not invent learner progress, online status, curriculum verification, or features that are not implemented.
- No release build until the UI is integrated, compiled, tested, and reviewed.
- Keep dependencies and hosting free where practical; disclose any potential cost before introducing it.

## Current foundation
`SimpleStudyTheme.kt` centralizes the v1 palette, typography, and rounded shapes. It is a foundation only; existing screens have not yet been migrated to it.
