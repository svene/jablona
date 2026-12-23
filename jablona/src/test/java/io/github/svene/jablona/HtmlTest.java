package io.github.svene.jablona;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HtmlTest {
	private static String val(Object value) { return Html.begin().val(value).end().value(); }

	@Test void textIsEscaped() { assertThat(val("<a b='c' d=\"e\">&")).isEqualTo("&lt;a b=&#39;c&#39; d=&quot;e&quot;&gt;&amp;"); }
	@Test void anyOtherObjectIsEscapedToo() { assertThat(val(new StringBuilder("<b>"))).isEqualTo("&lt;b&gt;"); }
	@Test void htmlIsInsertedAsItIs() { assertThat(val(Html.raw("<b>"))).isEqualTo("<b>"); }
	@Test void nullAndBooleansGiveNothing() { assertThat(val(null) + val(true) + val(false)).isEmpty(); }
	@Test void numbers() { assertThat(val(42) + val(0)).isEqualTo("420"); }

	@Test
	void manyValues() {
		assertThat(val(List.of("<", Html.raw("<"), List.of(1, 2)))).isEqualTo("&lt;<12");
		assertThat(val(Stream.of(1, 2)) + val(new Object[]{3, null}) + val(Optional.of(4)) + val(Optional.empty())).isEqualTo("1234");
	}

	@Test
	void helpers() {
		assertThat(Html.each(List.of(1, 2), i -> Html.raw("<" + i + ">")).value()).isEqualTo("<1><2>");
		assertThat(Html.ifPresent("x", Html::raw).value() + Html.ifPresent((String) null, Html::raw).value()).isEqualTo("x");
		assertThat(Html.when(true, () -> Html.raw("y")).value() + Html.when(false, () -> Html.raw("n")).value()).isEqualTo("y");
	}

	@Test
	void attr() {
		assertThat(Html.attr("title", "a \"b\"").value()).isEqualTo("title=\"a &quot;b&quot;\"");
		assertThat(Html.attr("required", true).value() + Html.attr("required", false).value() + Html.attr("max", null).value()).isEqualTo("required");
		assertThat(Html.attr("max", 5).value() + Html.attr("data-x", "").value()).isEqualTo("max=\"5\"data-x=\"\"");
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "a b", "a=\"b\"", "a>", "_", "onclick", "ONCLICK", "hx-on:click", "hx-live", "x-data", "style", "href", "src", "srcdoc", "hx-get", "data-hx-get", "hx-vals", "hx-trigger", "data-script"})
	void attrRefusesNamesWithRulesOfTheirOwn(String name) {
		assertThatThrownBy(() -> Html.attr(name, "x")).isInstanceOf(IllegalArgumentException.class);
	}

	private enum Event { Row_CloseCmd, WITH_TEXT { @Override public String toString() { return "x remove me"; } }, Größe }

	@Test
	void identifier() {
		assertThat(Html.identifier(Event.Row_CloseCmd)).isEqualTo(new Html("Row_CloseCmd", Html.Kind.JS));
		assertThat(Html.identifier("$a1").value() + Html.identifier("_").value()).isEqualTo("$a1_");
		assertThat(val(Html.identifier(Event.Row_CloseCmd))).isEqualTo("Row_CloseCmd");
		for (Object bad : new Object[]{Event.WITH_TEXT, Event.Größe, "", "1a", "a b", "a.b", "a:b", "a-b", "a()", "a\n", "a\"", null, 5}) {
			assertThatThrownBy(() -> Html.identifier(bad)).as("%s", bad).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("not an identifier: " + bad);
		}
	}

	@Test
	void helpersKeepThePlaceATemplateWasMadeFor() {
		assertThat(Html.each(List.of("a", "b"), name -> Html.attr(name, true))).isEqualTo(new Html("a b", Html.Kind.TAG));
		assertThat(Html.each(List.of(), _ -> Html.raw("")).kind()).isEqualTo(Html.Kind.RAW);
		assertThatThrownBy(() -> Html.each(List.of(true, false), b -> b ? Html.attr("a", true) : Html.begin().lit("b").end())).isInstanceOf(IllegalArgumentException.class);
	}
}
