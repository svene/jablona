package io.github.svene.jablona;

import java.util.Locale;
import java.util.Set;

/** What a browser, htmx, Alpine or hyperscript makes of an attribute's value, and so how a value in it is escaped. */
public enum AttributeRule {
	PLAIN,
	/** Loads or opens an address, which can be code: {@code javascript:}. */
	URL,
	/** htmx runs it if it starts with {@code js:} or {@code javascript:}. */
	GUARDED,
	/** hx-trigger: {@code […]} in it is JavaScript. */
	TRIGGER,
	JS,
	HYPERSCRIPT,
	CSS,
	/** srcdoc: a whole document. */
	DOCUMENT;

	private static final Set<String> URLS = Set.of("href", "src", "action", "formaction", "xlink:href", "data",
		"hx-get", "hx-post", "hx-put", "hx-patch", "hx-delete", "hx-action");

	public static AttributeRule of(String attribute) {
		String name = attribute.toLowerCase(Locale.ROOT);
		if (name.startsWith("data-hx-")) name = name.substring("data-".length());
		if (name.startsWith("on") || name.startsWith("hx-on") || name.startsWith("hx-live")
			|| name.startsWith("x-") || name.startsWith("@") || name.startsWith(":")) return JS;
		// hx-get:inherited
		if (name.startsWith("hx-") && name.contains(":")) name = name.substring(0, name.indexOf(':'));
		if (URLS.contains(name)) return URL;
		return switch (name) {
			case "hx-vals", "hx-headers", "hx-confirm" -> GUARDED;
			case "hx-trigger" -> TRIGGER;
			case "_", "script", "data-script" -> HYPERSCRIPT;
			case "style" -> CSS;
			case "srcdoc" -> DOCUMENT;
			default -> PLAIN;
		};
	}
}
