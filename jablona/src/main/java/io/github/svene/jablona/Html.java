package io.github.svene.jablona;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.BaseStream;

/**
 * Finished, already escaped HTML: what a template yields. In text, values follow the rules of Hono's html helper: text
 * is escaped, Html is inserted as it is, null and booleans give nothing, collections, streams and arrays give each
 * element. Elsewhere the translator chooses the method of the Builder that escapes for that place.
 *
 * @param kind the place it was escaped for; anywhere else it is a string like any other
 */
public record Html(String value, Kind kind) {
	public enum Kind { TEXT, ATTRIBUTE, TAG, URL, GUARDED, TRIGGER, JS, JS_STRING, CSS, RAW }

	private static final Html EMPTY = raw("");
	private static final Pattern ATTRIBUTE_NAME = Pattern.compile("[a-zA-Z][a-zA-Z0-9_.:-]*");
	private static final Pattern IDENTIFIER = Pattern.compile("[a-zA-Z_$][a-zA-Z0-9_$]*");

	/** Trusted markup. */
	public Html(String trusted) { this(trusted, Kind.RAW); }

	/** Trusted markup or code, inserted unescaped wherever it stands. */
	public static Html raw(String trusted) { return new Html(trusted); }

	/**
	 * A whole attribute inside a tag: {@code <option ${attr("selected", isSelected)}>}. true gives the name alone, null and
	 * false give nothing.
	 *
	 * @throws IllegalArgumentException for a name that needs more than HTML escaping, such as {@code href} or {@code onclick}:
	 *     write that attribute in the template
	 */
	public static Html attr(String name, Object value) {
		if (!ATTRIBUTE_NAME.matcher(name).matches()) throw new IllegalArgumentException("not an attribute name: " + name);
		if (AttributeRule.of(name) != AttributeRule.PLAIN) throw new IllegalArgumentException("write the attribute " + name + " in the template, where its value can be checked");
		if (value == null || Boolean.FALSE.equals(value)) return EMPTY;
		var html = begin(Kind.TAG).lit(name);
		return (Boolean.TRUE.equals(value) ? html : html.lit("=\"").attribute(value).lit("\"")).end();
	}

	/**
	 * A name as code, in JavaScript or hyperscript: {@code send ${identifier(EventName.Close)}(id:${id})}. Takes an enum constant
	 * or a string of ASCII letters, digits, {@code _} and {@code $}, so it cannot bring other code. Which name it is remains up to the
	 * caller.
	 *
	 * @throws IllegalArgumentException if toString() gives anything else
	 */
	public static Html identifier(Object name) {
		String code = name == null ? "" : name.toString();
		if (!IDENTIFIER.matcher(code).matches()) throw new IllegalArgumentException("not an identifier: " + name);
		return new Html(code, Kind.JS);
	}

	/** {@code template} for each item, one after the other. */
	public static <T> Html each(Iterable<T> items, Function<? super T, Html> template) {
		var html = begin(Kind.RAW);
		for (T item : items) html.join(template.apply(item));
		return html.end();
	}

	/** {@code template} if there is a value, else nothing. */
	public static <T> Html ifPresent(T value, Function<? super T, Html> template) {
		return value == null ? EMPTY : template.apply(value);
	}

	/** {@code template} if the condition holds, else nothing. */
	public static Html when(boolean condition, Supplier<Html> template) {
		return condition ? template.get() : EMPTY;
	}

	/** Only called by translated templates. */
	public static Builder begin() { return begin(Kind.TEXT); }
	/** Only called by translated templates: one that stands in a place of this kind. */
	public static Builder begin(Kind kind) { return new Builder(kind); }
	@Override public String toString() { return value; }

	private boolean fits(Kind place) { return place == Kind.TEXT || kind == place || kind == Kind.RAW || value.isEmpty(); }

	/** One method for each kind of place. Which one is right is decided by the translator. */
	public static final class Builder {
		private static final Set<String> SAFE_SCHEMES = Set.of("http", "https", "mailto", "tel");
		private static final Set<String> HTMX_CODE = Set.of("js", "javascript");

		private final StringBuilder out = new StringBuilder(256);
		private Kind kind;
		/** Where the URL or guarded value starts whose scheme is still open, else -1. */
		private int start = -1;
		private boolean guarded;

		private Builder(Kind kind) { this.kind = kind; }

		public Builder lit(String s) {
			int from = out.length();
			out.append(s);
			checkScheme(from);
			return this;
		}

		/** In text. */
		public Builder val(Object v) { write(v, Kind.TEXT, this::escape); return this; }

		/** In a quoted attribute or a comment. */
		public Builder attribute(Object v) { write(v, Kind.ATTRIBUTE, this::escape); return this; }

		/** Inside a tag, where only whole attributes can stand. */
		public Builder attributes(Html h) {
			if (h == null || h.value.isEmpty()) return this;
			if (!h.fits(Kind.TAG)) throw new IllegalArgumentException("not made for the inside of a tag; write html`…` directly in the ${…} there, or use Html.attr: " + h);
			space();
			out.append(h.value);
			return this;
		}

		/** The start of a URL. */
		public Builder url(Object v) {
			start = out.length();
			guarded = false;
			write(v, Kind.URL, this::escape);
			checkScheme(out.length());
			return this;
		}

		/** Any later part of a URL. */
		public Builder urlPart(Object v) {
			write(v, Kind.URL, this::percentEncode);
			checkScheme(out.length());
			return this;
		}

		/** At the start of an attribute that htmx runs if it starts with {@code js:}. */
		public Builder guarded(Object v) {
			if (start < 0) start = out.length();
			guarded = true;
			write(v, Kind.GUARDED, this::escape);
			checkScheme(out.length());
			return this;
		}

		/** In hx-trigger, outside a filter: a value must not bring its own. */
		public Builder trigger(Object v) {
			write(v, Kind.TRIGGER, s -> { if (!s.contains("[")) escape(s); });
			return this;
		}

		/** In a JavaScript string. The result is safe outside one, too: at most a name or a number, never a call. */
		public Builder jsString(Object v) { write(v, Kind.JS_STRING, this::escapeJs); return this; }

		/**
		 * In JavaScript outside a string. There is no method for text; javac then says {@code no suitable method found for
		 * putTextInQuotes(String)}, so the name is what to do about it.
		 */
		public Builder putTextInQuotes(Number n) { return code(n); }
		public Builder putTextInQuotes(Boolean b) { return code(b); }
		public Builder putTextInQuotes(Html h) { return code(h); }

		/** In hyperscript. There is no method for text, and the name says what to do, as above. */
		public Builder passNamesWithIdentifier(Number n) { return code(n); }
		public Builder passNamesWithIdentifier(Boolean b) { return code(b); }
		public Builder passNamesWithIdentifier(Html h) { return code(h); }

		private Builder code(Number n) {
			String s = String.valueOf(n);
			// 1-${-1} must not become a decrement
			if (s.startsWith("-")) out.append(' ');
			out.append(s);
			return this;
		}
		private Builder code(Boolean b) { out.append(b); return this; }
		private Builder code(Html h) {
			if (h == null) return this;
			if (!h.fits(Kind.JS)) throw new IllegalArgumentException("not made for JavaScript; write html`…` directly in the ${…} there: " + h);
			out.append(h.value);
			return this;
		}

		/** In a style. */
		public Builder css(Object v) { write(v, Kind.CSS, this::escapeCss); return this; }

		public Html end() { return new Html(out.toString(), kind); }

		/** Templates for the same place, one after the other. */
		private void join(Html h) {
			if (h == null || h.value.isEmpty()) return;
			if (kind == Kind.RAW) kind = h.kind;
			else if (h.kind != kind && h.kind != Kind.RAW) throw new IllegalArgumentException("templates for different places: " + kind + " and " + h.kind);
			if (kind == Kind.TAG) space();
			out.append(h.value);
		}

		private void space() {
			if (!out.isEmpty() && !Character.isWhitespace(out.charAt(out.length() - 1))) out.append(' ');
		}

		private void write(Object v, Kind place, Consumer<String> escape) {
			switch (v) {
				case null -> { }
				case Boolean _ -> { }
				case Html h -> { if (h.fits(place)) out.append(h.value); else escape.accept(h.value); }
				case Iterable<?> many -> many.forEach(one -> write(one, place, escape));
				case BaseStream<?, ?> many -> many.iterator().forEachRemaining(one -> write(one, place, escape));
				case Object[] many -> { for (var one : many) write(one, place, escape); }
				case Optional<?> o -> o.ifPresent(one -> write(one, place, escape));
				default -> escape.accept(v.toString());
			}
		}

		/**
		 * Looks at all that is written since {@code start}, as a scheme can come in pieces, and replaces what is before {@code end}
		 * if the scheme is not a good one. The first of {@code : / ? # " '} settles it; escaped values contain no other quotes.
		 */
		private void checkScheme(int end) {
			if (start < 0) return;
			for (int i = start; i < out.length(); i++) {
				char c = out.charAt(i);
				if (c == ':') {
					// Browsers ignore whitespace and control characters here.
					String scheme = out.substring(start, i).replaceAll("[\\x00-\\x20]", "").toLowerCase(Locale.ROOT);
					if (guarded && HTMX_CODE.contains(scheme)) {
						out.delete(start, end);
						if (out.length() == start) return;   // still at the start: the next value is checked as well
					}
					else if (!guarded && !SAFE_SCHEMES.contains(scheme)) out.replace(start, end, "about:invalid");
				}
				if (":/?#\"'".indexOf(c) >= 0) { start = -1; return; }
			}
		}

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

		private void percentEncode(String s) {
			for (byte b : s.getBytes(StandardCharsets.UTF_8)) {
				if (isAsciiLetterOrDigit(b) || "-._~".indexOf(b) >= 0) out.append((char) b);
				else out.append(String.format("%%%02X", b));
			}
		}

		private void escapeJs(String s) {
			for (int i = 0; i < s.length(); i++) {
				char c = s.charAt(i);
				if (isAsciiLetterOrDigit(c) || c == ' ' || c == '_' || c > 127 && c != '\u2028' && c != '\u2029') out.append(c);
				else out.append(String.format("\\u%04x", (int) c));
			}
		}

		private void escapeCss(String s) {
			for (int i = 0; i < s.length(); i++) {
				char c = s.charAt(i);
				if (isAsciiLetterOrDigit(c) || c > 127 || " #%.,-_".indexOf(c) >= 0) out.append(c);
				else out.append('\\').append(Integer.toHexString(c)).append(' ');
			}
		}

		private static boolean isAsciiLetterOrDigit(int c) { return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9'; }
	}
}
