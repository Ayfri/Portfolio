---
nav-title: Svelte 5 Class State
title: Svelte 5 State in Classes Simplifies My Code
description: How Svelte 5 `$state` in class fields made [Atom Clicker](https://github.com/Ayfri/Atom-Clicker) managers smaller and more maintainable.
keywords: svelte, svelte 5, state, classes, runes, typescript, atom clicker, svelte 5 runes tutorial, svelte state management, svelte class state pattern
date-created: 2026-02-05
date-modified: 2026-12-04
root: .layouts.ArticleLayout
image: /images/articles/svelte5-state-in-classes.webp
routeOverride: /articles/svelte5-state-in-classes/index
---

Svelte 5 lets you put [$state](https://svelte.dev/docs/svelte/$state) directly in class fields. In [Atom Clicker](https://github.com/Ayfri/Atom-Clicker), a Svelte 5 [incremental game](https://en.wikipedia.org/wiki/Incremental_game) where you build atoms, unlock realms and automate upgrades, that let me replace a pile of small store files with a few managers that read like plain [TypeScript](https://www.typescriptlang.org/). The game has a lot of state, so this is what I did and why it is easier to follow.

The docs worth reading first:

- [What are runes?](https://svelte.dev/docs/svelte/what-are-runes)
- [$state](https://svelte.dev/docs/svelte/$state)
- [.svelte.js and .svelte.ts files](https://svelte.dev/docs/svelte/svelte-js-files)

## The short version: class fields are now reactive

Svelte 5 does not proxy class instances. Instead, you declare reactive fields with `$state` inside the class.
The compiler turns those fields into getters and setters, so reads and writes stay plain:

- You write `this.atoms += 1` instead of `store.update(...)`.
- You keep all state and methods in one class, which makes features easier to find.
- You can still use [$derived](https://svelte.dev/docs/svelte/$derived) and [$effect](https://svelte.dev/docs/svelte/$effect) in the same class for computed values and side effects.

| | Svelte stores | `$state` in a class |
|---|---|---|
| Write | `atoms.update((v) => v - cost)` | `this.atoms -= cost` |
| Read in a component | `$atoms` | `gameManager.atoms` |
| Computed value | `derived([a, b], ...)` | `$derived` field |
| State and behavior | In separate files and functions | In one class |

## The commits that triggered the shift

These are the changes that introduced class-based state managers in Atom Clicker:

- [GameManager refactor](https://github.com/Ayfri/Atom-Clicker/commit/47445d087f2fb171be12c134ebe54a2c6ce00df8) consolidated scattered stores into one class.
- [AutoBuy, AutoUpgrade, Realm managers](https://github.com/Ayfri/Atom-Clicker/commit/cc1dcb6ba6185bb3d47cbe174c4b769e9e5ce82d) moved automation and UI state into classes.
- [Component updates](https://github.com/Ayfri/Atom-Clicker/commit/04204bbc55e57cf8e028d4071a3d1e0a0c889fb0) replaced `gameStore` usage with `gameManager`.
- [Currencies manager](https://github.com/Ayfri/Atom-Clicker/commit/f63326fc243dc6cb8cd4d35e24724b9159fa2284) simplified currency logic and iteration.

The managers became small, cohesive modules with their own state and behavior.

The snippets below are trimmed from the code as it was at the time of these commits. The repository has moved on since: the managers now live in `src/lib/helpers/managers/`, buildings are called generators, and the large records use `$state.raw`.

## Before/after: stores vs class state

Before, my state lived in scattered stores with helper functions. The shape below is a simplified example of the old [Svelte store](https://svelte.dev/docs/svelte/svelte-store) pattern:

```ts
import { derived, writable } from 'svelte/store';

export const atoms = writable(0);
export const upgrades = writable<string[]>([]);
export const skillUpgrades = writable<string[]>([]);

export const currentUpgradesBought = derived(
	[upgrades, skillUpgrades],
	([$upgrades, $skillUpgrades]) => [...$upgrades, ...$skillUpgrades]
);

export function purchaseUpgrade(id: string, cost: number) {
	atoms.update((value) => value - cost);
	upgrades.update((list) => [...list, id]);
}
```

After the refactor, state and behavior live side by side in a class, and the class fields are reactive:

```ts
export class GameManager {
	upgrades = $state<string[]>([]);
	skillUpgrades = $state<string[]>([]);
	atoms = $state(0);

	currentUpgradesBought = $derived.by(() => {
		return [...this.upgrades, ...this.skillUpgrades];
	});

	purchaseUpgrade(id: string, cost: number) {
		this.atoms -= cost;
		this.upgrades = [...this.upgrades, id];
	}
}
```

All the related logic sits in one class, without the indirection of store helpers.

## Example: a GameManager with real state and real methods

Because `$state` can live in class fields, a manager feels like plain TypeScript instead of a Svelte store wrapper.
Here is a trimmed down version of [GameManager.svelte.ts](https://github.com/Ayfri/Atom-Clicker/blob/main/src/lib/helpers/managers/GameManager.svelte.ts):

```ts
export class GameManager {
	upgrades = $state<string[]>([]);
	skillUpgrades = $state<string[]>([]);
	atoms = $state(0);
	buildings = $state<Partial<Record<BuildingType, Building>>>({});
	settings = $state<Settings>({
		automation: {
			buildings: [],
			upgrades: false
		}
	});

	currentUpgradesBought = $derived.by(() => {
		const allUpgradeIds = [...this.upgrades, ...this.skillUpgrades];
		return allUpgradeIds
			.filter(id => UPGRADES[id] || SKILL_UPGRADES[id])
			.map(id => UPGRADES[id] || SKILL_UPGRADES[id]);
	});

	purchaseUpgrade(id: string) {
		const upgrade = UPGRADES[id];
		const purchased = this.upgrades.includes(id);

		if (!purchased && this.spendCurrency(upgrade.cost)) {
			this.upgrades = [...this.upgrades, id];
			this.totalUpgradesPurchased += 1;
			return true;
		}
		return false;
	}
}
```

Components import a single instance and read or write values directly. No more wrapping everything in a store shape.

## Before/after: automation manager

Before, automation lived in a store file that exported timers and update functions. With class state, the same logic is a compact service, here a trimmed [autoBuy.svelte.ts](https://github.com/Ayfri/Atom-Clicker/blob/main/src/lib/stores/autoBuy.svelte.ts):

```ts
class AutoBuyManager {
	recentlyAutoPurchasedBuildings = $state(new Map<BuildingType, number>());
	private timers: Record<string, ReturnType<typeof setInterval>> = {};

	init() {
		$effect(() => {
			const intervals = this.autoBuyIntervals;

			Object.values(this.timers).forEach(clearInterval);
			this.timers = {};

			Object.entries(intervals).forEach(([buildingType, interval]) => {
				this.timers[buildingType] = setInterval(() => {
					gameManager.purchaseBuilding(buildingType as BuildingType, 1);
				}, interval);
			});

			return () => Object.values(this.timers).forEach(clearInterval);
		});
	}
}
```

The lifecycle, the timers and the reactive fields stay together. `init()` has to be called while a component initializes, because `$effect` only works there.

One thing in this snippet did not hold up: `$state(new Map())` only tracks reassigning the field, not `set` or `delete` calls, since `Map` is not proxied. The current file uses [`SvelteMap` from `svelte/reactivity`](https://svelte.dev/docs/svelte/svelte-reactivity), which tracks them.

## Smaller managers stay tiny

State in classes is just as useful for tiny, focused modules. [RealmManager](https://github.com/Ayfri/Atom-Clicker/blob/main/src/lib/helpers/managers/RealmManager.svelte.ts) holds its own reactive field and exposes normal methods:

```ts
class RealmManager {
	selectedRealmId = $state('atoms');

	get selectedRealm() {
		return this.realms.find((r) => r.id === this.selectedRealmId) || this.realms[0];
	}

	selectRealm(id: string) {
		if (this.realms.find((r) => r.id === id && r.isUnlocked())) {
			this.selectedRealmId = id;
		}
	}
}
```

It reads like standard OOP, and the UI stays reactive because `$state` and `$effect` do the Svelte work behind the scenes.

## A currency manager that acts like a real service

A manager class also centralizes a data structure behind clear methods, as in [CurrenciesManager.svelte.ts](https://github.com/Ayfri/Atom-Clicker/blob/main/src/lib/helpers/managers/CurrenciesManager.svelte.ts):

```ts
type CurrencyState = {
	amount: number;
	earnedRun: number;
	earnedAllTime: number;
};

export class CurrenciesManager {
	currencies = $state({} as Record<CurrencyName, CurrencyState>);

	add(type: CurrencyName, amount: number) {
		if (amount <= 0) return;
		this.currencies[type].amount += amount;
		this.currencies[type].earnedRun += amount;
		this.currencies[type].earnedAllTime += amount;
	}

	remove(type: CurrencyName, amount: number) {
		if (amount <= 0) return;
		this.currencies[type].amount = Math.max(0, this.currencies[type].amount - amount);
	}
}
```

This removed a lot of repeated logic and made it easier to iterate over all currencies in one place.

## Practical tips I learned

- Put these managers in `.svelte.ts` files, which is where Svelte 5 lets you use runes outside components.
- Export an instance like `export const gameManager = new GameManager();`. Svelte refuses to export a `$state` variable that is reassigned.
- If you pass a class method directly as a callback, you lose `this`. Use `() => manager.method()` or an arrow function field.
- If a large object does not need deep reactivity, use [$state.raw](https://svelte.dev/docs/svelte/$state#$state.raw) to skip the proxy. Atom Clicker does this for its big records, and updates them by reassigning.
- `Map`, `Set` and `Date` inside `$state` are not reactive, use `SvelteMap`, `SvelteSet` and `SvelteDate`.
- The [Svelte 5 Playground](https://svelte.dev/playground) shows the compiled output of your classes.

## Wrap-up

Class state turned a tangle of stores into a few managers, the code is easier to navigate, and the UI updates with plain property writes. If you already organize logic in classes, `$state` makes that style work natively in Svelte.
