package io.github.svene.jablona.intellij;

import com.intellij.lang.cacheBuilder.WordOccurrence;
import com.intellij.lang.cacheBuilder.WordsScanner;
import com.intellij.lang.findUsages.FindUsagesProvider;
import com.intellij.psi.PsiElement;

/** Puts the words of a template into the index that "find usages" and "rename" look into. */
public final class JablonaWords implements FindUsagesProvider {
	@Override
	public WordsScanner getWordsScanner() {
		return (text, processor) -> {
			int start = -1;
			for (int i = 0; i <= text.length(); i++) {
				boolean word = i < text.length() && Character.isJavaIdentifierPart(text.charAt(i)) && text.charAt(i) != '$';
				if (word && start < 0) start = i;
				if (!word && start >= 0) {
					if (!processor.process(new WordOccurrence(text, start, i, WordOccurrence.Kind.CODE))) return;
					start = -1;
				}
			}
		};
	}
	@Override public boolean canFindUsagesFor(PsiElement element) { return false; }
	@Override public String getHelpId(PsiElement element) { return null; }
	@Override public String getType(PsiElement element) { return ""; }
	@Override public String getDescriptiveName(PsiElement element) { return ""; }
	@Override public String getNodeText(PsiElement element, boolean useFullName) { return ""; }
}
