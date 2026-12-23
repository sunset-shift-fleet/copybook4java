# Java 17 migration review

- The pull request reaches class version 61 (`maven.compiler.release` or `source`/`target` 17).
- No test file is changed, deleted, disabled or weakened.
- No `rewrite-maven-plugin` in any POM: the codemod runs from the command line only.
- A new `--add-opens` names one package, sits in the Surefire `argLine` only, and has a comment
  naming the library that needs it. Flag one used for the module's own code.
- Replacements for removed modules (JAXB, JAX-WS, activation, annotations) use the `jakarta`
  artifacts in the 2.x or 1.x lines that keep the `javax` packages, unless the module moved to
  Jakarta EE 9.
- No new use of `SecurityManager`, `Pack200`, `sun.misc` or Nashorn.
- No `-Djava.locale.providers` change without a note on why.
