package comparison;

import static org.assertj.core.api.Assertions.assertThat;

import comparison.Templates.*;
import io.github.svene.jablona.Html;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The golden files are Hono's output for the same data: see hono/golden.ts. */
class HonoComparisonTest {
	private static final String EVIL = "O'Neil <b>&\"x\"</b> {} ${x} `y` \\n é🎯";

	@Test
	void people() throws IOException {
		assertSame("people", Templates.Page(new PersonPageModel(new PersonTableModel(List.of(
			new PersonTableRowModel(1, "Ann", EVIL, "Main"),
			new PersonTableRowModel(2, "Bob", null, "Side")), 1234))));
	}

	@Test
	void shop() throws IOException {
		assertSame("shop", Templates.ShopPage(new ShopPageVM(new ShopProductsVM(List.of(
			new ProductRowVM("Milk", "FOOD", 3, 2, "Only 3 left"),
			new ProductRowVM(EVIL, "X", 0, null, null)), true))));
	}

	@Test
	void shopEmpty() throws IOException {
		assertSame("shop-empty", Templates.ShopPage(new ShopPageVM(new ShopProductsVM(List.of(), false))));
	}

	@Test
	void kitchen() throws IOException {
		assertSame("kitchen", Templates.KitchenOrders(new KitchenOrdersVM(List.of(
			new KitchenLine(1, 4, 2, EVIL, "sent"),
			new KitchenLine(2, 5, 1, "Pasta", "served")))));
	}

	@Test
	void kitchenEmpty() throws IOException {
		assertSame("kitchen-empty", Templates.KitchenOrders(new KitchenOrdersVM(List.of())));
	}

	private static void assertSame(String golden, Html html) throws IOException {
		try (var in = HonoComparisonTest.class.getResourceAsStream("/golden/" + golden + ".html")) {
			assertThat(html.value()).isEqualTo(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		}
	}
}
