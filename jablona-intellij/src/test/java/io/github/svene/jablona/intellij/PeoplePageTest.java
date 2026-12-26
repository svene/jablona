package io.github.svene.jablona.intellij;

import com.intellij.codeInspection.htmlInspections.HtmlUnknownAttributeInspection;
import com.intellij.codeInspection.htmlInspections.HtmlUnknownTagInspection;
import com.intellij.codeInspection.htmlInspections.HtmlWrongAttributeValueInspection;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.psi.PsiClass;
import com.intellij.testFramework.fixtures.CompletionAutoPopupTester;
import com.intellij.testFramework.fixtures.impl.CodeInsightTestFixtureImpl;
import com.intellij.util.ArrayUtilRt;
import io.github.svene.jablona.translator.Translator;
import java.util.List;

/** What the prototype has to show: is a template edited as comfortably as a Java class? */
public class PeoplePageTest extends JablonaTestCase {
	private List<String> completions() {
		myFixture.completeBasic();
		var found = myFixture.getLookupElementStrings();
		return found == null ? List.of() : found;
	}
	private List<String> errors() { return problems(HighlightSeverity.ERROR); }
	private List<String> problems(HighlightSeverity atLeast) {
		return CodeInsightTestFixtureImpl.instantiateAndRun(template(), editor(), ArrayUtilRt.EMPTY_INT_ARRAY, false).stream()
			.filter(h -> h.getSeverity().compareTo(atLeast) >= 0).map(h -> h.getText() + ": " + h.getDescription()).toList();
	}
	private PsiClass vm() { return myFixture.findClass("example.people.PeopleVM"); }

	public void testCompletionAfterVm() throws Exception {
		open("of ${vm.total()}", "of ${vm.<caret>}");
		assertContainsElements(completions(), "people", "search", "total");
	}

	public void testCompletionInAnAttribute() throws Exception {
		open("value=\"${vm.search()}\"", "value=\"${vm.<caret>}\"");
		assertContainsElements(completions(), "people", "search", "total");
	}

	public void testCompletionInAnEmptyExpression() throws Exception {
		open("of ${vm.total()}", "of ${<caret>}");
		assertContainsElements(completions(), "vm", "row");
	}

	public void testCompletionOnTheLambdaParameterInANestedTemplate() throws Exception {
		open("person -> row(person)", "person -> row(person.<caret>)");
		assertContainsElements(completions(), "id", "firstName", "lastName");
	}

	public void testCompletionOnTheLambdaParameterInATemplateInTheLambda() throws Exception {
		open("person -> row(person)", "person -> html`<tr><td>${person.<caret>}</td></tr>`");
		assertContainsElements(completions(), "id", "firstName", "lastName");
	}

	public void testChoosingACompletionInsertsIt() throws Exception {
		open("of ${vm.total()}", "of ${vm.tot<caret>}");
		myFixture.completeBasic();
		assertEquals(page(), text());
	}

	public void testCompletionPopsUpWhileTyping() throws Throwable {
		open("of ${vm.total()}", "of ${vm<caret>}");
		var tester = new CompletionAutoPopupTester(myFixture);
		tester.runWithAutoPopupEnabled(() -> {
			tester.typeWithPauses(".");
			assertNotNull("no popup", tester.getLookup());
			assertContainsElements(tester.getLookup().getItems().stream().map(i -> i.getLookupString()).toList(), "people", "search", "total");
		});
	}
	@Override protected boolean runInDispatchThread() { return !getName().equals("testCompletionPopsUpWhileTyping"); }

	public void testTheUnchangedPageHasNoErrors() throws Exception {
		open("vm", "vm");
		assertEmpty(errors());
	}

	public void testAMisspelledComponentIsAnError() throws Exception {
		open("${person.firstName()}", "${person.fristName()}");
		var errors = errors();
		assertSize(1, errors);
		assertTrue(errors.toString(), errors.getFirst().startsWith("fristName: "));
	}

	public void testAMisspelledComponentInANestedTemplateIsAnError() throws Exception {
		open("person -> row(person)", "person -> html`<b>${person.fristName()}</b>`");
		var errors = errors();
		assertSize(1, errors);
		assertTrue(errors.toString(), errors.getFirst().startsWith("fristName: "));
	}

	public void testAWrongArgumentTypeIsAnError() throws Exception {
		open("person -> row(person)", "person -> row(vm)");
		assertNotEmpty(errors());
	}

	public void testATemplateWhereAnotherTypeBelongsIsAnError() throws Exception {
		open("person -> row(person)", "person -> row(html`<b>${person.id()}</b>`)");
		assertNotEmpty(errors());
	}

	public void testTextInCodeIsAnError() throws Exception {
		open("<h1>People</h1>", "<h1 onclick=\"f(${vm.search()})\">People</h1>");
		assertNotEmpty(errors());
	}

	public void testValuesInCodeAndInATagAreNoError() throws Exception {
		open("<h1>People</h1>", "<h1 onclick=\"f('${vm.search()}', ${vm.total()})\" ${Html.attr(\"title\", vm.search())}>People</h1>");
		assertEmpty(errors());
	}

	/** In the HTML an x stands for each ${…}: no type, no method, and in the rect a second attribute x. */
	public void testPlaceholdersAreNoHtmlProblems() throws Exception {
		myFixture.enableInspections(new HtmlWrongAttributeValueInspection(), new HtmlUnknownAttributeInspection(), new HtmlUnknownTagInspection());
		open("<h1>People</h1>", """
			<form method="${vm.search()}" ${Html.attr("title", vm.search())}>
				<input type="${vm.search()}" maxlength="${vm.total()}">
			</form>
			<svg><rect x="1" y="1" ${Html.attr("id", vm.search())}/></svg>""");
		assertEmpty(problems(HighlightSeverity.WEAK_WARNING));
	}

	public void testTheTemplatesOfTheComparisonHaveNoErrors() throws Exception {
		var file = myFixture.addFileToProject("comparison/Templates.jablona", repo("hono-comparison/src/main/java/comparison/Templates.jablona"));
		myFixture.configureFromExistingVirtualFile(file.getVirtualFile());
		assertEmpty(errors());
	}

	/** What a project looks like after a build: the generated class is a source, too. */
	private void addGenerated() throws Exception {
		myFixture.addFileToProject("example/people/PeoplePage.java", Translator.translate(page()));
	}

	public void testTheGeneratedClassIsNoError() throws Exception {
		addGenerated();
		open("vm", "vm");
		assertEmpty(errors());
	}

	public void testRenamingWithTheGeneratedClass() throws Exception {
		addGenerated();
		open("vm", "vm");
		myFixture.renameElement(vm().getRecordComponents()[1], "persons");
		assertEquals(page().replace("vm.people()", "vm.persons()"), text());
		assertEmpty(errors());
	}

	public void testRenamingAComponentOfPeopleVM() throws Exception {
		open("vm", "vm");
		myFixture.renameElement(vm().getRecordComponents()[1], "persons");
		assertEquals(page().replace("vm.people()", "vm.persons()"), text());
		assertTrue(vm().getText().contains("List<PersonVM> persons"));
	}

	public void testRenamingAComponentOfPersonVM() throws Exception {
		open("vm", "vm");
		myFixture.renameElement(vm().getInnerClasses()[0].getRecordComponents()[1], "givenName");
		assertEquals(page().replace("person.firstName()", "person.givenName()"), text());
	}

	public void testClosingAnExpression() throws Exception {
		open("<h1>People</h1>", "<h1><caret></h1>");
		myFixture.type("${");
		assertTrue(text().contains("<h1>${}</h1>"));
	}
}
