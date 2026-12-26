package io.github.svene.jablona.translator;

import io.github.svene.jablona.Html.Kind;
import java.util.List;

/**
 * Turns X.jablona (Java plus html`...` expressions) into X.java. Only knows enough Java to skip strings, text blocks,
 * chars and comments and to match braces; everything else is copied verbatim and left to javac.
 * HtmlContext knows enough HTML to choose how each value is escaped, or to refuse it.
 * Line N of the .java is line N of the .jablona, so compiler errors and stack traces point at the template.
 */
public final class Translator {
	/** javac allows 65535 bytes in one string constant. */
	private static final int MAX_LITERAL = 16_000;

	private final String in;
	private final StringBuilder out = new StringBuilder();
	private int p = 0;

	/** Null unless someone wants the elements. */
	private final ElementReader elements;

	private Translator(String in, ElementReader elements) { this.in = in; this.elements = elements; }

	/** @throws TemplateException if a template, an interpolation or a string is not closed, or a value stands where it cannot be escaped */
	public static String translate(String source) { return translate(source, null); }

	/** The elements that stand in no other one, for TemplateFile. */
	static List<TemplateFile.Element> elements(String source) {
		var elements = new ElementReader(source);
		translate(source, elements);
		return elements.elements();
	}

	private static String translate(String source, ElementReader elements) {
		var t = new Translator(source, elements);
		t.java(false, new HtmlContext(), Kind.TEXT);
		return t.out.toString();
	}

	/**
	 * Copies Java up to the end of input or, inside ${...}, up to its closing brace.
	 *
	 * @param context where templates in this Java will stand
	 */
	private void java(boolean interpolation, HtmlContext context, Kind kind) {
		int start = p, depth = 0;
		while (p < in.length()) {
			char c = in.charAt(p);
			if (at("//")) copyTo(in.indexOf('\n', p));
			else if (at("/*")) copyPast("*/", 2);
			else if (at("\"\"\"")) quoted("\"\"\"");
			else if (c == '"' || c == '\'') quoted(String.valueOf(c));
			else if (at("html`") && (p == 0 || !Character.isJavaIdentifierPart(in.charAt(p - 1)))) { p += 5; template(context, kind); }
			else if (c == '`') throw interpolation ? error("${ is never closed", start) : error("backtick without html", p);
			else if (interpolation && c == '}' && depth == 0) { p++; return; }
			else { if (c == '{') depth++; if (c == '}') depth--; out.append(c); p++; }
		}
		if (interpolation) throw error("${ is never closed", start);
	}

	private void template(HtmlContext startsIn, Kind kind) {
		var context = startsIn.copy();
		int start = p; var lit = new StringBuilder();
		out.append(HtmlContext.begin(kind));
		if (elements != null) elements.begin(context);
		while (p < in.length()) {
			char c = in.charAt(p);
			if (c == '`') {
				String problem = context.endProblem(startsIn);
				if (problem != null) throw error(problem, start);
				p++; literal(lit); out.append(".end()");
				if (elements != null) elements.end();
				return;
			}
			if (at("${")) { literal(lit); value(context); }
			else if (c == '\\' && p + 1 < in.length()) {
				char e = in.charAt(p + 1);
				switch (e) {
					case '`', '$', '\\', '{' -> { lit.append(e); read(context, e); }
					case 'n' -> { lit.append('\1'); read(context, '\n'); }   // a newline in the HTML, but not in the source
					case 't' -> { lit.append('\t'); read(context, '\t'); }
					default -> throw error("unknown escape \\" + e, p);
				}
				p += 2;
			}
			else { lit.append(c); read(context, c); p++; }
			if (context.problem() != null) throw error(context.problem(), p - 1);
		}
		throw error("html` is never closed", start);
	}

	private void read(HtmlContext context, char c) {
		var before = context.in();
		context.literal(c);
		if (elements != null) elements.literal(before, c, context, p);
	}

	private void value(HtmlContext context) {
		int open = p;
		p += 2;
		var nested = context.copy();
		var value = context.value();
		if (value.problem() != null) throw error(value.problem(), open);
		out.append(value.call());
		int from = out.length();
		java(true, nested, value.kind());
		if (out.substring(from).isBlank()) throw error("${} is empty", open);
		out.append(')');
		if (elements != null) elements.value(context, in.substring(open + 2, p - 1));
	}

	private void literal(StringBuilder lit) {
		if (lit.isEmpty()) return;
		int lines = 0, length = 0;
		out.append(".lit(\"");
		for (char c : lit.toString().toCharArray()) {
			switch (c) {
				case '\n' -> { out.append("\\n"); lines++; }
				case '\1' -> out.append("\\n");
				case '\r' -> { }
				case '\t' -> out.append("\\t");
				case '"' -> out.append("\\\"");
				case '\\' -> out.append("\\\\");
				default -> out.append(c);
			}
			if (++length >= MAX_LITERAL && !Character.isHighSurrogate(c)) { out.append("\").lit(\""); length = 0; }
		}
		out.append("\")").repeat("\n", lines);
		lit.setLength(0);
	}

	private void quoted(String q) {
		int start = p; out.append(q); p += q.length();
		while (p < in.length()) {
			if (at(q)) { out.append(q); p += q.length(); return; }
			if (in.charAt(p) == '\\') out.append(in.charAt(p++));
			if (p < in.length()) out.append(in.charAt(p++));
		}
		throw error("unclosed " + q, start);
	}
	private boolean at(String s) { return in.startsWith(s, p); }
	private void copyPast(String end, int skip) { int e = in.indexOf(end, p + skip); copyTo(e < 0 ? -1 : e + end.length()); }
	private void copyTo(int e) { if (e < 0) e = in.length(); out.append(in, p, e); p = e; }
	private TemplateException error(String m, int at) {
		return new TemplateException(line(in, at), m);
	}
	static int line(String in, int at) { return (int) in.substring(0, at).chars().filter(c -> c == '\n').count() + 1; }
}
