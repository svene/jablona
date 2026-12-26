# Jablona

**HTML templates with Java inside**, written the way [Hono's `html` helper](https://hono.dev/docs/helpers/html) does it in TypeScript.
A `.jablona` file is Java with one addition, the expression `` html`…` ``:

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

The name is J for Java plus *šablona*, Czech for template.

Status: an experiment. Version 0.1.0 is on Maven Central (`io.github.svene`); the API may still change. It needs Java 25. License: [Apache 2.0](LICENSE).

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

- That is for text and ordinary attributes in quotes. In other places a value is escaped for that place, or refused:
  see [Escaping](#escaping).
- In a template, `` \` ``, `\${`, `\\`, `\n` and `\t` are escapes.
- `Html` has helpers for a static import: `each`, `ifPresent`, `when`, `attr`, `identifier`, `raw`.
- Line N of the generated class is line N of the template, so compiler errors and stack traces point at the right line.
  They name the `.java` file, which javac offers no way to change. In a Maven build, the plugin therefore repeats each
  compile error with the template: `[ERROR] …/src/main/java/example/people/PeoplePage.jablona:24: cannot find symbol`.
  Quarkus dev mode compiles without Maven, so an error after a reload names only the `.java` file.

Not supported: async values (Promises), and Hono's JSX.

## Escaping

The translator knows where in the HTML each `${…}` stands. This is stricter than Hono, which escapes everything as text.

| Place | A value |
|---|---|
| Text, attribute in quotes, HTML comment | is HTML-escaped |
| Inside a tag: `<option ${attr("selected", isSelected)}>` | has to be `attr(name, value)` or a template: `` ${on ? html`checked` : html``} `` |
| Start of a URL: `href`, `src`, `action`, `formaction`, `data`, `xlink:href`, `hx-get`, `hx-post`, … | may be relative, `http(s)`, `mailto` or `tel`, else it becomes `about:invalid` |
| Later in a URL: `/x?id=${id}` | is percent-encoded, also `/` and `:`; do not encode it yourself |
| JavaScript, in a string in quotes: `<script>`, `on…`, `hx-on…`, `hx-live`, Alpine's `x-…`, `@…`, `:…`, a `[filter]` in `hx-trigger` | stays that string: `f('${name}')` |
| JavaScript, outside a string | has to be a number, a boolean or an `identifier(…)`: `f(${id})`. Text does not compile. |
| Hyperscript: `_`, `script`, `data-script` | has to be a number, a boolean or an `identifier(…)`: `send ${identifier(EventName.Close)}(id:${id})` |
| CSS: `<style>`, `style` | is CSS-escaped, so it stays one value. Functions such as `rgb(…)` need `raw`. |
| `hx-vals`, `hx-headers`, `hx-confirm` | is dropped if it starts with `js:` or `javascript:`, which htmx would run |
| `hx-trigger`, outside a filter | is dropped if it contains `[` |

The build fails, naming the line, for a value in an attribute without quotes, a tag or attribute name, a JavaScript
comment or template literal, `srcdoc`, or after a literal `javascript:`. It also fails for a template that does not end
in the place where it starts, such as `` html`<p title="` ``.

A template written directly in a `${…}` is escaped for the place it stands in. One from a method or a variable is
escaped as text; in an attribute, a JavaScript string or CSS its markup then is a string like any other, and inside a tag
or in code it throws an `IllegalArgumentException`.

`identifier(…)` takes an enum constant or a string and throws an `IllegalArgumentException` unless its `toString()` is a
plain name: ASCII letters, digits, `_` and `$`. A user who can choose the string can still choose which name it is.

For text in code, javac's message names what to do: `no suitable method found for putTextInQuotes(String)` in JavaScript,
`… for passNamesWithIdentifier(String)` in hyperscript.

`raw(…)` is inserted as it is **everywhere**. Never pass it anything a user can influence.

Not covered:

- An address on another host, for example in `<script src="${…}">`.
- `..` as a value in a URL path.
- Code that passes its strings on to `eval`, `innerHTML` or `location`.
- Attributes that set another one, such as `<animate attributeName="href" to="${…}">` in SVG.

## Use

Templates go into `src/main/java`, next to the classes they use. The code needs the dependency `io.github.svene:jablona`.

**Maven**: the goal runs before the compiler.

```xml
<plugin>
  <groupId>io.github.svene</groupId>
  <artifactId>jablona-maven-plugin</artifactId>
  <version>0.1.0</version>
  <executions><execution><goals><goal>translate</goal></goals></execution></executions>
</plugin>
```

**Quarkus**: every module with templates uses the Maven plugin as above. For live reload, add the dependency
`io.github.svene:jablona-quarkus` to the application module; one is enough for all modules. Start dev mode with
`mvn compile quarkus:dev`.

With that dependency a resource method can return `Html`, also in a `Uni`, a `RestResponse` or a `Response`. It is sent as
a `String` would be, in UTF-8. This needs Quarkus REST (`quarkus-rest`).

```java
@GET
@Produces(MediaType.TEXT_HTML)
public Html people() { return PeoplePage.page(…); }
```

A **native image** needs no configuration.

## Test templates

`TemplateFile` gives a test the elements in a `.jablona` file, so that it can check a project's conventions without
regular expressions. It is in `io.github.svene:jablona-translator`, a dependency with `<scope>test</scope>`.

```java
// Every form that posts has a field "name"
TemplateFile.parse(Files.readString(path)).elements("form")
	.filter(form -> form.attribute("hx-post").isPresent())
	.forEach(form -> assertThat(form.descendants().flatMap(e -> e.attribute("name").stream()).map(Attribute::text))
		.as(path + ":" + form.line() + " " + form.source())
		.contains("name"));
```

- An attribute's `value()` is a list of `Literal` and `Expression` (the Java in a `${…}`); `text()` is both as one string.
- It reads the source, not a rendered page: both branches of a `? :` are there, and what another method returns is not.
- An expression in a tag, such as `${attr("selected", isSelected)}`, is in the element's `expressions()`, not in its
  `attributes()`.
- Comments, in HTML and in Java, are left out. The Java outside `html` templates and the text between tags are not available.

## Modules

| Module | What it holds |
|---|---|
| `jablona` | the runtime: `Html` |
| `jablona-translator` | `.jablona` to `.java`; `TemplateFile` for tests |
| `jablona-maven-plugin` | the goal `translate` |
| `jablona-quarkus/runtime`, `jablona-quarkus/deployment` | the Quarkus extension: live reload, `Html` as a response |
| `hono-comparison` | the same templates in Java and TypeScript; a test compares the bytes |
| `example/inbound-http`, `example/app-server` | a Quarkus application in two modules, like a TTA project |
| `jablona-intellij` | a prototype of an IntelliJ plugin; a Gradle build of its own, not part of `mvn verify`, with its own CI workflow |

## Work on it

- `mvn verify` builds and tests everything. It needs Java 25 and no Node.
- `mvn compile quarkus:dev` runs the example: <http://localhost:8080/people>. Edit `PeoplePage.jablona` and reload.
- `npm install && npm run golden` in `hono-comparison/hono` renders the golden files with Hono again.

A release: see [RELEASING.md](RELEASING.md).

## Known limits

- **A new class in a module other than the application's** needs a restart of dev mode; until then the page fails with
  `NoClassDefFoundError`. Quarkus 3.40.2.1 does the same in the example with a plain Java class and without this extension.
- **Dev mode** looks for changes every two seconds, so a reload right after another one can show the old page.
- **IntelliJ** needs the prototype plugin in `jablona-intellij`; see its README for how to install it and what is missing.
- **Not tried**: Spring Boot, Windows.
- A `double` prints as Java does (`1.0`), where JavaScript prints `1`.
