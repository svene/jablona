package io.github.svene.jhtml;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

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
}
