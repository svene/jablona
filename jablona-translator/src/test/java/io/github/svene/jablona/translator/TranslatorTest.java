package io.github.svene.jablona.translator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** What the generated code does is tested in hono-comparison; here: what is copied, and what is refused. */
class TranslatorTest {
	private static final String BEGIN = "io.github.svene.jablona.Html.begin()";

	private static void same(String java) { assertThat(Translator.translate(java)).isEqualTo(java); }
	private static void translates(String template, String java) { assertThat(Translator.translate(template)).isEqualTo(BEGIN + java + ".end()"); }
	private static void fails(String template, int line, String message) {
		assertThatThrownBy(() -> Translator.translate(template)).isInstanceOf(TemplateException.class).hasMessage(message)
			.extracting(e -> ((TemplateException) e).line()).isEqualTo(line);
	}

	@Test
	void javaIsCopied() {
		same("class X { String s = \"html`a`\"; char c = '`'; /* ` */ int i; // `\n}");
		same("String s = \"\"\"\n html`${` \\\"\"\" ` \"\"\";");
		same("String s = \"\\\"`\"; char c = '\\'';");
	}

	@Test void valuesStayInPlace() { translates("html`<p>${a.b()}</p>`", ".lit(\"<p>\").val(a.b()).lit(\"</p>\")"); }
	@Test void nested() { translates("html`${x ? html`<i>` : \"}\"}`", ".val(x ? " + BEGIN + ".lit(\"<i>\").end() : \"}\")"); }
	@Test void bracesInJava() { translates("html`${f(i -> { return '}'; }) /* } */}`", ".val(f(i -> { return '}'; }) /* } */)"); }
	@Test void lineCommentInJava() { translates("html`${a // }\n}`", ".val(a // }\n)"); }
	@Test void dollarAndBracesAreText() { translates("html`$a {b} $`", ".lit(\"$a {b} $\")"); }
	@Test void escapes() { translates("html`\\`\\${a}\\\\\\n\\t\"`", ".lit(\"`${a}\\\\\\n\\t\\\"\")"); }
	@Test void aNameEndingInHtmlIsNoTemplate() { fails("xhtml`a`", 1, "backtick without html"); }

	@Test
	void linesStayTheSame() {
		String template = "a\nhtml`\n<p>\n${b}\n${html`\n${c}`}\n`;\nd";
		var java = Translator.translate(template).split("\n");
		var source = template.split("\n");
		assertThat(java).hasSameSizeAs(source);
		assertThat(java[3]).contains("val(b)");
		assertThat(java[5]).contains("val(c)");
		assertThat(java[7]).isEqualTo("d");
	}

	@Test
	void aLongLiteralIsSplit() {
		assertThat(Translator.translate("html`" + "🎯".repeat(20_000) + "`").split("\\.lit\\(")).hasSize(4);
	}

	@Test
	void whatIsNotClosedIsReportedWhereItOpens() {
		fails("a\nhtml`<p>\n", 2, "html` is never closed");
		fails("a\nhtml`<p>${b</p>\n`", 2, "${ is never closed");
		fails("a\n\"b", 2, "unclosed \"");
		fails("a\nhtml`\n${ }`", 3, "${} is empty");
		fails("html`\\d`", 1, "unknown escape \\d");
	}
}
