---
nav-title: Kore Introduction
title: Kore, Writing Minecraft Datapacks in Kotlin
description: What [Kore](https://kore.ayfri.com) is, why I wrote it, and a first datapack built step by step, from an empty project to a sidebar scoreboard and a custom recipe, next to the commands it generates.
keywords: minecraft, datapack, kore, kotlin, tutorial, kotlin dsl minecraft, minecraft datapack kotlin library, learn minecraft datapacks
date-created: 2023-11-13
date-modified: 2026-12-04
root: .layouts.ArticleLayout
image: /images/articles/kore-introduction.webp
routeOverride: /articles/kore-introduction/index
---

A [Minecraft datapack](https://minecraft.wiki/w/Data_pack) is a folder of `.mcfunction` files, one command per line, and of JSON files for everything data-driven: recipes, advancements, loot tables, world generation. The game reads them as they are. There are no variables, no functions with parameters, no types, and a typo in a JSON key only shows up as a line in the game log, if it shows up at all.

I wrote [Kore](https://kore.ayfri.com) in November 2022 because I was tired of that. It is a Kotlin library: you describe the pack in Kotlin, with autocompletion on every command, item and selector, and Kore writes the folder the game expects. It is the project I have maintained the longest, and it now covers every command and every data-driven file of the game.

[![The Kore website](/images/kore-introduction/kore-website-screenshot.png)](https://kore.ayfri.com)

This article builds a small pack with it, and shows each time what Kore writes on disk.

## The idea in one example

Here is a function that brings every creeper to the nearest player, in Kotlin:

```kotlin
function("gather_creepers") {
	execute {
		asTarget(allEntities { type = EntityTypes.CREEPER })
		run {
			teleport(nearestPlayer())
		}
	}
}
```

And the line Kore writes in `data/my_pack/function/gather_creepers.mcfunction`:

```mcfunction
execute as @e[type=minecraft:creeper] run teleport @p
```

The Kotlin is longer, but nothing in it can be misspelled: `EntityTypes.CREEPER` comes from a list generated from the game data, `asTarget` only accepts a selector, and a missing argument is a compile error instead of a silent failure in game. The other half is that this is plain Kotlin, so loops, functions, classes and constants are available to build commands, which `.mcfunction` files never had.

## Setting up a project

The fastest start is the [Kore Template](https://github.com/Kore-Minecraft/Kore-Template), a Gradle project already set up with Kore and its Gradle plugin. You need JDK 25 and Minecraft Java Edition 26.3, the version Kore 2.28 targets.

To add Kore to an existing Kotlin project instead:

```kotlin
plugins {
	kotlin("jvm")
	id("io.github.ayfri.kore") version "2.28.0-26.3"
}

dependencies {
	implementation("io.github.ayfri.kore:kore:2.28.0-26.3")
}

kotlin {
	jvmToolchain(25)
}

kore {
	mainClass = "com.example.MainKt"
	packName = "my_pack"
	worlds = listOf("My World")
}
```

The version reads as `<Kore version>-<Minecraft version>`. The `kore` block belongs to the Gradle plugin: `./gradlew koreRun` runs your `main`, generates the pack and copies it into the worlds you listed, and `./gradlew koreWorlds` prints the world names Minecraft knows.

## A first pack

```kotlin
fun main() {
	dataPack("my_pack") {
		path(System.getProperty("kore.output") ?: "out")
		iconPath("icon.png")

		pack {
			description = textComponent("My first Kore datapack")
		}

		function("hello") {
			say("Hello from Kore!")
		}
	}.generate()
}
```

- `dataPack("my_pack")` names the pack, which is also the namespace of everything inside.
- `path` is where the pack is written. The Gradle plugin passes its own folder in `kore.output`, `out` is for a run from the IDE.
- `pack` fills `pack.mcmeta`, and `iconPath` copies the picture shown in the pack list.
- `generate()` writes a folder. `generateZip()` writes a zip to share, and `generateJar()` turns the pack into a mod for Fabric, Forge, Quilt or NeoForge.

After `./gradlew koreRun`, type `/reload` in game, then `/function my_pack:hello`.

![The datapack and its icon in the in-game pack list](/images/kore-introduction/datapack-icon.png)

## Load and tick

Real packs need code that runs once when the pack loads, and code that runs every tick. In a hand-written pack that means two functions and two tag files, `data/minecraft/tags/function/load.json` and `tick.json`. In Kore, the `load` and `tick` builders create the function and register it:

```kotlin
load("setup") {
	say("my_pack loaded")
}

tick("loop") {
	// runs 20 times per second, keep it light
}
```

Anything that only needs to run once, like creating a scoreboard objective, belongs in `load`. The [timer tutorial](/articles/kore-timer/) builds a full tick loop on top of this.

## A scoreboard in the sidebar

Scoreboards are the variables of a datapack: an integer per player or per name, stored in an objective. This creates one and shows it on the right of the screen:

```kotlin
load("setup") {
	scoreboard {
		objective("kills") {
			add(ScoreboardCriteria.DUMMY, displayName = textComponent("Kills", Color.GOLD))
			setDisplaySlot(DisplaySlots.sidebar)
			setRenderType(RenderType.INTEGER)
		}
	}
}
```

Which Kore writes as:

```mcfunction
scoreboard objectives add kills dummy {type:text,color:gold,text:Kills}
scoreboard objectives setdisplay sidebar kills
scoreboard objectives modify kills rendertype integer
```

![A scoreboard displayed in the sidebar](/images/kore-introduction/sidebar-display-screenshot.png)

The sidebar is shared by every player and shows 15 lines at most. For custom lines like on servers, the `helpers` module has a [sidebar helper](https://kore.ayfri.com/docs/helpers/sidebars), and the `oop` module wraps objectives and scores in handles with operators, so `kills += 1` writes a `scoreboard players add`.

## Data-driven files

Recipes, advancements, loot tables, predicates, enchantments and dimensions are JSON in a datapack. In Kore they are builders in the same `dataPack` block. A shaped recipe:

```kotlin
recipes {
	craftingShaped("diamond_pickaxe_from_blocks") {
		pattern(
			"DDD",
			" S ",
			" S "
		)
		key("D", Items.DIAMOND_BLOCK)
		key("S", Items.STICK)
		result(Items.DIAMOND_PICKAXE)
	}
}
```

This writes `data/my_pack/recipe/diamond_pickaxe_from_blocks.json`. The pattern, the keys and the result are checked by the compiler, and before writing anything Kore validates the whole pack: a function that calls a function you never declared, or a tag pointing at nothing, fails the build instead of being skipped by the game.

## Where to go next

The [Kore documentation](https://kore.ayfri.com/docs/getting-started) goes much further, and the [playground](https://kore.ayfri.com/playground) runs Kore in the browser, with the generated pack next to the code. The other tutorials on this blog each build one complete pack:

- [Hello World](/articles/kore-hello-world/): the smallest pack, a message in the chat.
- [Timer](/articles/kore-timer/): a message every 20 seconds, with commands, then with a scoreboard, then with the scheduler.
- [Zone detection](/articles/kore-zone-detection/): reacting when a player enters an area.
- [Boss fight](/articles/kore-boss-fight/): a full boss with phases, attacks and a boss bar.

The source is on [GitHub](https://github.com/Ayfri/Kore), and questions are welcome in the [#kore channel](https://kotlinlang.slack.com/archives/C066G9BF66A) of the Kotlin Slack.
