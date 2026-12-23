package example.people;

import example.people.PeopleVM.PersonVM;
import io.github.svene.jablona.Html;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import java.util.List;

@Path("/people")
public class PeopleResource {
	private static final List<PersonVM> PEOPLE = List.of(
		new PersonVM(1, "Ada", "Lovelace"), new PersonVM(2, "Grace", "Hopper"), new PersonVM(3, "Conan", "O'Brien"));

	@GET
	@Produces(MediaType.TEXT_HTML + ";charset=UTF-8")
	public Html people(@QueryParam("search") @DefaultValue("") String search) {
		var found = PEOPLE.stream()
			.filter(p -> (p.firstName() + " " + p.lastName()).toLowerCase().contains(search.toLowerCase())).toList();
		return PeoplePage.page(new PeopleVM(search, found, PEOPLE.size()));
	}
}
