# Java 17 migration review

- The pull request reaches class version 61 (`maven.compiler.release` or `source`/`target` 17).
- No test file is changed, deleted, disabled or weakened.
- No `rewrite-maven-plugin` in any POM: the codemod runs from the command line only.
- A new `--add-opens` names one package and has a comment naming the library that needs it. It sits in
  the Surefire `argLine`. An application that cannot leave Spring 5.0 or older also needs it as
  `Add-Opens` in the manifest of its jar and as `jvmArguments` of `spring-boot-maven-plugin`; one
  without the other leaves a way to start it that fails. Flag one used for the module's own code.
- Spring Cloud Hoxton does not go past Spring Boot 2.3, and the Spring 5.2 that Boot 2.3 manages
  cannot read Java 17 classes. For such a project `spring-framework.version` 5.3.x on Boot 2.3.12 with
  Hoxton.SR12 and `spring-boot-maven-plugin` 2.5.15 is a deliberate choice, though Spring does not
  support that pair. Say so as a suggestion that names what a person should start and try. Ask for
  changes when you can name a class or method that is missing, or a part of Boot 2.3 that fails.
- Replacements for removed modules (JAXB, JAX-WS, activation, annotations) use the `jakarta`
  artifacts in the 2.x or 1.x lines that keep the `javax` packages, unless the module moved to
  Jakarta EE 9.
- No new use of `SecurityManager`, `Pack200`, `sun.misc` or Nashorn.
- No `-Djava.locale.providers` change without a note on why.
