package io.github.svene.jablona.maven;

import io.github.svene.jablona.translator.TemplateDirectory;
import java.io.File;
import java.io.IOException;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

/** Translates the .jablona templates to Java before the compiler runs, and names the template in its errors. */
@Mojo(name = "translate", defaultPhase = LifecyclePhase.GENERATE_SOURCES, threadSafe = true)
public class TranslateMojo extends AbstractMojo {
	@Parameter(defaultValue = "${project}", readonly = true)
	private MavenProject project;

	@Parameter(defaultValue = "${session}", readonly = true)
	private MavenSession session;

	/** Where the templates are: by default next to the Java classes. */
	@Parameter(defaultValue = "${project.basedir}/src/main/java")
	private File sourceDirectory;

	/** Holds only translated templates. The Quarkus extension relies on the default. */
	@Parameter(defaultValue = "${project.build.directory}/generated-sources/jablona")
	private File outputDirectory;

	@Override
	public void execute() throws MojoExecutionException, MojoFailureException {
		try {
			TemplateDirectory.translate(sourceDirectory.toPath(), outputDirectory.toPath());
		} catch (TemplateDirectory.TemplateSyntaxException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoExecutionException("Cannot translate the templates in " + sourceDirectory, e);
		}
		project.addCompileSourceRoot(outputDirectory.getPath());
		new CompileErrors(sourceDirectory, outputDirectory).reportTo(getLog(), session);
	}
}
