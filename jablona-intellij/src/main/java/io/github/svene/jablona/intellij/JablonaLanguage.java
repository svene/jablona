package io.github.svene.jablona.intellij;

import com.intellij.lang.Language;

final class JablonaLanguage extends Language {
	static final JablonaLanguage INSTANCE = new JablonaLanguage();
	private JablonaLanguage() { super("jablona"); }
}
