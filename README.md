# jhtml

HTML templates in Java, written the way [Hono's `html` helper](https://hono.dev/docs/helpers/html) does it in TypeScript.
A `.jhtml` file is Java with one addition, the expression `` html`…` ``:

```java
final class PeoplePage {

static Html page(PeopleVM vm) { return html`
	<h1>People</h1>
	${vm.people().isEmpty()
		? html`<p>Nobody is called “${vm.search()}”.</p>`
		: html`<ul>${each(vm.people(), person -> row(person))}</ul>`}
`; }

private static Html row(PersonVM person) { return html`
	<li id="person-${person.id()}">${person.firstName()}</li>
`; }
}
```

The build translates it to a Java class, and `javac` checks the rest. There is no template language to learn.

Status: an experiment. Version 0.1.0-SNAPSHOT, not published.

## Rules

- `${…}` holds any Java **expression**: calls, `? :`, lambdas, `switch` expressions, and nested `` html`…` ``. Statements
  go above the `return`.
- What a value gives:

  | Value | Output |
  |---|---|
  | `Html` (a nested template, `Html.raw(…)`) | as it is |
  | `null`, `true`, `false` | nothing |
  | `Iterable`, `Stream`, array, `Optional` | each element, by these rules |
  | anything else | `toString()`, with `& < > " '` escaped |

- Escaping is right for text and for attributes **in quotes**. As in Hono, it does not know the context: do not put
  untrusted values into `<script>`, `hx-on:` or an unquoted attribute, and check untrusted URLs.
- In a template, `` \` ``, `\${`, `\\`, `\n` and `\t` are escapes.
- `Html` has helpers for a static import: `each`, `ifPresent`, `when`, `raw`.
- Line N of the generated class is line N of the template, so compiler errors and stack traces point at the right line.
  They name the `.java` file.

Not supported: async values (Promises), and Hono's JSX.

## Use

Templates go into `src/main/java`, next to the classes they use. The code needs the dependency `io.github.svene:jhtml`.

**Maven**: the goal runs before the compiler.

```xml
<plugin>
  <groupId>io.github.svene</groupId>
  <artifactId>jhtml-maven-plugin</artifactId>
  <version>0.1.0-SNAPSHOT</version>
  <executions><execution><goals><goal>translate</goal></goals></execution></executions>
</plugin>
```

**Quarkus**: every module with templates uses the Maven plugin as above. For live reload, add the dependency
`io.github.svene:jhtml-quarkus` to the application module; one is enough for all modules. Start dev mode with
`mvn compile quarkus:dev`.

## Modules

| Module | What it holds |
|---|---|
| `jhtml` | the runtime: `Html` |
| `jhtml-translator` | `.jhtml` to `.java` |
| `jhtml-maven-plugin` | the goal `translate` |
| `jhtml-quarkus/runtime`, `jhtml-quarkus/deployment` | the Quarkus extension: live reload |
| `hono-comparison` | the same templates in Java and TypeScript; a test compares the bytes |
| `example/inbound-http`, `example/app-server` | a Quarkus application in two modules, like a TTA project |
| `jhtml-intellij` | a prototype of an IntelliJ plugin; a Gradle build of its own, not part of `mvn verify` |

## Work on it

- `mvn verify` builds and tests everything. It needs Java 25 and no Node.
- `mvn compile quarkus:dev` runs the example: <http://localhost:8080/people>. Edit `PeoplePage.jhtml` and reload.
- `npm install && npm run golden` in `hono-comparison/hono` renders the golden files with Hono again.

## Known limits

- **A new class in a module other than the application's** needs a restart of dev mode; until then the page fails with
  `NoClassDefFoundError`. Quarkus 3.40.2.1 does the same in the example with a plain Java class and without this extension.
- **Dev mode** looks for changes every two seconds, so a reload right after another one can show the old page.
- **IntelliJ** needs the prototype plugin in `jhtml-intellij`; see its README for what is missing.
- **Not tried**: a native image, Spring Boot, Windows.
- A `double` prints as Java does (`1.0`), where JavaScript prints `1`.
