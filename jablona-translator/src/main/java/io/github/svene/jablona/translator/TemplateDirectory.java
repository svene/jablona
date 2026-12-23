package io.github.svene.jablona.translator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Translates every .jablona file below a source directory. */
public final class TemplateDirectory {
	public static final String EXTENSION = "jablona";

	private TemplateDirectory() { }

	/**
	 * Brings {@code target}, which holds nothing else, up to date with {@code source}: writes only what changed, so the build stays
	 * incremental, and deletes the class of a template that is gone.
	 * <p>
	 * A template that cannot be translated gets a class that does not compile and names the mistake. Quarkus dev mode
	 * only logs a failed translation, and would go on serving the old page.
	 *
	 * @return whether a file was written or deleted
	 * @throws TemplateSyntaxException naming file and line
	 */
	public static boolean translate(Path source, Path target) throws IOException {
		boolean changed = false;
		TemplateSyntaxException error = null;
		Set<Path> current = new HashSet<>();
		for (Path template : files(source, "." + EXTENSION)) {
			String name = source.relativize(template).toString();
			Path java = target.resolve(name.substring(0, name.length() - EXTENSION.length()) + "java");
			current.add(java);
			String translated;
			try {
				translated = Translator.translate(Files.readString(template));
			} catch (TemplateException e) {
				if (error == null) error = new TemplateSyntaxException(template + ":" + e.line() + ": " + e.getMessage(), e);
				translated = "\n".repeat(e.line() - 1) + "Template error: " + e.getMessage() + " (" + name + ":" + e.line() + ")\n";
			}
			if (!Files.exists(java) || !Files.readString(java).equals(translated)) {
				Files.createDirectories(java.getParent());
				Files.writeString(java, translated);
				changed = true;
			}
		}
		for (Path java : files(target, ".java")) {
			if (!current.contains(java)) {
				Files.delete(java);
				changed = true;
			}
		}
		if (error != null) throw error;
		return changed;
	}

	private static List<Path> files(Path directory, String suffix) throws IOException {
		if (!Files.isDirectory(directory)) return List.of();
		try (var files = Files.walk(directory)) {
			return files.filter(f -> f.toString().endsWith(suffix)).sorted().toList();
		}
	}

	/** Its message starts with {@code file:line:}. */
	public static class TemplateSyntaxException extends RuntimeException {
		TemplateSyntaxException(String message, Throwable cause) { super(message, cause); }
	}
}
