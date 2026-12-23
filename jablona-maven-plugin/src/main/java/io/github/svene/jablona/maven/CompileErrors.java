package io.github.svene.jablona.maven;

import io.github.svene.jablona.translator.TemplateDirectory;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.maven.execution.ExecutionEvent;
import org.apache.maven.execution.ExecutionListener;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojoExecutionException;
import org.apache.maven.plugin.logging.Log;

/**
 * Repeats javac's errors in translated templates with the name of the template. javac can only name the .java file: it has
 * no #line, and a javac plugin gets at the errors only with --add-exports for the whole Maven process.
 */
record CompileErrors(File sourceDirectory, File outputDirectory) {
	/** Reports them right after a goal has failed, until the end of the build. */
	void reportTo(Log log, MavenSession session) {
		var request = session.getRequest();
		synchronized (request) {
			var listener = request.getExecutionListener();
			if (listener != null) request.setExecutionListener(reporting(listener, log));
		}
	}

	private ExecutionListener reporting(ExecutionListener listener, Log log) {
		return (ExecutionListener) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{ExecutionListener.class}, (_, method, arguments) -> {
			Object result;
			try {
				result = method.invoke(listener, arguments);
			} catch (InvocationTargetException e) {
				throw e.getCause();
			}
			if (method.getName().equals("mojoFailed")) inTemplates(messages(((ExecutionEvent) arguments[0]).getException())).forEach(log::error);
			return result;
		});
	}

	/** maven-compiler-plugin puts javac's errors into the long message. */
	private static String messages(Throwable failure) {
		for (var e = failure; e != null; e = e.getCause()) {
			if (e instanceof AbstractMojoExecutionException mojo && mojo.getLongMessage() != null) return mojo.getLongMessage();
		}
		return "";
	}

	/** {@code X.java:[line,column] message} in the output directory as {@code X.jablona:line: message}. The column is only right in the .java file. */
	List<String> inTemplates(String messages) {
		var error = Pattern.compile("^" + Pattern.quote(outputDirectory + File.separator) + "(.+)\\.java:\\[(\\d+),\\d+] (.*)$", Pattern.MULTILINE);
		return error.matcher(messages).results()
			.map(e -> new File(sourceDirectory, e.group(1) + "." + TemplateDirectory.EXTENSION) + ":" + e.group(2) + ": " + e.group(3))
			.distinct().toList();
	}
}
