package io.github.svene.jablona.intellij;

import static io.github.svene.jablona.intellij.JablonaTokens.*;

import com.intellij.extapi.psi.PsiFileBase;
import com.intellij.lang.ASTNode;
import com.intellij.lang.ParserDefinition;
import com.intellij.lang.PsiBuilder;
import com.intellij.lang.PsiParser;
import com.intellij.lexer.Lexer;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.project.Project;
import com.intellij.psi.FileViewProvider;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.tree.IFileElementType;
import com.intellij.psi.tree.TokenSet;

/** A file is a flat list of hosts; JablonaInjector knows how they belong together. */
public final class JablonaParserDefinition implements ParserDefinition {
	private static final IFileElementType FILE = new IFileElementType(JablonaLanguage.INSTANCE);

	@Override public Lexer createLexer(Project project) { return new JablonaLexer(); }
	@Override public IFileElementType getFileNodeType() { return FILE; }
	@Override public TokenSet getCommentTokens() { return TokenSet.EMPTY; }
	@Override public TokenSet getStringLiteralElements() { return TokenSet.EMPTY; }
	@Override public PsiElement createElement(ASTNode node) { return new JablonaHost(node); }
	@Override public PsiFile createFile(FileViewProvider viewProvider) { return new JablonaFile(viewProvider); }

	@Override
	public PsiParser createParser(Project project) {
		return (root, builder) -> {
			var file = builder.mark();
			int templates = 0, expressions = 0;
			while (!builder.eof()) {
				IElementType first = builder.getTokenType();
				var host = builder.mark();
				if (first == TEMPLATE_START || first == HTML || first == TEMPLATE_END) {
					if (take(builder, TEMPLATE_START)) templates++;
					take(builder, HTML);
					if (take(builder, TEMPLATE_END)) templates--;
					host.done(HTML_HOST);
				} else {
					if (take(builder, EXPRESSION_START)) expressions++;
					take(builder, JAVA);
					if (take(builder, EXPRESSION_END)) expressions--;
					host.done(JAVA_HOST);
				}
			}
			if (expressions > 0) builder.error("${ is never closed");
			else if (templates > 0) builder.error("html` is never closed");
			file.done(root);
			return builder.getTreeBuilt();
		};
	}

	private static boolean take(PsiBuilder builder, IElementType type) {
		if (builder.getTokenType() != type) return false;
		builder.advanceLexer();
		return true;
	}

	static final class JablonaFile extends PsiFileBase {
		JablonaFile(FileViewProvider viewProvider) { super(viewProvider, JablonaLanguage.INSTANCE); }
		@Override public FileType getFileType() { return JablonaFileType.INSTANCE; }
	}
}
