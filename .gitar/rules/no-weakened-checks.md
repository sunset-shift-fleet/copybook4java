---
title: Checks are never weakened
description: A migration must not switch off, skip or loosen a check to get a green build.
when: A pull request changes build or CI files, such as pom.xml, build.gradle, .github/workflows, surefire, failsafe, checkstyle, spotbugs, PMD, JaCoCo or enforcer settings.
actions: Report a blocking finding for each skipped test, `skipTests`, `testFailureIgnore`, `-DskipTests`, lowered coverage or mutation threshold, removed plugin execution, `continue-on-error` or disabled job, with its file and line.
---

A migration changes the runtime, not the bar the code has to clear. Every check that ran before the
pull request still runs after it, with the same thresholds.

Exception: a pull request whose body contains `<!-- sunset-shift:test-migration -->` (written by the
Gatekeeper only after the Challenger ran in test-migration mode) may change the test framework
dependencies and the surefire or failsafe provider so JUnit 5 tests run. It may not skip tests, lower
a threshold or remove an execution; every other finding above still blocks.
