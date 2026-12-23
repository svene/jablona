package io.github.svene.jablona.intellij;

import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.java.codeserver.highlighting.JavaErrorCollector;
import com.intellij.java.codeserver.highlighting.errors.JavaCompilationError;
import com.intellij.java.codeserver.highlighting.errors.JavaErrorHighlightType;
import com.intellij.java.codeserver.highlighting.errors.JavaErrorKinds;
import com.intellij.lang.annotation.AnnotationHolder;
import com.intellij.lang.annotation.Annotator;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.SyntaxTraverser;
import java.util.ArrayList;

/** Reports Java errors in templates. IntelliJ has the check, but does not run it on injected Java. */
public final class JablonaJavaErrors implements Annotator {
	@Override
	public void annotate(PsiElement element, AnnotationHolder holder) {
		if (!(element instanceof PsiJavaFile java)) return;
		var top = InjectedLanguageManager.getInstance(java.getProject()).getTopLevelFile(java);
		if (!(top instanceof JablonaParserDefinition.JablonaFile)) return;
		var errors = new ArrayList<JavaCompilationError<?, ?>>();
		var collector = new JavaErrorCollector(java, errors::add);
		SyntaxTraverser.psiTraverser(java).forEach(collector::processElement);
		for (var error : errors) {
			if (isRealError(error, java) && errors.stream().noneMatch(e -> causes(e, error))) report(error, holder);
		}
	}

	private static boolean isRealError(JavaCompilationError<?, ?> error, PsiJavaFile java) {
		// The class that the build generates from this template is not a second one.
		if (error.kind() == JavaErrorKinds.CLASS_DUPLICATE || error.kind() == JavaErrorKinds.CLASS_DUPLICATE_IN_OTHER_FILE) return false;
		// Classes declared in the template are not in the module's index, but the template itself may use them.
		boolean inaccessible = error.kind() == JavaErrorKinds.TYPE_INACCESSIBLE || error.kind() == JavaErrorKinds.CLASS_NOT_ACCESSIBLE;
		return !(inaccessible && error.context() instanceof PsiClass type && type.getContainingFile() == java);
	}

	/** An unknown name makes the calls around it wrong, too; only the name is worth reporting. */
	private static boolean causes(JavaCompilationError<?, ?> cause, JavaCompilationError<?, ?> error) {
		return cause != error && cause.highlightType() == JavaErrorHighlightType.WRONG_REF
			&& error.range().contains(cause.range()) && !error.range().equals(cause.range());
	}

	private static void report(JavaCompilationError<?, ?> error, AnnotationHolder holder) {
		var annotation = holder.newAnnotation(HighlightSeverity.ERROR, error.description()).range(error.range());
		if (error.highlightType() == JavaErrorHighlightType.WRONG_REF) annotation = annotation.highlightType(ProblemHighlightType.LIKE_UNKNOWN_SYMBOL);
		annotation.create();
	}
}
