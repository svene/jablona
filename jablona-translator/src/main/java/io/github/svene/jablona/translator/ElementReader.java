package io.github.svene.jablona.translator;

import io.github.svene.jablona.translator.HtmlContext.In;
import io.github.svene.jablona.translator.TemplateFile.Attribute;
import io.github.svene.jablona.translator.TemplateFile.Element;
import io.github.svene.jablona.translator.TemplateFile.Expression;
import io.github.svene.jablona.translator.TemplateFile.Literal;
import io.github.svene.jablona.translator.TemplateFile.Part;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/** Collects the elements of a file while the Translator reads it, from the steps its HtmlContext takes. */
final class ElementReader {
	private static final Set<String> VOID = Set.of("area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "source", "track", "wbr");
	/** Only in these does {@code />} end an element. */
	private static final Set<String> FOREIGN = Set.of("svg", "math");

	private static final class OpenElement {
		String name = "", source = "";
		int start;
		final List<OpenAttribute> attributes = new ArrayList<>();
		final List<String> expressions = new ArrayList<>();
		final List<OpenElement> children = new ArrayList<>();

		Element close(String file) {
			return new Element(name, attributes.stream().map(OpenAttribute::close).toList(), expressions,
				children.stream().map(c -> c.close(file)).toList(), Translator.line(file, start), source);
		}
	}

	private static final class OpenAttribute {
		String name = "";
		final List<Part> value = new ArrayList<>();
		final StringBuilder literal = new StringBuilder();

		void expression(String java) { endLiteral(); value.add(new Expression(java)); }
		Attribute close() { endLiteral(); return new Attribute(name, value); }
		private void endLiteral() {
			if (literal.isEmpty()) return;
			value.add(new Literal(literal.toString()));
			literal.setLength(0);
		}
	}

	/** One html`…`. */
	private static final class Template {
		/** The elements around the template, the innermost first. */
		final Deque<OpenElement> around;
		/** The elements opened in this template and not closed yet, the innermost first. */
		final Deque<OpenElement> open = new ArrayDeque<>();
		/** It stands in the value of an attribute, and so is a part of that expression. */
		final boolean inValue;
		OpenElement tag;
		OpenAttribute attribute;
		final StringBuilder endTag = new StringBuilder();
		int start;
		boolean slash;

		Template(Deque<OpenElement> around, OpenElement tag, boolean inValue) { this.around = around; this.tag = tag; this.inValue = inValue; }

		Deque<OpenElement> ancestors() { var all = new ArrayDeque<>(open); all.addAll(around); return all; }
	}

	private final String file;
	private final List<OpenElement> roots = new ArrayList<>();
	private final Deque<Template> templates = new ArrayDeque<>();

	ElementReader(String file) { this.file = file; }

	List<Element> elements() { return roots.stream().map(e -> e.close(file)).toList(); }

	void begin(HtmlContext context) {
		var outer = templates.peek();
		var template = outer == null
			? new Template(new ArrayDeque<>(), null, false)
			: new Template(outer.ancestors(), outer.tag, outer.inValue || context.in() == In.QUOTED);
		if (outer != null) template.attribute = outer.attribute;   // <p a ${html`="x"`}>
		templates.push(template);
	}

	void end() { templates.pop(); }

	/**
	 * @param before where the context was before this character
	 * @param at the character's position in the file
	 */
	void literal(In before, char c, HtmlContext context, int at) {
		var t = templates.element();
		if (t.inValue || c == '\r') return;
		var now = context.in();
		if (now == In.TAG_OPEN) t.start = at;
		if (before == In.TAG_OPEN && now == In.TAG_NAME) startTag(t);
		if (now == In.END_TAG || before == In.END_TAG) endTag(t, before, now, c);
		if (t.tag == null) return;

		if (now == In.TAG_NAME) t.tag.name = context.tag();
		if (now == In.ATTRIBUTE_NAME) {
			if (before != In.ATTRIBUTE_NAME) t.tag.attributes.add(t.attribute = new OpenAttribute());
			t.attribute.name = context.attribute();
		}
		if (now == In.UNQUOTED || now == In.QUOTED && before == In.QUOTED) t.attribute.literal.append(c);
		if (now == In.TEXT || now == In.SCRIPT || now == In.STYLE) endOfStartTag(t, at);
		t.slash = c == '/' && now == In.TAG;
	}

	/** The {@code ${…}} that has just been read. */
	void value(HtmlContext context, String java) {
		var t = templates.element();
		if (t.inValue || t.tag == null) return;
		if (context.in() == In.QUOTED) t.attribute.expression(java.strip());
		else if (context.in() == In.TAG) t.tag.expressions.add(java.strip());
		t.slash = false;
	}

	private void startTag(Template t) {
		var parent = t.ancestors().peek();
		t.tag = new OpenElement();
		t.tag.start = t.start;
		(parent == null ? roots : parent.children).add(t.tag);
	}

	private void endOfStartTag(Template t, int at) {
		t.tag.source = file.substring(t.tag.start, at + 1);
		boolean foreign = FOREIGN.contains(t.tag.name) || t.ancestors().stream().anyMatch(e -> FOREIGN.contains(e.name));
		if (!VOID.contains(t.tag.name) && !(t.slash && foreign)) t.open.push(t.tag);
		t.tag = null;
	}

	private void endTag(Template t, In before, In now, char c) {
		if (before != In.END_TAG) {
			t.endTag.setLength(0);
			// The end of a script and the like is only recognized at the last letter of its name
			if (before != In.TAG_OPEN && !t.open.isEmpty()) t.endTag.append(t.open.element().name);
		}
		else if (now == In.END_TAG) t.endTag.append(c);
		else {
			String name = t.endTag.toString().split("[\\s/]", 2)[0];
			if (t.open.stream().noneMatch(e -> e.name.equalsIgnoreCase(name))) return;
			while (!t.open.pop().name.equalsIgnoreCase(name)) { }
		}
	}
}
