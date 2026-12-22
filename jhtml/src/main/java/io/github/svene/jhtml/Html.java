package io.github.svene.jhtml;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.BaseStream;

/**
 * Finished, already escaped HTML: what a template yields. Values follow the rules of Hono's html helper: text is
 * escaped, Html is inserted as it is, null and booleans give nothing, collections, streams and arrays give each element.
 */
public record Html(String value) {
	private static final Html EMPTY = new Html("");

	/** Trusted markup, inserted unescaped. */
	public static Html raw(String trusted) { return new Html(trusted); }
	/** `template` for each item, one after the other. */
	public static <T> Html each(Iterable<T> items, Function<? super T, Html> template) {
		var html = begin();
		for (T item : items) html.val(template.apply(item));
		return html.end();
	}

	/** `template` if there is a value, else nothing. */
	public static <T> Html ifPresent(T value, Function<? super T, Html> template) {
		return value == null ? EMPTY : template.apply(value);
	}

	/** `template` if the condition holds, else nothing. */
	public static Html when(boolean condition, Supplier<Html> template) {
		return condition ? template.get() : EMPTY;
	}

	/** Only called by translated templates. */
	public static Builder begin() { return new Builder(); }
	@Override public String toString() { return value; }

	public static final class Builder {
		private final StringBuilder out = new StringBuilder(256);
		public Builder lit(String s) { out.append(s); return this; }
		public Builder val(Object v) {
			switch (v) {
				case null -> { }
				case Boolean _ -> { }
				case Html h -> out.append(h.value);
				case Iterable<?> many -> many.forEach(this::val);
				case BaseStream<?, ?> many -> many.iterator().forEachRemaining(this::val);
				case Object[] many -> { for (var one : many) val(one); }
				case Optional<?> o -> o.ifPresent(this::val);
				default -> escape(v.toString());
			}
			return this;
		}
		public Html end() { return new Html(out.toString()); }
		private void escape(String s) {
			for (int i = 0; i < s.length(); i++) {
				char c = s.charAt(i);
				switch (c) {
					case '&' -> out.append("&amp;");
					case '<' -> out.append("&lt;");
					case '>' -> out.append("&gt;");
					case '"' -> out.append("&quot;");
					case '\'' -> out.append("&#39;");
					default -> out.append(c);
				}
			}
		}
	}
}
