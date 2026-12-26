package io.github.svene.jablona.translator;

import io.github.svene.jablona.AttributeRule;
import io.github.svene.jablona.Html.Kind;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Where in the HTML a template currently is, and so what a value there needs. Reads the literal HTML of a template
 * character by character, by the rules of a browser's parser, but only as far as they matter for values.
 * <p>
 * Never throws, as the IntelliJ plugin reads unfinished templates with it, too; mistakes are in {@code problem} and {@code Value}.
 * <p>
 * It does not know JavaScript's regular expressions, so a quote in one can make it take code for a string or the other
 * way round. That can refuse or garble a value, but not let one out: what goes into a string is harmless in code, too.
 */
public final class HtmlContext {
	/** @param method the method of Html.Builder that takes the value */
	public record Value(Kind kind, String method, String problem) {
		private static Value of(Kind kind, String method) { return new Value(kind, method, null); }
		private static Value refused(String problem) { return new Value(Kind.TEXT, "val", problem); }

		/** The Java before the value, which {@code )} ends. */
		public String call() { return "." + method + "("; }
	}

	enum In { TEXT, TAG_OPEN, MARKUP, COMMENT, DECLARATION, END_TAG, TAG_NAME, TAG, ATTRIBUTE_NAME, AFTER_NAME, BEFORE_VALUE, QUOTED, UNQUOTED, SCRIPT, STYLE }
	private enum Js { CODE, SINGLE, DOUBLE, TEMPLATE, LINE_COMMENT, BLOCK_COMMENT }

	private static final Set<String> CODE_SCHEMES = Set.of("javascript", "js", "vbscript");

	private In in = In.TEXT;
	private String tag = "", attribute = "", scriptType = "";
	private AttributeRule rule = AttributeRule.PLAIN;
	private char quote;
	/** The element whose content ends only at its own end tag: script, style, title, textarea. */
	private String raw = "";
	/** The last few characters, to find {@code -->} and {@code </script}. */
	private String tail = "";
	/** A value was the last thing in this tag. */
	private boolean afterAttributes;

	// A URL or guarded attribute
	/** The literal text before the first value, up to where the scheme is settled. */
	private String prefix = "";
	private boolean settled, valueSeen;
	private String codeScheme;

	private boolean filter;
	private Js js = Js.CODE;
	private boolean escaped;
	private char previous;

	private String problem;

	public HtmlContext() { }

	/** The context for a template written in the {@code ${…}} that comes next. */
	public HtmlContext copy() {
		var c = new HtmlContext();
		c.in = in; c.tag = tag; c.attribute = attribute; c.scriptType = scriptType; c.rule = rule; c.quote = quote; c.raw = raw; c.tail = tail;
		c.afterAttributes = afterAttributes; c.prefix = prefix; c.settled = settled; c.valueSeen = valueSeen; c.codeScheme = codeScheme;
		c.filter = filter; c.js = js; c.escaped = escaped; c.previous = previous;
		return c;
	}

	/** The Java that starts a template for a place of this kind. */
	public static String begin(Kind kind) {
		return "io.github.svene.jablona.Html.begin(" + (kind == Kind.TEXT ? "" : "io.github.svene.jablona.Html.Kind." + kind) + ")";
	}

	/** What is wrong with the literals so far, or null. */
	public String problem() { return problem; }

	In in() { return in; }
	/** The name of the last start tag, as far as it is read. */
	String tag() { return tag; }
	/** The name of the last attribute, as far as it is read. */
	String attribute() { return attribute; }

	/** Literal HTML as it is in the template, with its escapes. */
	public void source(CharSequence html) {
		for (int i = 0; i < html.length(); i++) {
			char c = html.charAt(i);
			if (c == '\\' && i + 1 < html.length()) {
				c = html.charAt(++i);
				if (c == 'n') c = '\n';
				if (c == 't') c = '\t';
			}
			literal(c);
		}
	}

	/** One character of the finished HTML. */
	public void literal(char c) {
		switch (in) {
			case TEXT -> {
				if (!raw.isEmpty()) endOfRaw(c);
				else if (c == '<') in = In.TAG_OPEN;
			}
			case TAG_OPEN -> {
				if (Character.isLetter(c)) { tag = lower(c); scriptType = ""; in = In.TAG_NAME; }
				else if (c == '/') in = In.END_TAG;
				else if (c == '!') { in = In.MARKUP; tail = ""; }
				else if (c == '?') in = In.DECLARATION;
				else if (c != '<') in = In.TEXT;
			}
			case MARKUP -> {
				tail += c;
				if (tail.equals("--")) in = In.COMMENT;
				else if (c == '>') in = In.TEXT;
				else if (c != '-') in = In.DECLARATION;
			}
			case COMMENT -> { remember(c, 4); if (tail.endsWith("-->") || tail.endsWith("--!>")) in = In.TEXT; }
			case DECLARATION, END_TAG -> { if (c == '>') in = In.TEXT; }
			case TAG_NAME -> {
				if (c == '>') endOfTag();
				else if (c == '/' || Character.isWhitespace(c)) { in = In.TAG; afterAttributes = false; }
				else tag += lower(c);
			}
			case TAG, AFTER_NAME -> {
				if (c == '>') endOfTag();
				else if (c == '/' || Character.isWhitespace(c)) { if (c == '/') in = In.TAG; afterAttributes = false; }
				else if (c == '=' && in == In.AFTER_NAME) in = In.BEFORE_VALUE;
				else {
					if (afterAttributes) problem("a value cannot be part of an attribute name");
					attribute = lower(c);
					in = In.ATTRIBUTE_NAME;
				}
			}
			case ATTRIBUTE_NAME -> {
				if (c == '>') endOfTag();
				else if (c == '/') in = In.TAG;
				else if (c == '=') in = In.BEFORE_VALUE;
				else if (Character.isWhitespace(c)) in = In.AFTER_NAME;
				else attribute += lower(c);
			}
			case BEFORE_VALUE -> {
				if (c == '>') endOfTag();
				else if (!Character.isWhitespace(c)) {
					rule = AttributeRule.of(attribute);
					prefix = ""; settled = false; valueSeen = false; codeScheme = null; filter = false; script();
					if (isScriptType()) scriptType = "";
					if (c == '"' || c == '\'') { quote = c; in = In.QUOTED; }
					else { in = In.UNQUOTED; if (isScriptType()) scriptType += lower(c); }
				}
			}
			case UNQUOTED -> {
				if (c == '>') endOfTag();
				else if (Character.isWhitespace(c)) in = In.TAG;
				else if (isScriptType()) scriptType += lower(c);
			}
			case QUOTED -> { if (c == quote) in = In.TAG; else attributeValue(c); }
			case SCRIPT -> { javaScript(c); endOfRaw(c); }
			case STYLE -> endOfRaw(c);
		}
	}

	private void attributeValue(char c) {
		switch (rule) {
			case JS -> javaScript(c);
			case TRIGGER -> {
				if (!filter) { if (c == '[') { filter = true; script(); } }
				else if (c == ']') filter = false;   // htmx looks for the first one, even in a string
				else javaScript(c);
			}
			case URL, GUARDED -> {
				if (settled) return;
				if (c == ':') {
					String scheme = prefix.replaceAll("[\\x00-\\x20]", "").toLowerCase(Locale.ROOT);
					if (!valueSeen && CODE_SCHEMES.contains(scheme)) codeScheme = scheme;
					if (valueSeen && !prefix.isBlank() && rule == AttributeRule.URL) problem("a value cannot be a part of a URL's scheme");
				}
				if (":/?#".indexOf(c) >= 0) settled = true;
				else if (!valueSeen) prefix += c;
			}
			default -> { if (isScriptType()) scriptType += lower(c); }
		}
	}

	private void javaScript(char c) {
		char before = previous;
		previous = c;
		if (escaped) { escaped = false; return; }
		switch (js) {
			case CODE -> {
				if (c == '\'') js = Js.SINGLE;
				else if (c == '"') js = Js.DOUBLE;
				else if (c == '`') js = Js.TEMPLATE;
				else if (before == '/' && c == '/') js = Js.LINE_COMMENT;
				else if (before == '/' && c == '*') { js = Js.BLOCK_COMMENT; previous = 0; }
			}
			case SINGLE, DOUBLE -> {
				if (c == '\\') escaped = true;
				// A string ends with its line at the latest
				else if (c == (js == Js.SINGLE ? '\'' : '"') || c == '\n') js = Js.CODE;
			}
			case TEMPLATE -> { if (c == '\\') escaped = true; else if (c == '`') js = Js.CODE; }
			case LINE_COMMENT -> { if (c == '\n') js = Js.CODE; }
			case BLOCK_COMMENT -> { if (before == '*' && c == '/') { js = Js.CODE; previous = 0; } }
		}
	}
	private void script() { js = Js.CODE; escaped = false; previous = 0; }

	private void endOfTag() {
		raw = switch (tag) { case "script", "style", "title", "textarea" -> tag; default -> ""; };
		tail = "";
		script();
		in = switch (tag) { case "script" -> In.SCRIPT; case "style" -> In.STYLE; default -> In.TEXT; };
	}
	private void endOfRaw(char c) {
		remember(c, raw.length() + 2);
		if (tail.equals("</" + raw)) { raw = ""; in = In.END_TAG; }
	}
	private void remember(char c, int length) {
		tail += lower(c);
		if (tail.length() > length) tail = tail.substring(tail.length() - length);
	}
	private boolean isScriptType() { return tag.equals("script") && attribute.equals("type"); }
	private void problem(String message) { if (problem == null) problem = message; }
	private static String lower(char c) { return String.valueOf(Character.toLowerCase(c)); }

	/** What a {@code ${…}} here needs. The context then is the one after it. */
	public Value value() {
		tail = "";
		return switch (in) {
			case TEXT -> Value.of(Kind.TEXT, "val");
			case COMMENT, DECLARATION -> Value.of(Kind.ATTRIBUTE, "attribute");
			case TAG_OPEN, TAG_NAME, END_TAG, MARKUP -> Value.refused("a value cannot be part of a tag name");
			case ATTRIBUTE_NAME -> Value.refused("a value cannot be part of an attribute name");
			case BEFORE_VALUE, UNQUOTED -> Value.refused("the value of the attribute " + attribute + " needs quotes around it");
			case TAG, AFTER_NAME -> { in = In.TAG; afterAttributes = true; yield Value.of(Kind.TAG, "attributes"); }
			case STYLE -> Value.of(Kind.CSS, "css");
			case SCRIPT -> scriptType.contains("hyperscript") ? Value.of(Kind.JS, "passNamesWithIdentifier") : javaScriptValue();
			case QUOTED -> switch (rule) {
				case PLAIN -> Value.of(Kind.ATTRIBUTE, "attribute");
				case CSS -> Value.of(Kind.CSS, "css");
				case HYPERSCRIPT -> Value.of(Kind.JS, "passNamesWithIdentifier");
				case JS -> javaScriptValue();
				case TRIGGER -> filter ? javaScriptValue() : Value.of(Kind.TRIGGER, "trigger");
				case DOCUMENT -> Value.refused("a value cannot stand in " + attribute + ", which is a whole document");
				case URL, GUARDED -> addressValue();
			};
		};
	}

	private Value addressValue() {
		boolean first = !valueSeen && !settled && prefix.isBlank();
		valueSeen = true;
		if (codeScheme != null) return Value.refused("a value cannot stand after " + codeScheme + ":");
		if (rule == AttributeRule.URL) return Value.of(Kind.URL, first ? "url" : "urlPart");
		return settled || !prefix.isBlank() ? Value.of(Kind.ATTRIBUTE, "attribute") : Value.of(Kind.GUARDED, "guarded");
	}

	private Value javaScriptValue() {
		previous = 0;
		escaped = false;
		return switch (js) {
			case CODE -> Value.of(Kind.JS, "putTextInQuotes");
			case SINGLE, DOUBLE -> Value.of(Kind.JS_STRING, "jsString");
			case TEMPLATE -> Value.refused("a value cannot stand in a JavaScript template literal; use a string in quotes");
			case LINE_COMMENT, BLOCK_COMMENT -> Value.refused("a value cannot stand in a JavaScript comment");
		};
	}

	/** Null if a template that starts at {@code start} may end here, else what is wrong. */
	public String endProblem(HtmlContext start) {
		if (place().equals(start.place())) return null;
		return "html` ends inside " + describe() + ", but starts in " + start.describe();
	}

	private List<Object> place() {
		return switch (in) {
			// Another attribute, or the end of the tag, can follow each of these
			case TAG, ATTRIBUTE_NAME, AFTER_NAME, UNQUOTED -> List.of(In.TAG);
			case QUOTED -> List.of(in, quote, attribute, filter, js, escaped);
			case SCRIPT -> List.of(in, js, escaped);
			default -> List.of(in, raw);
		};
	}

	private String describe() {
		return switch (in) {
			case TEXT -> raw.isEmpty() ? "text" : "<" + raw + ">";
			case MARKUP, COMMENT, DECLARATION -> "a comment";
			case SCRIPT, STYLE -> (js == Js.CODE ? "" : "a string or comment in ") + "<" + raw + ">";
			case QUOTED -> "the attribute " + attribute;
			case BEFORE_VALUE -> "an attribute";
			default -> "a tag";
		};
	}
}
