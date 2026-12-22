package io.github.svene.jhtml.translator;

/** A template that cannot be translated, and the line where the unfinished part starts. */
public class TemplateException extends RuntimeException {
	private final int line;

	TemplateException(int line, String message) {
		super(message);
		this.line = line;
	}

	public int line() { return line; }
}
