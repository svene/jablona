package io.github.svene.jablona.intellij;

import com.intellij.psi.tree.IElementType;

/** The tokens of a .jablona file, and the two elements the parser groups them into. */
interface JablonaTokens {
	IElementType JAVA = new IElementType("JABLONA_JAVA", JablonaLanguage.INSTANCE);
	IElementType HTML = new IElementType("JABLONA_HTML", JablonaLanguage.INSTANCE);
	/** html` */
	IElementType TEMPLATE_START = new IElementType("JABLONA_TEMPLATE_START", JablonaLanguage.INSTANCE);
	IElementType TEMPLATE_END = new IElementType("JABLONA_TEMPLATE_END", JablonaLanguage.INSTANCE);
	/** ${ */
	IElementType EXPRESSION_START = new IElementType("JABLONA_EXPRESSION_START", JablonaLanguage.INSTANCE);
	IElementType EXPRESSION_END = new IElementType("JABLONA_EXPRESSION_END", JablonaLanguage.INSTANCE);

	/** JAVA with the ${ before it and the } after it, if any. */
	IElementType JAVA_HOST = new IElementType("JABLONA_JAVA_HOST", JablonaLanguage.INSTANCE);
	/** HTML with the html` before it and the ` after it, if any. */
	IElementType HTML_HOST = new IElementType("JABLONA_HTML_HOST", JablonaLanguage.INSTANCE);
}
