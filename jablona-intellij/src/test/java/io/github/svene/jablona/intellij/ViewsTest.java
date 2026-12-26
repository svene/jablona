package io.github.svene.jablona.intellij;

import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.openapi.editor.markup.TextAttributes;
import com.intellij.openapi.editor.XmlHighlighterColors;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.psi.PsiErrorElement;
import com.intellij.psi.PsiFileFactory;
import com.intellij.psi.util.PsiTreeUtil;
import io.github.svene.jablona.translator.Translator;

/** The Java and the HTML that IntelliJ gets to see. */
public class ViewsTest extends JablonaTestCase {
	private String java(String template) {
		var file = PsiFileFactory.getInstance(getProject()).createFileFromText("a.jablona", JablonaFileType.INSTANCE, template);
		var view = JablonaInjector.views(file).java();
		var java = new StringBuilder();
		for (var piece : view.pieces) java.append(piece.prefix()).append(piece.range().substring(piece.host().getText()));
		return java + view.suffix();
	}

	/** Without the literals, which are the only thing the view leaves out. */
	private void sameAsTranslated(String template) {
		String translated = Translator.translate(template).replaceAll("\\.lit\\(\"(?:[^\"\\\\]|\\\\.)*\"\\)\\n*", "");
		assertEquals(translated.replaceAll("\\s+", " "), java(template).replaceAll("\\s+", " "));
	}

	public void testTheJavaIsWhatTheTranslatorMakes() throws Exception {
		sameAsTranslated(page());
		sameAsTranslated(repo("hono-comparison/src/main/java/comparison/Templates.jablona"));
		sameAsTranslated("a(html`${f(i -> { return '}'; }) /* } */}`, \"html`a`\", '`') // `\n");
		sameAsTranslated("html`\\`\\${a}${b}${html`${c}`}`");
		sameAsTranslated("html`<a href=\"${a}/${b}\" title='${c}' ${d} onclick=\"f('${e}', ${f})\" style=\"${g}\" hx-trigger=\"${h}[a==${i}]\" hx-vals='${j}'>${k}</a>`");
		sameAsTranslated("html`<a ${a ? html`href=\"${b}\"` : html``} title=\"${html`${c}`}\">${html`<script>${html`f('${d}')`}</script>${e}`}</a>` + html`${f}`");
	}

	public void testUnfinishedTemplatesAreNoFailure() throws Exception {
		String page = page();
		for (int i = 0; i < page.length(); i += 7) java(page.substring(0, i));
	}

	public void testATemplateIsOneHtmlDocument() throws Exception {
		open("vm", "vm");
		int h1 = template().getText().indexOf("<h1>");
		var injected = InjectedLanguageManager.getInstance(getProject()).findInjectedElementAt(template(), h1 + 1).getContainingFile();
		assertEquals("HTML", injected.getLanguage().getID());
		assertTrue(InjectedLanguageManager.getInstance(getProject()).isFrankensteinInjection(injected));
		assertTrue(injected.getText(), injected.getText().contains("value=\"x\" placeholder"));
		assertTrue(injected.getText().contains("</html>"));
		assertEmpty(PsiTreeUtil.findChildrenOfType(injected, PsiErrorElement.class));
	}

	public void testHtmlIsColouredAroundAnExpression() throws Exception {
		open("vm", "vm");
		var text = template().getText();
		assertColour(XmlHighlighterColors.HTML_TAG_NAME, text.indexOf("h1>People"));
		assertColour(XmlHighlighterColors.HTML_ATTRIBUTE_NAME, text.indexOf("placeholder="));
		assertColour(com.intellij.ide.highlighter.JavaHighlightingColors.KEYWORD, text.indexOf("static Html row"));
	}

	private void assertColour(com.intellij.openapi.editor.colors.TextAttributesKey key, int offset) {
		var scheme = EditorColorsManager.getInstance().getGlobalScheme();
		TextAttributes actual = editor().getHighlighter().createIterator(offset).getTextAttributes();
		assertEquals(scheme.getAttributes(key).getForegroundColor(), actual.getForegroundColor());
	}
}
