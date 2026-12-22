package io.github.svene.jhtml.intellij;

import com.intellij.icons.AllIcons;
import com.intellij.openapi.fileTypes.LanguageFileType;
import javax.swing.Icon;

public final class JhtmlFileType extends LanguageFileType {
	public static final JhtmlFileType INSTANCE = new JhtmlFileType();
	private JhtmlFileType() { super(JhtmlLanguage.INSTANCE); }
	@Override public String getName() { return "jhtml"; }
	@Override public String getDescription() { return "Java with html`…` templates"; }
	@Override public String getDefaultExtension() { return "jhtml"; }
	@Override public Icon getIcon() { return AllIcons.FileTypes.Html; }
}
