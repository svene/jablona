package io.github.svene.jhtml.intellij;

import com.intellij.psi.tree.IElementType;

/** The tokens of a .jhtml file, and the two elements the parser groups them into. */
interface JhtmlTokens {
	IElementType JAVA = new IElementType("JHTML_JAVA", JhtmlLanguage.INSTANCE);
	IElementType HTML = new IElementType("JHTML_HTML", JhtmlLanguage.INSTANCE);
	/** html` */
	IElementType TEMPLATE_START = new IElementType("JHTML_TEMPLATE_START", JhtmlLanguage.INSTANCE);
	IElementType TEMPLATE_END = new IElementType("JHTML_TEMPLATE_END", JhtmlLanguage.INSTANCE);
	/** ${ */
	IElementType EXPRESSION_START = new IElementType("JHTML_EXPRESSION_START", JhtmlLanguage.INSTANCE);
	IElementType EXPRESSION_END = new IElementType("JHTML_EXPRESSION_END", JhtmlLanguage.INSTANCE);

	/** JAVA with the ${ before it and the } after it, if any. */
	IElementType JAVA_HOST = new IElementType("JHTML_JAVA_HOST", JhtmlLanguage.INSTANCE);
	/** HTML with the html` before it and the ` after it, if any. */
	IElementType HTML_HOST = new IElementType("JHTML_HTML_HOST", JhtmlLanguage.INSTANCE);
}
