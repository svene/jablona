package io.github.svene.jablona.translator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringWriter;
import java.lang.reflect.InvocationTargetException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Attacks on every place a value can stand in: translated, compiled by javac and rendered. */
class EscapingTest {
	@TempDir Path classes;

	/** Compiles `template` as the body of a method with these parameters and helpers; null if it compiled. */
	private String compile(String template) {
		String source = """
			import static io.github.svene.jablona.Html.*;
			import io.github.svene.jablona.Html;
			import java.util.*;
			public class T {
				static Html bold(Object o) { return html`<b>${o}</b>`; }
				static Html plain(Object o) { return html`${o}`; }
				static Html attrs(Map<String, ?> all) { return each(all.entrySet(), e -> attr(e.getKey(), e.getValue())); }
				public static String t(String x, int n, boolean b) { return html`%s`.value(); }
			}
			""".replace("%s", template);
		var file = new SimpleJavaFileObject(URI.create("string:///T.java"), JavaFileObject.Kind.SOURCE) {
			@Override public CharSequence getCharContent(boolean ignore) { return Translator.translate(source); }
		};
		var messages = new StringWriter();
		var options = List.of("-d", classes.toString(), "-cp", System.getProperty("java.class.path"), "-proc:none");
		return ToolProvider.getSystemJavaCompiler().getTask(messages, null, null, options, null, List.of(file)).call() ? null : messages.toString();
	}
	private String render(String template, String x, int n, boolean b) {
		assertThat(compile(template)).isNull();
		try (var loader = new URLClassLoader(new URL[]{classes.toUri().toURL()}, getClass().getClassLoader())) {
			return (String) loader.loadClass("T").getMethod("t", String.class, int.class, boolean.class).invoke(null, x, n, b);
		} catch (InvocationTargetException e) {
			throw (RuntimeException) e.getCause();
		} catch (IOException | ReflectiveOperationException e) {
			throw new AssertionError(e);
		} finally {
			classes.resolve("T.class").toFile().delete();
		}
	}
	private String render(String template, String x) { return render(template, x, 5, true); }
	private void gives(String template, String x, String html) { assertThat(render(template, x)).isEqualTo(html); }
	private void refused(String template, String message) {
		assertThatThrownBy(() -> Translator.translate("\nhtml`" + template + "`")).isInstanceOf(TemplateException.class).hasMessageContaining(message)
			.extracting(e -> ((TemplateException) e).line()).isEqualTo(2);
	}
	private void doesNotCompile(String template) { assertThat(compile(template)).contains("T.java:8"); }
	/** `advice` is the name of the method in javac's message. */
	private void doesNotCompile(String template, String advice) { assertThat(compile(template)).contains("T.java:8", "no suitable method found for " + advice + "("); }

	// Text, quoted attributes, comments

	@Test
	void textAndQuotedAttributes() {
		gives("<p>${x}</p>", "<b>&\"'", "<p>&lt;b&gt;&amp;&quot;&#39;</p>");
		gives("<p title=\"${x}\">", "\"><script>", "<p title=\"&quot;&gt;&lt;script&gt;\">");
		gives("<p title = '${x}' class=a id=\"${n}\">", "' onclick='alert(1)", "<p title = '&#39; onclick=&#39;alert(1)' class=a id=\"5\">");
		gives("<title>a <b ${x}</title><p>${x}</p>", "</title><script>", "<title>a <b &lt;/title&gt;&lt;script&gt;</title><p>&lt;/title&gt;&lt;script&gt;</p>");
		gives("<textarea>${x}</textarea>", "</textarea><script>", "<textarea>&lt;/textarea&gt;&lt;script&gt;</textarea>");
		gives("a < b ${x} <3 ${x}", "<", "a < b &lt; <3 &lt;");
		gives("<!doctype html><!-- ${x} --><p>${x}</p>", "--><script>", "<!doctype html><!-- --&gt;&lt;script&gt; --><p>--&gt;&lt;script&gt;</p>");
	}

	@Test
	void jsonInAnAttribute() {
		gives("<input hx-vals='${x}'>", "{\"a\":\"O'Neil\"}", "<input hx-vals='{&quot;a&quot;:&quot;O&#39;Neil&quot;}'>");
	}

	@Test
	void unquotedAttributesAndNamesAreRefused() {
		refused("<p title=${x}>", "needs quotes");
		refused("<p title=a${x}>", "needs quotes");
		refused("<${x}>", "tag name");
		refused("<h${x}>", "tag name");
		refused("</${x}>", "tag name");
		refused("<p data-${x}=\"a\">", "attribute name");
		refused("<p ${x}data=\"a\">", "attribute name");
	}

	// Whole attributes

	@Test
	void wholeAttributes() {
		gives("<option value=\"a\" ${attr(\"selected\", b)}>", "", "<option value=\"a\" selected>");
		gives("<option value=\"a\" ${attr(\"selected\", !b)}>", "", "<option value=\"a\" >");
		gives("<p ${attr(\"title\", x)} ${attr(\"id\", null)}>", "\" onclick=\"alert(1)", "<p title=\"&quot; onclick=&quot;alert(1)\" >");
		gives("<input ${b ? html`checked title=\"${x}\"` : html``}>", "\"", "<input checked title=\"&quot;\">");
		gives("<input ${when(b, () -> html`onclick=\"f('${x}')\"`)}>", "')", "<input onclick=\"f('\\u0027\\u0029')\">");
		gives("<input ${attrs(new TreeMap<>(Map.of(\"max\", n, \"required\", true, \"min\", 1)))}>", "", "<input max=\"5\" min=\"1\" required>");
		gives("<input ${raw(x)}>", "checked", "<input checked>");
		doesNotCompile("<input ${b ? \"checked\" : \"\"}>");
		assertThatThrownBy(() -> render("<input ${plain(x)}>", "onclick=alert(1)")).isInstanceOf(IllegalArgumentException.class);
	}

	// URLs

	@ParameterizedTest
	@ValueSource(strings = {"javascript:alert(1)", " JaVaScRiPt:alert(1)", "\u0001javascript:alert(1)", "java\tscript:alert(1)", "java\nscript\r:alert(1)",
		"data:text/html,<script>alert(1)</script>", "vbscript:x", "js:alert(1)", "file:///etc/passwd", "javascript://%0aalert(1)"})
	void otherSchemesAreBlocked(String url) {
		String blocked = "about:invalid";
		gives("<a href=\"${x}\">", url, "<a href=\"" + blocked + "\">");
		gives("<A HREF='${x}'>", url, "<A HREF='" + blocked + "'>");
		for (String attribute : List.of("src", "action", "formaction", "xlink:href", "data", "hx-get", "hx-post", "hx-put", "hx-patch", "hx-delete", "hx-action", "data-hx-get", "hx-get:inherited")) {
			assertThat(Translator.translate("html`<x " + attribute + "=\"${x}\">`")).as(attribute).contains(".url(x)");
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"/a/b?c=d", "a", "", "#x", "?a=b:c", "https://x.org/a:b", "HTTP://x", "mailto:a@b.c", "tel:+49", "//x.org/a", "./a:b"})
	void goodUrlsAreKept(String url) { gives("<a href=\"${x}\">", url, "<a href=\"" + url + "\">"); }

	@Test
	void aSchemeInPieces() {
		gives("<a href=\"${\"java\"}${x}\">", "script:alert(1)", "<a href=\"javascript%3Aalert%281%29\">");
		gives("<a href=\"${x}:alert(1)\">", "javascript", "<a href=\"about:invalid:alert(1)\">");
		gives("<a href=\"${x}script:alert(1)\">", "java", "<a href=\"about:invalidscript:alert(1)\">");
		gives("<a href=\"${x}://x.org/${n}\">", "https", "<a href=\"https://x.org/5\">");
		gives("<a href=\"${x}${html`:alert(1)`}\">", "javascript", "<a href=\"about:invalid\">");
		gives("<a href=\"${List.of(\"java\", x)}\">", "script:alert(1)", "<a href=\"about:invalid\">");
		gives("<a href=\"${html`${x}`}\">", "javascript:alert(1)", "<a href=\"about:invalid\">");
		gives("<a href=\"${plain(x)}\">", "javascript:alert(1)", "<a href=\"about:invalid\">");
		gives("<a href=\"${x}\" title=\"${\"a:b\"}\">", "a", "<a href=\"a\" title=\"a:b\">");
		refused("<a href=\"java${x}:alert(1)\">", "scheme");
		refused("<a href=\"javascript:f('${x}')\">", "javascript:");
		refused("<a href=\" JavaScript:f(${n})\">", "javascript:");
		refused("<a hx-get=\"js:f(${n})\">", "js:");
	}

	@Test
	void laterValuesInAUrlAreEncoded() {
		gives("<a href=\"/x?id=${x}&n=${n}\">", "a&b=c d/é\"", "<a href=\"/x?id=a%26b%3Dc%20d%2F%C3%A9%22&n=5\">");
		gives("<a href=\"${\"/assets/1\"}/css/${x}\">", "a/b", "<a href=\"/assets/1/css/a%2Fb\">");
		gives("<form hx-post=\"/locations/${x}/requests\">", "4f-1", "<form hx-post=\"/locations/4f-1/requests\">");
		gives("<a href=\"${b ? html`/a?id=${x}` : html`/b`}\">", "&", "<a href=\"/a?id=%26\">");
		gives("<a href=\"/a/${raw(x)}\">", "b/c", "<a href=\"/a/b/c\">");
	}

	// JavaScript

	private static final String[] CODE_ATTACKS = {"');alert(1)//", "\");alert(1)//", "&#39;);alert(1)//", "</script><script>alert(1)</script>", "<!--<script>",
		"\\');alert(1)//", "${alert(1)}", "`+alert(1)+`", "\u2028alert(1)", "\n');alert(1)//"};

	@Test
	void aStringInJavaScriptStaysAString() {
		for (String quoted : List.of("<script>f('${x}')</script>", "<script type=\"module\">/* ' */ f(\"${x}\") // '\n</script>", "<p onclick=\"f('${x}')\">", "<p onClick='f(\"${x}\")'>",
			"<p hx-on:click=\"f('${x}')\">", "<p hx-on::after:swap=\"f('${x}')\">", "<p hx-live=\"f('${x}')\">", "<p x-on:click=\"f('${x}')\">", "<p @click=\"f('${x}')\">", "<p :class=\"f('${x}')\">",
			"<p hx-trigger=\"every 2s, E[detail.id=='${x}'] from:body\">")) {
			for (String attack : CODE_ATTACKS) {
				String html = render(quoted, attack);
				String value = html.substring(quoted.replace("\\n", "\n").indexOf("${x}"), html.length() - (quoted.length() - quoted.indexOf("${x}") - 4));
				assertThat(value).as(quoted).matches("(?:[A-Za-z0-9 _]|\\\\u[0-9a-f]{4})*");
				assertThat(unescape(value)).isEqualTo(attack);
			}
		}
		gives("<script type=\"application/json\">{\"a\":\"${x}\"}</script>", "é-'", "<script type=\"application/json\">{\"a\":\"é\\u002d\\u0027\"}</script>");
	}
	private static String unescape(String js) {
		return java.util.regex.Pattern.compile("\\\\u([0-9a-f]{4})").matcher(js)
			.replaceAll(m -> java.util.regex.Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(m.group(1), 16))));
	}

	@Test
	void outsideAStringOnlyNumbersAndBooleans() {
		gives("<script>f(${n}, ${b}, ${-n}, 1-${-n}, ${1.5}, ${(Integer) null})</script>", "", "<script>f(5, true,  -5, 1- -5, 1.5, null)</script>");
		gives("<p onclick=\"f(${n})\" hx-on:click=\"g(${b})\">", "", "<p onclick=\"f(5)\" hx-on:click=\"g(true)\">");
		gives("<script>${each(List.of(1, 2), i -> html`f('${x}', ${i});`)}</script>", "'", "<script>f('\\u0027', 1);f('\\u0027', 2);</script>");
		gives("<script>${b ? html`f('${x}')` : html``}</script>", "'", "<script>f('\\u0027')</script>");
		gives("<script>${raw(x)}</script>", "f()", "<script>f()</script>");
		doesNotCompile("<script>f(${x})</script>", "putTextInQuotes");
		doesNotCompile("<script>f(${Thread.State.NEW})</script>", "putTextInQuotes");
		doesNotCompile("<p onclick=\"f(${x})\">", "putTextInQuotes");
		doesNotCompile("<p hx-on:click=\"f(${x})\">", "putTextInQuotes");
		doesNotCompile("<p hx-trigger=\"E[detail.id==${x}]\">", "putTextInQuotes");
		doesNotCompile("<script>f(${b ? 1 : x})</script>", "putTextInQuotes");
		assertThatThrownBy(() -> render("<script>${plain(x)}</script>", "alert(1)")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void aTextTemplateInAStringIsAString() {
		gives("<script>a.innerHTML = '${bold(x)}'</script>", "'", "<script>a.innerHTML = '\\u003cb\\u003e\\u0026\\u002339\\u003b\\u003c\\u002fb\\u003e'</script>");
	}

	@Test
	void theContextEndsWithTheScript() {
		gives("<script>f('a') // it's</script><p>${x}</p><style>a{}</style>${x}", "<'", "<script>f('a') // it's</script><p>&lt;&#39;</p><style>a{}</style>&lt;&#39;");
	}

	@Test
	void refusedInJavaScript() {
		refused("<script>f(\\`${x}\\`)</script>", "template literal");
		refused("<script>// ${n}</script>", "comment");
		refused("<p onclick=\"/* ${n} */\">", "comment");
	}

	// Hyperscript, htmx, srcdoc

	@Test
	void hyperscript() {
		gives("<p _=\"on click if id == ${n} remove me\">", "", "<p _=\"on click if id == 5 remove me\">");
		gives("<p _=\"on click send ${raw(x)}(id:${n})\">", "Close", "<p _=\"on click send Close(id:5)\">");
		doesNotCompile("<p _=\"on click put '${x}' into me\">", "passNamesWithIdentifier");
		doesNotCompile("<p _=\"on click send ${Thread.State.NEW}\">", "passNamesWithIdentifier");
		doesNotCompile("<p data-script=\"on click ${x}\">", "passNamesWithIdentifier");
		doesNotCompile("<script type=\"text/hyperscript\">on click put '${x}' into me</script>", "passNamesWithIdentifier");
	}

	@Test
	void identifiers() {
		gives("<p _=\"on click send ${identifier(Thread.State.NEW)}(id:${n})\">", "", "<p _=\"on click send NEW(id:5)\">");
		gives("<p _=\"${each(List.of(\"a\", x), e -> html`on ${identifier(e)} remove me end `)}\">", "b", "<p _=\"on a remove me end on b remove me end \">");
		gives("<script>${identifier(x)}('${identifier(x)}')</script>", "f", "<script>f('f')</script>");
		gives("<p title=\"${identifier(x)}\" hx-trigger=\"${identifier(x)} from:body\">${identifier(x)}</p>", "a", "<p title=\"a\" hx-trigger=\"a from:body\">a</p>");
		gives("<a href=\"${identifier(x)}:alert(1)\">", "javascript", "<a href=\"about:invalid:alert(1)\">");
		for (String attack : List.of("a remove me", "a()", "a\"onclick=\"b", "a'", "a\n", "a.b")) {
			assertThatThrownBy(() -> render("<p _=\"on click send ${identifier(x)}\">", attack)).isInstanceOf(IllegalArgumentException.class);
		}
		assertThatThrownBy(() -> render("<p ${identifier(x)}>", "onclick")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void valuesThatHtmxRunsAreDropped() {
		for (String attribute : List.of("hx-vals", "hx-headers", "hx-confirm", "data-hx-vals", "hx-confirm:inherited")) {
			for (String attack : List.of("js:alert(1)", "javascript:alert(1)")) gives("<p " + attribute + "=\"${x}\">", attack, "<p " + attribute + "=\"\">");
			gives("<p " + attribute + "=\"${\"j\"}${x}\">", "s:alert(1)", "<p " + attribute + "=\"\">");
		}
		gives("<p hx-confirm=\"${x}\">", "Delete a:b?", "<p hx-confirm=\"Delete a:b?\">");
		gives("<p hx-confirm=\"Delete ${x}?\">", "js:", "<p hx-confirm=\"Delete js:?\">");
		gives("<p hx-trigger=\"${x} from:body, ${\"B\"} from:body\">", "A", "<p hx-trigger=\"A from:body, B from:body\">");
		gives("<p hx-trigger=\"${x}\">", "click[alert(1)]", "<p hx-trigger=\"\">");
		gives("<p hx-trigger=\"${\"E\"}[detail.id == ${n}] from:'closest tr'\">", "", "<p hx-trigger=\"E[detail.id == 5] from:'closest tr'\">");
		refused("<p hx-vals=\"js:{a: ${n}}\">", "js:");
	}

	@Test void srcdocIsRefused() { refused("<iframe srcdoc=\"${x}\">", "srcdoc"); }

	// CSS

	@Test
	void css() {
		gives("<p style=\"width: ${n}px; color: ${x}\">", "#ff0", "<p style=\"width: 5px; color: #ff0\">");
		gives("<p style=\"color: ${x}\">", "red;a:url(//e)", "<p style=\"color: red\\3b a\\3a url\\28 \\2f \\2f e\\29 \">");
		gives("<style>p{color:${x}}</style>${x}", "</style>}", "<style>p{color:\\3c \\2f style\\3e \\7d }</style>&lt;/style&gt;}");
		gives("<p style=\"color: ${raw(x)}\">", "rgb(1,2,3)", "<p style=\"color: rgb(1,2,3)\">");
	}

	// Nested templates

	@Test
	void nestedTemplatesInAttributes() {
		gives("<p title=\"${bold(x)}\">", "\"", "<p title=\"&lt;b&gt;&amp;quot;&lt;/b&gt;\">");
		gives("<p class=\"a${b ? html` b-${x}` : html``}\">", "\"", "<p class=\"a b-&quot;\">");
		gives("<ul>${each(List.of(1, 2), i -> html`<li title=\"${x}\">${i}`)}</ul>", "\"", "<ul><li title=\"&quot;\">1<li title=\"&quot;\">2</ul>");
		gives("<p title=\"${raw(x)}\">", "a &amp; b", "<p title=\"a &amp; b\">");
	}

	@Test
	void aTemplateEndsWhereItStarts() {
		refused("<p title=\"", "ends inside the attribute title");
		refused("<p", "ends inside a tag");
		refused("<script>", "ends inside <script>");
		refused("<!-- a", "ends inside a comment");
		refused("<p title=\"${html`\" onclick=\"`}\">", "ends");
		refused("<script>${html`f('`}</script>", "ends");
		refused("<input ${html`title=`}>", "ends");
	}
}
