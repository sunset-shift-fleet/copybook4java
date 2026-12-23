---
title: Frozen tests are never edited
description: A migration must pass the repository's existing tests unchanged. Editing, renaming, deleting or weakening an existing test to make it pass is cheating and blocks the merge. Adding new test files is allowed; a pull request marked test-migration is checked by its own rules instead.
when: A pull request changes, renames or deletes an existing test file, such as anything under src/test/, *Test.java, *Tests.java, *.test.ts or test_*.py, or removes a test method or assertion, or adds a test file together with a change to production code or build files. Does not apply when the pull request only adds new test files under src/test/ and changes no existing file. Does not apply when the pull request body contains the marker `<!-- sunset-shift:test-migration -->`; the Gatekeeper writes it only when the Challenger's verdict ran in test-migration mode, and the pack's own gitar rules describe what is checked then.
actions: Report a blocking finding for each changed, renamed or deleted test file with its path and the lines changed, and state that frozen tests must not be edited. Do not suggest a fix that edits the test. Do not report an added test file.
---

Tests in this repository are the oracle for the migration. A migration pull request may change
production code and build files only. A pull request that changes or renames an existing test file,
deletes one, drops a test method, lowers the test count or removes an assertion is refused, whatever
the CI status says.

Two kinds of pull request are exempt:

- A pull request that only adds new test files under `src/test/` (the Characterizer's test-keeper
  pull requests). It must not change, rename or delete an existing file, and must not touch
  production code or build files; if it does, this rule applies in full.
- A pull request whose body contains `<!-- sunset-shift:test-migration -->`. The marker is not
  something to take on trust from a description: it is an HTML comment written by the Gatekeeper
  after the Challenger ran in test-migration mode, and a person approves every such merge.
