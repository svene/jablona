package io.github.svene.jablona.intellij;

import static io.github.svene.jablona.intellij.JablonaTokens.*;

import com.intellij.lang.ASTNode;
import com.intellij.lang.Language;
import com.intellij.lang.html.HTMLLanguage;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.lang.injection.MultiHostInjector;
import com.intellij.lang.injection.MultiHostRegistrar;
import com.intellij.lang.java.JavaLanguage;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.tree.IElementType;
import io.github.svene.jablona.Html.Kind;
import io.github.svene.jablona.translator.HtmlContext;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Shows IntelliJ a .jablona file as one Java class, in which every template is the call chain that the Translator makes of
 * it, and each template as an HTML document of its own. The Java parts stay in one class, so a lambda parameter or an
 * import is known in every ${…}, however deeply nested.
 */
public final class JablonaInjector implements MultiHostInjector {
	/** Stands for a ${…} in the HTML. */
	private static final String VALUE = "x";

	/** A range of a host, and the text that is not in the file but belongs before it. */
	record Piece(String prefix, JablonaHost host, TextRange range) { }

	static final class View {
		final List<Piece> pieces = new ArrayList<>();
		private final StringBuilder glue = new StringBuilder();

		void add(JablonaHost host, TextRange range) {
			pieces.add(new Piece(glue.toString(), host, range));
			glue.setLength(0);
		}
		String suffix() { return glue.toString(); }
	}

	record Views(View java, List<View> html) { }

	/** The Java around the current token: the file, or a ${…}. Templates in it start in this context. */
	private record Place(HtmlContext context, Kind kind) { }

	static Views views(PsiFile file) {
		var java = new View();
		var html = new ArrayList<View>();
		var open = new ArrayDeque<View>();       // the templates around the current token
		var closing = new ArrayDeque<String>();  // what ends each open template and expression in Java
		var contexts = new ArrayDeque<HtmlContext>();  // of the open templates
		var places = new ArrayDeque<Place>();
		places.push(new Place(new HtmlContext(), Kind.TEXT));
		for (PsiElement child = file.getFirstChild(); child != null; child = child.getNextSibling()) {
			if (!(child instanceof JablonaHost host)) continue;
			for (ASTNode token = host.getNode().getFirstChildNode(); token != null; token = token.getTreeNext()) {
				var type = token.getElementType();
				int start = token.getStartOffsetInParent(), end = start + token.getTextLength();
				if (type == JAVA) java.add(host, new TextRange(start, end));
				else if (type == HTML) {
					open.element().add(host, new TextRange(start, end));
					contexts.element().source(token.getText());
				}
				else if (type == TEMPLATE_START) {
					java.glue.append(HtmlContext.begin(places.element().kind));
					contexts.push(places.element().context.copy());
					closing.push(".end()");
					var template = new View();
					open.push(template);
					html.add(template);
					// html``: a place to type into
					if (follows(token, TEMPLATE_END)) template.add(host, new TextRange(end, end));
				}
				else if (type == EXPRESSION_START) {
					var context = contexts.element();
					var nested = context.copy();
					// Where the translator refuses a value, the build reports it; here it counts as text.
					var value = context.value();
					places.push(new Place(nested, value.kind()));
					java.glue.append(value.call());
					closing.push(")");
					open.element().glue.append(VALUE);
					if (follows(token, EXPRESSION_END)) java.add(host, new TextRange(end, end));
				}
				else {
					java.glue.append(closing.pop());
					if (type == TEMPLATE_END) { open.pop(); contexts.pop(); }
					else places.pop();
				}
			}
		}
		closing.forEach(java.glue::append);
		return new Views(java, html);
	}

	private static boolean follows(ASTNode token, IElementType type) {
		return token.getTreeNext() != null && token.getTreeNext().getElementType() == type;
	}

	@Override
	public void getLanguagesToInject(MultiHostRegistrar registrar, PsiElement context) {
		if (!(context instanceof JablonaHost host)) return;
		var views = views(host.getContainingFile());
		if (host.getNode().getElementType() == JAVA_HOST) {
			if (holds(views.java, host)) inject(registrar, JavaLanguage.INSTANCE, views.java);
			return;
		}
		for (View template : views.html) {
			if (!holds(template, host)) continue;
			inject(registrar, HTMLLanguage.INSTANCE, template);
			// A fragment with placeholders: highlight it, but do not report what only looks wrong because of them.
			registrar.putInjectedFileUserData(InjectedLanguageManager.FRANKENSTEIN_INJECTION, true);
		}
	}

	private static boolean holds(View view, JablonaHost host) { return view.pieces.stream().anyMatch(p -> p.host == host); }

	private static void inject(MultiHostRegistrar registrar, Language language, View view) {
		registrar.startInjecting(language);
		for (int i = 0; i < view.pieces.size(); i++) {
			var piece = view.pieces.get(i);
			String suffix = i == view.pieces.size() - 1 ? view.suffix() : null;
			registrar.addPlace(piece.prefix, suffix, piece.host, piece.range);
		}
		registrar.doneInjecting();
	}

	@Override public List<Class<? extends PsiElement>> elementsToInjectIn() { return List.of(JablonaHost.class); }
}
