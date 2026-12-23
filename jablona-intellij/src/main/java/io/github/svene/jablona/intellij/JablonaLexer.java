package io.github.svene.jablona.intellij;

import com.intellij.lexer.LexerBase;
import com.intellij.psi.tree.IElementType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits a file by the rules of the Translator, but never fails: while someone types, templates are often unfinished.
 * A string ends at the end of its line at the latest, so a missing quote does not swallow the templates below.
 */
final class JablonaLexer extends LexerBase {
	private record Token(IElementType type, int start, int end, int state) { }

	private CharSequence in;
	private int end, p, index;
	private List<Token> tokens;

	/** Open braces of each enclosing ${…}; the file itself is the bottom entry. */
	private ArrayDeque<Integer> depths;

	@Override
	public void start(CharSequence buffer, int startOffset, int endOffset, int initialState) {
		in = buffer; p = startOffset; end = endOffset; index = 0;
		tokens = new ArrayList<>(); depths = new ArrayDeque<>();
		java(false);
	}

	private void java(boolean expression) {
		depths.push(0);
		int from = p;
		while (p < end) {
			char c = in.charAt(p);
			if (at("//")) skipTo("\n", 2, false);
			else if (at("/*")) skipTo("*/", 2, true);
			else if (at("\"\"\"")) textBlock();
			else if (c == '"' || c == '\'') quoted(c);
			else if (at("html`") && (p == 0 || !Character.isJavaIdentifierPart(in.charAt(p - 1)))) {
				add(JablonaTokens.JAVA, from, p);
				p += 5;
				add(JablonaTokens.TEMPLATE_START, p - 5, p);
				template();
				from = p;
			}
			else if (expression && c == '}' && depths.peek() == 0) {
				add(JablonaTokens.JAVA, from, p);
				p++;
				depths.pop();
				add(JablonaTokens.EXPRESSION_END, p - 1, p);
				return;
			}
			else {
				if (c == '{') depths.push(depths.pop() + 1);
				if (c == '}') depths.push(depths.pop() - 1);
				p++;
			}
		}
		add(JablonaTokens.JAVA, from, p);
		depths.pop();
	}

	private void template() {
		int from = p;
		while (p < end) {
			if (in.charAt(p) == '\\') p = Math.min(p + 2, end);
			else if (in.charAt(p) == '`') {
				add(JablonaTokens.HTML, from, p);
				p++;
				add(JablonaTokens.TEMPLATE_END, p - 1, p);
				return;
			}
			else if (at("${")) {
				add(JablonaTokens.HTML, from, p);
				p += 2;
				add(JablonaTokens.EXPRESSION_START, p - 2, p);
				java(true);
				from = p;
			}
			else p++;
		}
		add(JablonaTokens.HTML, from, p);
	}

	private void quoted(char quote) {
		p++;
		while (p < end && in.charAt(p) != '\n') {
			char c = in.charAt(p++);
			if (c == quote) return;
			if (c == '\\' && p < end) p++;
		}
	}

	private void textBlock() {
		p += 3;
		while (p < end) {
			if (at("\"\"\"")) { p += 3; return; }
			p = Math.min(p + (in.charAt(p) == '\\' ? 2 : 1), end);
		}
	}

	private void skipTo(String close, int from, boolean past) {
		p = Math.min(p + from, end);
		while (p < end && !at(close)) p++;
		if (past && p < end) p += close.length();
	}

	private boolean at(String s) {
		if (p + s.length() > end) return false;
		for (int i = 0; i < s.length(); i++) if (in.charAt(p + i) != s.charAt(i)) return false;
		return true;
	}

	private void add(IElementType type, int from, int to) {
		if (from == to) return;
		// The editor restarts a lexer only at state 0: that is the first token alone, as nesting does not fit into an int.
		int state = tokens.isEmpty() ? 0 : List.copyOf(depths).hashCode() | 1;
		tokens.add(new Token(type, from, to, state));
	}

	@Override public int getState() { return index < tokens.size() ? tokens.get(index).state : 1; }
	@Override public IElementType getTokenType() { return index < tokens.size() ? tokens.get(index).type : null; }
	@Override public int getTokenStart() { return index < tokens.size() ? tokens.get(index).start : end; }
	@Override public int getTokenEnd() { return index < tokens.size() ? tokens.get(index).end : end; }
	@Override public void advance() { index++; }
	@Override public CharSequence getBufferSequence() { return in; }
	@Override public int getBufferEnd() { return end; }
}
