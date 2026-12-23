package io.github.svene.jablona.intellij;

import com.intellij.icons.AllIcons;
import com.intellij.openapi.fileTypes.LanguageFileType;
import javax.swing.Icon;

public final class JablonaFileType extends LanguageFileType {
	public static final JablonaFileType INSTANCE = new JablonaFileType();
	private JablonaFileType() { super(JablonaLanguage.INSTANCE); }
	@Override public String getName() { return "jablona"; }
	@Override public String getDescription() { return "Java with html`…` templates"; }
	@Override public String getDefaultExtension() { return "jablona"; }
	@Override public Icon getIcon() { return AllIcons.FileTypes.Html; }
}
