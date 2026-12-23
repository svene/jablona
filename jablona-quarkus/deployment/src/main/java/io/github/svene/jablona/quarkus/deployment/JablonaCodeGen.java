package io.github.svene.jablona.quarkus.deployment;

import io.github.svene.jablona.translator.TemplateDirectory;
import io.quarkus.bootstrap.prebuild.CodeGenException;
import io.quarkus.deployment.CodeGenContext;
import io.quarkus.deployment.CodeGenProvider;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Translates again whenever a template changed in dev mode, into the directory of jablona-maven-plugin, which makes it a
 * source directory of its module.
 * <p>
 * It does not use the directory Quarkus offers, context.outDir(). In dev mode that is one directory below the
 * application's target/generated-sources, registered as a source directory of every module: modules with templates
 * would delete each other's classes, and each class would be compiled into every module.
 */
public class JablonaCodeGen implements CodeGenProvider {
	/** Quarkus names its directory after this, so it must not be the plugin's "jablona". */
	@Override public String providerId() { return "jablona-quarkus"; }

	@Override public String[] inputExtensions() { return new String[]{TemplateDirectory.EXTENSION}; }

	/** src/main/java: templates sit next to the Java classes. */
	@Override public String inputDirectory() { return "java"; }

	@Override
	public boolean trigger(CodeGenContext context) throws CodeGenException {
		Path input = context.inputDir().toAbsolutePath().normalize();
		try {
			for (var module : context.applicationModel().getWorkspaceModules()) {
				if (input.equals(module.getModuleDir().toPath().toAbsolutePath().normalize().resolve("src/main/java"))) {
					return TemplateDirectory.translate(input, module.getBuildDir().toPath().resolve("generated-sources/jablona"));
				}
			}
			return false;
		} catch (TemplateDirectory.TemplateSyntaxException e) {
			throw new CodeGenException(e.getMessage(), e);
		} catch (IOException e) {
			throw new CodeGenException("Cannot translate the templates in " + input, e);
		}
	}
}
