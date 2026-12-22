package example.people;

import java.util.List;

public record PeopleVM(String search, List<PersonVM> people, int total) {
	public record PersonVM(int id, String firstName, String lastName) {}
}
