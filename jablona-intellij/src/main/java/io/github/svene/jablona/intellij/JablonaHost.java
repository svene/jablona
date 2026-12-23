package io.github.svene.jablona.intellij;

import com.intellij.extapi.psi.ASTWrapperPsiElement;
import com.intellij.lang.ASTNode;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.AbstractElementManipulator;
import com.intellij.psi.LiteralTextEscaper;
import com.intellij.psi.PsiFileFactory;
import com.intellij.psi.PsiLanguageInjectionHost;
import com.intellij.psi.impl.source.tree.injected.InjectionBackgroundSuppressor;

/** A piece of Java or HTML. The whole file is injected, so the usual background for injected code would only be noise. */
public final class JablonaHost extends ASTWrapperPsiElement implements PsiLanguageInjectionHost, InjectionBackgroundSuppressor {
	JablonaHost(ASTNode node) { super(node); }

	@Override public boolean isValidHost() { return true; }

	@Override
	public PsiLanguageInjectionHost updateText(String text) {
		// Parsed on its own a piece can become something else, so only the text of the tokens is replaced, not the element.
		var file = getContainingFile();
		var range = getTextRange();
		var whole = range.replace(file.getText(), text);
		var copy = PsiFileFactory.getInstance(getProject()).createFileFromText(file.getName(), JablonaFileType.INSTANCE, whole);
		var changed = copy.findElementAt(range.getStartOffset());
		while (changed != null && !(changed instanceof JablonaHost)) changed = changed.getParent();
		if (changed == null || changed.getTextLength() != text.length()) return this;
		return (JablonaHost) replace(changed);
	}

	@Override
	public LiteralTextEscaper<JablonaHost> createLiteralTextEscaper() {
		return new LiteralTextEscaper<>(this) {
			@Override public boolean decode(TextRange range, StringBuilder out) { out.append(range.substring(myHost.getText())); return true; }
			@Override public int getOffsetInHost(int offset, TextRange range) {
				int inHost = range.getStartOffset() + offset;
				return inHost <= range.getEndOffset() ? inHost : -1;
			}
			@Override public boolean isOneLine() { return false; }
		};
	}

	public static final class Manipulator extends AbstractElementManipulator<JablonaHost> {
		@Override
		public JablonaHost handleContentChange(JablonaHost host, TextRange range, String content) {
			return (JablonaHost) host.updateText(range.replace(host.getText(), content));
		}
	}
}
