package io.github.svene.jablona.intellij;

import com.intellij.codeInsight.editorActions.TypedHandlerDelegate;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorModificationUtil;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiFile;

/** Closes ${ at once: until then, the rest of the file would be Java. */
public final class JablonaTypedHandler extends TypedHandlerDelegate {
	@Override
	public Result charTyped(char c, Project project, Editor editor, PsiFile file) {
		if (c != '{' || !(InjectedLanguageManager.getInstance(project).getTopLevelFile(file) instanceof JablonaParserDefinition.JablonaFile)) return Result.CONTINUE;
		int caret = editor.getCaretModel().getOffset();
		var text = editor.getDocument().getCharsSequence();
		if (caret < 2 || text.charAt(caret - 2) != '$' || (caret < text.length() && text.charAt(caret) == '}')) return Result.CONTINUE;
		EditorModificationUtil.insertStringAtCaret(editor, "}", false, false);
		return Result.STOP;
	}
}
