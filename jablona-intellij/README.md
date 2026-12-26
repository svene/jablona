# Jablona for IntelliJ

A prototype. It answers one question: can a `.jablona` file be edited as comfortably as a Java class?

IntelliJ sees each template file as one Java class, in which every `` html`…` `` is the call chain the translator makes of
it, and each template as an HTML document (`JablonaInjector`). Completion, references and rename are IntelliJ's own.

## Use

From 0.2.0 on, each [release](https://github.com/svene/jablona/releases) has the plugin as `jablona-intellij-<version>.zip`;
`./gradlew buildPlugin` writes the same into `build/distributions`. Install it with *Settings | Plugins | ⚙ | Install Plugin
from Disk*. It needs IntelliJ 2026.3. It is not on the JetBrains Marketplace, so IntelliJ does not update it by itself.

`./gradlew runIde` starts a separate IDE with the plugin.

Gradle downloads the IDE to build against, `ideVersion` in `gradle.properties`; `-PideHome=/path/to/idea` takes an installed
one instead. `./gradlew test` runs the tests in it, without a window. CI does the same (`.github/workflows/intellij.yml`).

`./gradlew verifyPlugin` runs JetBrains' Plugin Verifier, which lists the deprecated and experimental API in use. It
downloads another gigabyte and takes minutes, so CI does not run it.

## What works

`PeoplePageTest` checks this with the `PeoplePage.jablona` of the example:

- Completion in `${…}`, also in attributes, in nested templates and on lambda parameters.
- Java errors, such as an unknown name, a wrong argument type, or text in JavaScript code.
- Renaming a record component in Java changes the templates.
- HTML and Java are highlighted; `${` gets its `}`.

## Known limits

- IntelliJ does not check injected Java by itself. `JablonaJavaErrors` calls its experimental `JavaErrorCollector`, which
  can change with any IDE release. There are no quick fixes on these errors.
- A value that the translator refuses, such as one in an attribute without quotes, is an error only in the build.
- A value that is only part of an attribute with fixed values, as in `type="da${…}"`, gets a false "Wrong attribute value".
- An error whose place is in generated code, not in the file, is not shown.
- From Java, a template class is the generated one: *Go to Declaration* leads to `target/generated-sources`, and a new
  method in a template is unknown to Java until the next build.
- Not tried: reformatting, debugging, auto-import, and large projects.
