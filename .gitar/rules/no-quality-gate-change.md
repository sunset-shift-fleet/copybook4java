---
title: The quality gate is never changed
description: The SonarQube quality gate and its configuration stay as they are.
when: A pull request changes sonar-project.properties, sonar.* build properties, exclusions, coverage exclusions or the quality gate a project uses.
actions: Report a blocking finding for each change that widens exclusions, removes sources from analysis, changes the quality gate or lowers a condition, with its file and line.
---

The new-code gate is how the crew proves a migration adds no new problems. A pull request that
changes what the gate sees, or the gate itself, cannot be accepted.
