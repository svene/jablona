// Renders the templates with Hono into the golden files: npm run golden. The data is that of HonoComparisonTest.
import {writeFileSync} from "node:fs";
import {KitchenOrders, Page, ShopPage} from "./templates.ts";

const evil = "O'Neil <b>&\"x\"</b> {} ${x} `y` \\n é🎯";
const write = (name: string, html: unknown) =>
	writeFileSync(new URL(`../src/test/resources/golden/${name}.html`, import.meta.url), String(html));

write("people", Page({table: {total: 1234, people: [
	{id: 1, firstName: "Ann", lastName: evil, streetName: "Main"},
	{id: 2, firstName: "Bob", lastName: null, streetName: "Side"},
]}}));
write("shop", ShopPage({shop: {expired: true, products: [
	{name: "Milk", type: "FOOD", availableAmount: 3, quantity: 2, hint: "Only 3 left"},
	{name: evil, type: "X", availableAmount: 0, quantity: null, hint: null},
]}}));
write("shop-empty", ShopPage({shop: {expired: false, products: []}}));
write("kitchen", KitchenOrders({items: [
	{id: 1, table: 4, quantity: 2, item: evil, status: "sent"},
	{id: 2, table: 5, quantity: 1, item: "Pasta", status: "served"},
]}));
write("kitchen-empty", KitchenOrders({items: []}));
