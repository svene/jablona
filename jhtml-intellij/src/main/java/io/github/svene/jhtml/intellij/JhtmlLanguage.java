package io.github.svene.jhtml.intellij;

import com.intellij.lang.Language;

final class JhtmlLanguage extends Language {
	static final JhtmlLanguage INSTANCE = new JhtmlLanguage();
	private JhtmlLanguage() { super("jhtml"); }
}
