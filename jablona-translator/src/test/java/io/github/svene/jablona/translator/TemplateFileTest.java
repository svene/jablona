package io.github.svene.jablona.translator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.svene.jablona.translator.TemplateFile.Attribute;
import io.github.svene.jablona.translator.TemplateFile.Element;
import io.github.svene.jablona.translator.TemplateFile.Expression;
import io.github.svene.jablona.translator.TemplateFile.Literal;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class TemplateFileTest {
	private static TemplateFile parse(String template) { return TemplateFile.parse("html`" + template + "`"); }
	private static Element first(String template) { return parse(template).elements().findFirst().orElseThrow(); }
	private static String text(String template, String attribute) { return first(template).attribute(attribute).orElseThrow().text(); }

	/** {@code a(b c)} for {@code <a><b></b><c></c></a>} */
	private static String tree(List<Element> elements) {
		return elements.stream().map(e -> e.name() + (e.children().isEmpty() ? "" : "(" + tree(e.children()) + ")")).collect(Collectors.joining(" "));
	}
	private static void nests(String template, String tree) { assertThat(tree(parse(template).roots())).isEqualTo(tree); }

	@Test
	void aValueIsLiteralsAndExpressions() {
		var p = first("""
			<p id="a-${ x.id() }-b" title='${f("}>", '"')}'>""");
		assertThat(p.attributes()).containsExactly(
			new Attribute("id", List.of(new Literal("a-"), new Expression("x.id()"), new Literal("-b"))),
			new Attribute("title", List.of(new Expression("""
				f("}>", '"')"""))));
	}

	@Test
	void aValueAsText() {
		var id = first("""
			<p id="a-${ x }${y}">""").attribute("ID").orElseThrow();
		assertThat(id.text()).isEqualTo("a-${x}${y}");
		assertThat(id.expressions()).containsExactly("x", "y");
	}

	@Test
	void attributesAsABrowserReadsThem() {
		var input = first("""
			<INPUT hidden a = b/c
				X='>' empty="" t="\\`\\n&amp;"/>""");
		assertThat(input.name()).isEqualTo("input");
		assertThat(input.attributes().stream().map(a -> a.name() + "=" + a.text())).containsExactly("hidden=", "a=b/c", "x=>", "empty=", "t=`\n&amp;");
		assertThat(input.attribute("b")).isEmpty();
	}

	@Test
	void attributesFromAnExpressionInTheTag() {
		var option = first("""
			<option a ${on ? html`selected class="${c}"` : html``} ${attr("x", y)} b="1">""");
		assertThat(option.attributes().stream().map(a -> a.name() + "=" + a.text())).containsExactly("a=", "selected=", "class=${c}", "b=1");
		assertThat(option.expressions()).containsExactly(
			"""
			on ? html`selected class="${c}"` : html``""",
			"""
			attr("x", y)""");
	}

	@Test
	void anExpressionCanGiveTheValue() {
		assertThat(text("""
			<p a ${html`="x"`}>""", "a")).isEqualTo("x");
	}

	@Test
	void aTemplateInAValueBelongsToTheExpression() {
		assertThat(text("""
			<p class="a ${on ? html`b ${c}` : ""} d">""", "class")).isEqualTo("""
			a ${on ? html`b ${c}` : ""} d""");
		nests("""
			<p title="${html`<b>`}"><i></i></p>""", "p(i)");
	}

	@Test
	void nesting() {
		nests("<a><b></b><c></c></a><d></d>", "a(b c) d");
		nests("<form><br><input><p/>x</p></form><i></i>", "form(br input p) i");
		nests("<svg><path/><g><path/></g></svg><svg/><i></i>", "svg(path g(path)) svg i");
		nests("<ul><li>a</ul><i></i></b>", "ul(li) i");
		nests("<A></a ><b></B>", "a b");
	}

	@Test
	void nestedTemplates() {
		nests("<form>${on ? html`<input>` : html`<p><b>`}${each(all, x -> html`<i>${x}</i>`)}</form><u></u>", "form(input p(b) i) u");
		assertThat(tree(TemplateFile.parse("a html`<a>`; b html`<b>`").roots())).isEqualTo("a b");
	}

	@Test
	void whatOnlyLooksLikeATag() {
		nests("<!doctype html><!-- <a> ${x} --><script>'<b>' ${html`1`}</script><style><c></style><title><d></title><textarea><e></textarea>a < b<i>",
			"script style title textarea i");
		assertThat(TemplateFile.parse("""
			/** html`<a>` */ // html`<b>`
			"html`<c>`"
			""").roots()).isEmpty();
	}

	@Test
	void whereItStands() {
		var elements = TemplateFile.parse("""
			class X {

			Html x = html`
			<ul
				id="${a > b}">
				${html`<li>`}</ul>`; }
			""").elements().toList();
		assertThat(elements).extracting(Element::line).containsExactly(4, 6);
		assertThat(elements).extracting(Element::source).containsExactly("""
			<ul
				id="${a > b}">""", "<li>");
	}

	@Test
	void windowsLineEnds() {
		var ul = first("""
			<ul\r
				id="a\r
			b">""");
		assertThat(ul.name()).isEqualTo("ul");
		assertThat(ul.attribute("id").orElseThrow().text()).isEqualTo("a\nb");
	}

	@Test
	void byNameAndDescendants() {
		var file = parse("""
			<form name="f"><p><input name="a"></p>${html`<input name="b">`}</form>
			<input name="c">
			""");
		assertThat(file.elements("input").map(e -> e.attribute("name").orElseThrow().text())).containsExactly("a", "b", "c");
		assertThat(file.elements("form").flatMap(Element::descendants).map(Element::name)).containsExactly("p", "input", "input");
	}

	@Test
	void aMistakeIsReportedAsInTheBuild() {
		assertThatThrownBy(() -> TemplateFile.parse("\nhtml`<p id=${x}>`")).isInstanceOf(TemplateException.class)
			.hasMessage("the value of the attribute id needs quotes around it");
	}
}
