package io.github.svene.jablona.translator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TemplateDirectoryTest {
	@TempDir Path source;
	@TempDir Path target;

	@Test
	void writesOnlyChangesAndDeletesWhatIsGone() throws IOException {
		Path template = Files.createDirectories(source.resolve("a/b")).resolve("X.jablona");
		Files.writeString(template, "class X {}");
		Files.writeString(source.resolve("Y.java"), "class Y {}");

		assertThat(TemplateDirectory.translate(source, target)).isTrue();
		assertThat(target.resolve("a/b/X.java")).hasContent("class X {}");
		assertThat(target.resolve("Y.java")).doesNotExist();
		assertThat(TemplateDirectory.translate(source, target)).isFalse();

		Files.delete(template);
		assertThat(TemplateDirectory.translate(source, target)).isTrue();
		assertThat(target.resolve("a/b/X.java")).doesNotExist();
	}

	@Test
	void anErrorNamesFileAndLine() throws IOException {
		Path template = Files.writeString(source.resolve("X.jablona"), "\nhtml`");
		assertThatThrownBy(() -> TemplateDirectory.translate(source, target)).hasMessage(template + ":2: html` is never closed");
		assertThat(target.resolve("X.java")).hasContent("\nTemplate error: html` is never closed (X.jablona:2)\n");

		Files.writeString(template, "class X {}");
		assertThat(TemplateDirectory.translate(source, target)).isTrue();
		assertThat(target.resolve("X.java")).hasContent("class X {}");
	}
}
