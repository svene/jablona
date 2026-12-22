package example;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

@QuarkusTest
class PeopleTest {
	@Test
	void allPeople() {
		given().get("/people").then().statusCode(200).contentType("text/html")
			.body(containsString("<td>O&#39;Brien</td>"), containsString("3 of 3"));
	}

	@Test
	void searchTextIsEscaped() {
		given().queryParam("search", "<script>").get("/people").then().statusCode(200)
			.body(containsString("“&lt;script&gt;”"), not(containsString("<script>")));
	}
}
