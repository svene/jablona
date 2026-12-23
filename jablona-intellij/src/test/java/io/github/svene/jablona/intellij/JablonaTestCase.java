package io.github.svene.jablona.intellij;

import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.roots.ModifiableRootModel;
import com.intellij.openapi.roots.ContentEntry;
import com.intellij.openapi.roots.LanguageLevelModuleExtension;
import com.intellij.openapi.projectRoots.JavaSdk;
import com.intellij.openapi.projectRoots.Sdk;
import com.intellij.pom.java.LanguageLevel;
import com.intellij.psi.PsiFile;
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.fixtures.DefaultLightProjectDescriptor;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** A project with the real Html, PeopleVM and PeoplePage.jablona of this repository. */
abstract class JablonaTestCase extends LightJavaCodeInsightFixtureTestCase {
	private static final Path REPO = Path.of(System.getProperty("jablona.repo"));
	private static final LightProjectDescriptor JAVA_25 = new DefaultLightProjectDescriptor() {
		@Override public Sdk getSdk() { return JavaSdk.getInstance().createJdk("test", System.getProperty("java.home"), false); }
		@Override public void configureModule(Module module, ModifiableRootModel model, ContentEntry entry) {
			model.getModuleExtension(LanguageLevelModuleExtension.class).setLanguageLevel(LanguageLevel.JDK_25);
		}
	};
	static final String PAGE = "example/people/PeoplePage.jablona";

	@Override protected LightProjectDescriptor getProjectDescriptor() { return JAVA_25; }

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		myFixture.addFileToProject("io/github/svene/jablona/Html.java", repo("jablona/src/main/java/io/github/svene/jablona/Html.java"));
		myFixture.addFileToProject("io/github/svene/jablona/AttributeRule.java", repo("jablona/src/main/java/io/github/svene/jablona/AttributeRule.java"));
		myFixture.addFileToProject("example/people/PeopleVM.java", repo("example/inbound-http/src/main/java/example/people/PeopleVM.java"));
	}

	static String repo(String path) throws IOException { return Files.readString(REPO.resolve(path)); }
	static String page() throws IOException { return repo("example/inbound-http/src/main/java/" + PAGE); }

	/** The template itself: the caret is always in injected code, so the fixture's own file and editor are the injected ones. */
	PsiFile template() { return InjectedLanguageManager.getInstance(getProject()).getTopLevelFile(myFixture.getFile()); }
	Editor editor() { return InjectedLanguageEditorUtil.getTopLevelEditor(myFixture.getEditor()); }
	String text() { return editor().getDocument().getText(); }

	/** Opens PeoplePage.jablona with `text` replaced; <caret> marks the caret. */
	void open(String text, String replacement) throws IOException {
		assertTrue(page().contains(text));
		// configureFromExistingVirtualFile reads the <caret> marker
		var file = myFixture.addFileToProject(PAGE, page().replace(text, replacement));
		myFixture.configureFromExistingVirtualFile(file.getVirtualFile());
	}
}
