// The originals: people page of 2026-03-15_hypermedia-quarkus-graalvm-hono-demo, shop of
// 2026-07-26_quarkus-hexagon-demo-mm-per-tech, kitchen orders after the tta Scaffolder. Only the imports are replaced.
import {html} from "hono/html";

type HtmlResult = ReturnType<typeof html>;
type PersonPageModel = any; type PersonTableModel = any; type PersonTableRowModel = any;
type ShopPageVM = any; type ShopProductsVM = any; type ProductRowVM = any;
const personActionUrls = {Delete: {url: () => "/delete"}};
const personRoutes = {
	PersonTable: {url: () => "/uiroute/PersonTable"},
	PersonDetails: {url: (id: number) => `/uiroute/PersonDetails?id=${id}`},
};
const t = (code: string, p?: any) => p ? `[${code} ${p.quantity} ${p.item}]` : `[${code}]`;
const nameUrl = (name: string) => `/ui/${name}`;

export const Layout = (content: HtmlResult): HtmlResult => html`
	<html lang="en" x-data="$store.darkMode" x-bind:data-theme="theme">
	<head>
		<meta charset="UTF-8"/>
		<title>People Admin Application</title>
		<link rel="icon" href="data:image/svg+xml,<svg xmlns=%22http://www.w3.org/2000/svg%22 viewBox=%220 0 100 100%22><text y=%22.9em%22 font-size=%2290%22>🎯</text></svg>"/>
		<link rel="stylesheet" href="/css/bulma/1.0.4/bulma.min.css"/>
		<script src="/js/htmx.org/4.0.0/htmx.js"></script>
		<script src="/js/hyperscript.org/0.9.93/_hyperscript.js"></script>
		<script defer src="/js/main.js"></script>
		<script defer src="/js/dev.js"></script>
		<script defer src="/js/alpinejs/3.16.3/cdn.min.js"></script>
		<link href="https://fonts.googleapis.com/icon?family=Material+Icons" rel="stylesheet"/>
		<script>
			//htmx.logAll();
		</script>
	</head>
	<body>
	<section class="hero is-link">
		<div class="hero-body">
			<nav class="level">
				<div class="level-left">
					<p class="title">People Admin Application</p>
				</div>
				<div class="level-right">
					<button x-on:click="$store.darkMode.toggle()">
						<span class="icon"><i class="material-icons" x-text="icon"></i></span>
					</button>
				</div>
			</nav>
		</div>
	</section>

	${content}
	</body>
	</html>
`;

export const PersonTable = (vm: PersonTableModel): HtmlResult => html`
	<div id="result-table">
		<table class="table">
			<thead>
			<tr>
				<td colspan="5">
					<form id="bulkDeleteForm" hx-delete="${personActionUrls.Delete.url()}">
						<button type="submit" class="button">
							<span class="icon"><i class="material-icons">delete</i></span>
							<span>Delete</span>
						</button>
					</form>
				</td>
			</tr>
			<tr>
				<th></th>
				<th>Firstname</th>
				<th>Lastname</th>
				<th>Street</th>
				<th></th>
			</tr>
			</thead>
			<tbody>
			${vm.people.map((it) => PersonRow(it))}
			</tbody>
		</table>
		<div>${vm.people.length} of total ${vm.total}</div>

	</div>
`;

// htmx 4 only wires up hx-trigger on elements that also carry an action
// attribute (hx-get/post/etc); a bare "click consume" on the checkbox cell
// would silently never run, so use hx-on:click to stop the checkbox click
// from also triggering the row's own click-to-expand handler.
export const PersonRow = (vm: PersonTableRowModel): HtmlResult => html`
	<tr
		id="row-${vm.id}"
		style="cursor: pointer"
		hx-trigger="click"
		hx-target="this"
		hx-swap="outerHTML"
		hx-get="${personRoutes.PersonDetails.url(vm.id)}"
	>
		<td hx-on:click="event.stopPropagation()">
			<input type="checkbox" name="selection" value="${vm.id}" form="bulkDeleteForm"></input>
		</td>
		<td>${vm.firstName}</td>
		<td>${vm.lastName}</td>
		<td>${vm.streetName}</td>
		<td><span class="icon"><i class="material-icons">arrow_drop_down</i></span></td>
	</tr>
`;

export const Page = (vm: PersonPageModel): HtmlResult => Layout(html`
	<div class="container mt-1">

		<div class="p-1 mt-1 area-border" style="min-height: 500px">
			<div class="field" data-testid="search-field">
				<label class="label">Search</label>
				<div class="control">
					<input
						class="input"
						type="search"
						name="search"
						placeholder="Search for firstname or lastname"
						hx-trigger="input changed delay:500ms"
						hx-get="${personRoutes.PersonTable.url()}"
						hx-target="#result-table"
					/>
				</div>
			</div>
			${PersonTable(vm.table)}
		</div>

	</div>
`);

// Checkout re-renders the whole page into #app (fresh after a purchase). #shop-cart is the request queue every pick
// and the checkout wait in (hx-sync "queue all"): a pick sent as the field loses focus to the Purchase button is
// processed before the checkout. It is outside #shop-products, whose own re-fetches replace each other.
export const ShopPage = (vm: ShopPageVM): HtmlResult => html`
	<div id="shop-cart">
		<div id="shop-products" hx-get="/shop/inventory-fragment" hx-trigger="inventoryChanged from:body" hx-sync="this:replace" hx-swap="innerMorph">
			${ShopProducts(vm.shop)}
		</div>
	</div>
`;

// Re-fetched on every inventoryChanged event - pushed by the shell's SSE stream (/inventory/events), and triggered by
// each pick's response - and morphed into #shop-products: rows are matched by id, so new products appear, sold-out
// ones disappear. The quantities come from the cart on the server, so an expired cart shows empty fields again.
// No <form>: htmx would post every field of an enclosing form with each pick.
export const ShopProducts = (vm: ShopProductsVM): HtmlResult => html`
	${vm.expired ? html`
		<div class="notification is-warning is-light" id="cart-expired">
			Your reservation expired - the products are back in stock.
		</div>` : ''}
	${vm.products.length === 0
		? html`<p class="has-text-grey"><em>No products available to purchase right now.</em></p>`
		: html`
			<!-- Typing keeps the cart alive (at most one touch a minute); the quantity is reserved when the field is left. -->
			<table class="table is-fullwidth is-striped" id="shop-table" hx-post="/shop/cart/touch" hx-trigger="input throttle:60s" hx-swap="none">
				<thead>
				<tr><th>Name</th><th>Type</th><th title="What you can get: left in stock plus what is in your cart">Available</th><th>Qty to buy</th></tr>
				</thead>
				<tbody>
				${vm.products.map(CartRow)}
				</tbody>
			</table>
			<div class="field is-grouped">
				<div class="control"><button class="button is-link" type="button" id="shop-purchase-btn"
					hx-post="/shop/checkout" hx-target="#app" hx-swap="innerHTML" hx-sync="#shop-cart:queue all"
					hx-live="this.disabled = q('.qty-input').some(i => !i.matches(':valid')) || !q('.qty-input').some(i => i.valueAsNumber > 0)">Purchase</button></div>
				<!-- Randomize fills 2-4 random rows with a quantity up to 10 (or what the row has), each reserved like a typed
				     one (the change event); the customer still clicks Purchase. Setting .value is invisible to hx-live,
				     hence the refresh. -->
				<div class="control"><button class="button is-light" type="button" id="shop-randomize-btn"
					hx-on:click="q('.qty-input').arr().sort(() => Math.random() - 0.5).slice(0, 2 + Math.floor(Math.random() * 3))
							.forEach(i => { i.value = 1 + Math.floor(Math.random() * Math.min(+i.max, 10)); i.dispatchEvent(new Event('change', {bubbles: true})); });
						htmx.live.refresh()">Randomize (dev)</button></div>
				<div class="control"><span class="button is-static" id="shop-cart-summary"
					hx-live="this.textContent = q('.qty-input').filter(i => i.valueAsNumber > 0).length + ' products, ' + q('.qty-input').reduce((n, i) => n + (i.valueAsNumber || 0), 0) + ' items'"></span></div>
			</div>`}
`;

// Name+type is the product key. The input always has a value attribute - what the cart holds, "" if nothing: a morph
// sets the value of an input only when that attribute changed, and never of the focused one, so a field being typed
// in keeps its input, while the others show what was reserved (or nothing, after an expiry). Leaving the field picks:
// the server reserves at most what is there. `max` is what this customer can get; hx-live flags the input via :valid
// (also catches negatives and fractions). UX only - the server re-checks.
const CartRow = (p: ProductRowVM): HtmlResult => html`
	<tr id="row-${p.name}-${p.type}">
		<td>${p.name}</td>
		<td>${p.type}</td>
		<td>${p.availableAmount}</td>
		<td>
			<input type="number" name="quantity" class="input qty-input" min="0" max="${p.availableAmount}" style="width:100px"
				value="${p.quantity ?? ''}" hx-post="/shop/cart/pick" hx-vals='${JSON.stringify({productName: p.name})}'
				hx-swap="none" hx-sync="#shop-cart:queue all"
				hx-live="class.toggle('is-danger', !this.matches(':valid'))">
			${p.hint ? html`<p class="help is-danger cart-hint">${p.hint}</p>` : ''}
		</td>
	</tr>
`;

export const KitchenOrders = (vm: any) => html`
	<div id="kitchen-orders" class="box" hx-get="${nameUrl("KitchenOrders")}" hx-trigger="${"OrderPlaced"} from:body, ${"GuestsLeft"} from:body" hx-swap="outerMorph">
		${vm.items.length
			? html`
				<table class="table is-fullwidth is-striped">
					<thead><tr><th>${t("order.kitchen.table")}</th><th>${t("order.kitchen.item")}</th><th>${t("order.kitchen.status")}</th></tr></thead>
					<tbody>
						${vm.items.map((line: any) => html`
							<tr id="kitchen-order-${line.id}"><td>${line.table}</td><td>${t("order.kitchen.line", {quantity: line.quantity, item: line.item})}</td><td>${t(line.status)}</td></tr>
						`)}
					</tbody>
				</table>
			`
			: html`<p class="has-text-grey">${t("order.kitchen.empty")}</p>`}
	</div>
`;
