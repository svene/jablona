package io.github.svene.jablona.translator;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The HTML elements in the templates of a .jablona file, for tests that check a project's conventions. Read by the
 * Translator itself, so what is a tag, an attribute or a comment here is so in the build, too.
 * <p>
 * It is the source, not a rendered page: both branches of a {@code ? :} are there, the body of a loop once, and what
 * another method returns only as the expression that calls it.
 *
 * @param roots the elements that stand in no other element of this file
 */
public record TemplateFile(List<Element> roots) {
	public TemplateFile { roots = List.copyOf(roots); }

	/**
	 * @param source the content of a .jablona file
	 * @throws TemplateException as {@link Translator#translate}
	 */
	public static TemplateFile parse(String source) { return new TemplateFile(Translator.elements(source)); }

	/** Every element, in the order of the source. */
	public Stream<Element> elements() { return roots.stream().flatMap(Element::withDescendants); }

	/** Every element with this name, in the order of the source. */
	public Stream<Element> elements(String name) { return elements().filter(e -> e.name().equalsIgnoreCase(name)); }

	/**
	 * An element ends at its end tag, else with the element or template around it. So in {@code <li>a<li>b} the second
	 * is a child of the first, other than in a browser.
	 *
	 * @param name in lower case
	 * @param attributes also those of a template in the tag: {@code <input ${on ? html`checked` : html``}>}
	 * @param expressions the Java of each {@code ${…}} that stands in the tag itself, such as {@code attr("selected", on)}; it
	 *     can add attributes that are not in {@code attributes}
	 * @param children also those in a {@code ${…}} in this element
	 * @param line where the tag starts, from 1
	 * @param source the start tag as it is in the file
	 */
	public record Element(String name, List<Attribute> attributes, List<String> expressions, List<Element> children, int line, String source) {
		public Element {
			attributes = List.copyOf(attributes);
			expressions = List.copyOf(expressions);
			children = List.copyOf(children);
		}

		/** The first attribute with this name. There can be more, in the branches of an expression. */
		public Optional<Attribute> attribute(String name) {
			return attributes.stream().filter(a -> a.name().equalsIgnoreCase(name)).findFirst();
		}

		/** Every element in this one, in the order of the source. */
		public Stream<Element> descendants() { return children.stream().flatMap(Element::withDescendants); }

		private Stream<Element> withDescendants() { return Stream.concat(Stream.of(this), descendants()); }
	}

	/**
	 * @param name in lower case
	 * @param value literals and expressions in turn; empty for {@code hidden} and {@code hidden=""}
	 */
	public record Attribute(String name, List<Part> value) {
		public Attribute { value = List.copyOf(value); }

		/** The value as one string, with its expressions as {@code ${…}}. */
		public String text() { return value.stream().map(Part::toString).collect(Collectors.joining()); }

		/** The Java of each {@code ${…}} in the value. */
		public List<String> expressions() {
			return value.stream().filter(Expression.class::isInstance).map(part -> ((Expression) part).java()).toList();
		}
	}

	public sealed interface Part { }

	/** @param text HTML with the template's escapes resolved, but not HTML's own, such as {@code &amp;} */
	public record Literal(String text) implements Part {
		@Override public String toString() { return text; }
	}

	/** @param java the source between <code>${</code> and <code>}</code>, without the space around it */
	public record Expression(String java) implements Part {
		@Override public String toString() { return "${" + java + "}"; }
	}
}
