package example;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.svene.jablona.Html;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Html as the result of a resource method gives the same response as its text. */
@QuarkusTest
class HtmlResponseTest {
	private static final Html PAGE = Html.raw("<p>é “😀”</p>".repeat(20_000));

	@Path("/html-response")
	public static class Pages {
		@GET @Path("string") @Produces(MediaType.TEXT_HTML) public String string() { return PAGE.value(); }
		@GET @Path("html") @Produces(MediaType.TEXT_HTML) public Html html() { return PAGE; }
		@GET @Path("charset") @Produces(MediaType.TEXT_HTML + ";charset=UTF-8") public Html charset() { return PAGE; }
		@GET @Path("uni") @Produces(MediaType.TEXT_HTML) public Uni<Html> uni() { return Uni.createFrom().item(PAGE); }
		@GET @Path("rest-response") @Produces(MediaType.TEXT_HTML) public RestResponse<Html> restResponse() { return RestResponse.ok(PAGE); }
		@GET @Path("response") public jakarta.ws.rs.core.Response response() { return jakarta.ws.rs.core.Response.ok(PAGE).build(); }
		@GET @Path("no-produces") public Html noProduces() { return PAGE; }
		@GET @Path("null") @Produces(MediaType.TEXT_HTML) public Html none() { return null; }
	}

	private static Response get(String path) { return given().get("/html-response/" + path); }

	@ParameterizedTest
	@ValueSource(strings = {"html", "charset", "uni", "rest-response", "response", "no-produces"})
	void sameAsAString(String path) {
		var expected = get("string");
		var actual = get(path);
		assertThat(actual.statusCode()).isEqualTo(200);
		assertThat(actual.headers().asList()).extracting(Object::toString).containsExactlyInAnyOrderElementsOf(expected.headers().asList().stream().map(Object::toString).toList());
		assertThat(actual.asByteArray()).isEqualTo(expected.asByteArray());
	}

	@Test void nullIsNoContent() { assertThat(get("null").statusCode()).isEqualTo(204); }
}
