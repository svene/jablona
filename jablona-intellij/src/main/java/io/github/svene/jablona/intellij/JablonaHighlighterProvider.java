package io.github.svene.jablona.intellij;

import com.intellij.ide.highlighter.HtmlFileType;
import com.intellij.ide.highlighter.JavaFileType;
import com.intellij.lexer.Lexer;
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors;
import com.intellij.openapi.editor.colors.EditorColorsScheme;
import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.editor.ex.util.LayerDescriptor;
import com.intellij.openapi.editor.ex.util.LayeredLexerEditorHighlighter;
import com.intellij.openapi.editor.highlighter.EditorHighlighter;
import com.intellij.openapi.fileTypes.EditorHighlighterProvider;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase;
import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.tree.IElementType;

/** Colours by syntax while typing. All pieces of a language are lexed as one text, so an attribute may contain a ${…}. */
public final class JablonaHighlighterProvider implements EditorHighlighterProvider {
	@Override
	public EditorHighlighter getEditorHighlighter(Project project, FileType fileType, VirtualFile file, EditorColorsScheme colors) {
		var highlighter = new LayeredLexerEditorHighlighter(new Delimiters(), colors);
		highlighter.registerLayer(JablonaTokens.JAVA, new LayerDescriptor(SyntaxHighlighterFactory.getSyntaxHighlighter(JavaFileType.INSTANCE, project, file), "\n"));
		highlighter.registerLayer(JablonaTokens.HTML, new LayerDescriptor(SyntaxHighlighterFactory.getSyntaxHighlighter(HtmlFileType.INSTANCE, project, file), ""));
		return highlighter;
	}

	private static final class Delimiters extends SyntaxHighlighterBase {
		private static final TextAttributesKey DELIMITER = TextAttributesKey.createTextAttributesKey("JABLONA_DELIMITER", DefaultLanguageHighlighterColors.KEYWORD);
		@Override public Lexer getHighlightingLexer() { return new JablonaLexer(); }
		@Override public TextAttributesKey[] getTokenHighlights(IElementType type) {
			return type == JablonaTokens.JAVA || type == JablonaTokens.HTML ? TextAttributesKey.EMPTY_ARRAY : pack(DELIMITER);
		}
	}
}
