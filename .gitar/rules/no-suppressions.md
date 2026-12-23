---
title: No suppressions to hide a finding
description: A finding is fixed, not hidden.
when: A pull request adds `@SuppressWarnings`, `// NOSONAR`, `@Disabled`, `@Ignore`, `noinspection` or a lint exclusion.
actions: Report a blocking finding for each added suppression with its file and line, and name the warning it hides.
---

A warning raised by the new runtime or by an analyzer is part of the migration. Fix its cause;
never add an annotation or comment that hides it.

Exception: a pull request whose body contains `<!-- sunset-shift:test-migration -->` (written by the
Gatekeeper only after the Challenger ran in test-migration mode) may replace an existing JUnit 4
`@Ignore` by JUnit 5 `@Disabled` on the same test, with the same reason text, one for one. Any other
added suppression in such a pull request is still blocking.
