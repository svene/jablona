package io.github.svene.jhtml.maven;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import org.junit.jupiter.api.Test;

class CompileErrorsTest {
	private final File source = new File("/p/src/main/java"), output = new File("/p/target/generated-sources/jhtml");
	private final CompileErrors errors = new CompileErrors(source, output);

	@Test
	void anErrorInATemplateNamesTheTemplate() {
		assertThat(errors.inTemplates(output + "/a/b/X.java:[24,12] cannot find symbol\n  symbol:   method fristName()\n"))
			.containsExactly(source + "/a/b/X.jhtml:24: cannot find symbol");
	}

	@Test
	void otherErrorsAreLeftOut() {
		assertThat(errors.inTemplates("/p/src/main/java/a/Y.java:[1,2] ';' expected\n/q/target/generated-sources/jhtml/X.java:[1,2] ';' expected")).isEmpty();
	}
}
