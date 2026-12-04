---
nav-title: Kore Boss Fight
title: Build a Boss Fight Datapack with Kore
description: Build a complete Minecraft boss fight in Kotlin with Kore - a legendary weapon with item components, a custom boss, an OOP boss bar, particle VFX, and a state machine driving the whole fight.
keywords: minecraft, datapack, kore, kotlin, tutorial, boss fight, boss bar, item components, particles, state machine, minecraft boss fight tutorial, custom boss minecraft, kotlin minecraft datapack
date-created: 2026-06-23
date-modified: 2026-12-04
root: .layouts.ArticleLayout
image: /images/articles/kore-boss-fight.webp
routeOverride: /articles/kore-boss-fight/index
---

The first Kore tutorials on this site stay small on purpose: a [Hello World](/articles/kore-hello-world/), a
[timer](/articles/kore-timer/), some [zone detection](/articles/kore-zone-detection/). They teach the syntax, but they never show what Kore is
built for: **big systems that would be a nightmare in raw JSON**.

So this time we build a full boss fight, end to end, in Kotlin:

- A **legendary weapon** made with item components (name, lore, enchantments, attribute modifiers).
- A **custom boss** with boosted health and a name.
- An **OOP boss bar** shown and hidden by the fight.
- **Particle VFX** for the arena intro and the victory burst.
- A **state machine** that ties the flow together (`lobby`, `fighting`, `victory`).

The code is real Kore code, and the last step is a single `main()` that generates a datapack you can drop into a world.

## Prerequisites

You need:

- Minecraft Java Edition 26.3.
- A basic understanding of Minecraft commands.
- JDK 25 and a Kotlin IDE such as IntelliJ IDEA. Kore uses Kotlin context parameters, which are stable since Kotlin 2.4.
- Kore `2.28.0-26.3`. If you have not set Kore up yet, read the [Kore Introduction](/articles/kore-introduction/) or clone the
  [Kore Template](https://github.com/Kore-Minecraft/Kore-Template).

This project uses three Kore modules: `kore` for the core, `oop` for the boss bar and the state machine, and `helpers` for the particle shapes:

```kotlin
dependencies {
	implementation("io.github.ayfri.kore:kore:2.28.0-26.3")
	implementation("io.github.ayfri.kore:oop:2.28.0-26.3")
	implementation("io.github.ayfri.kore:helpers:2.28.0-26.3")
}
```

Kore versions are tagged per Minecraft version (`<kore version>-<minecraft version>`). The latest one is on
[Maven Central](https://central.sonatype.com/artifact/io.github.ayfri.kore/kore) and the [releases page](https://github.com/Ayfri/Kore/releases).

## What we are building

A player runs a function, the arena lights up, the boss spawns with a boss bar, and once it dies everyone gets a victory burst. That flow is
three states, and Kore generates every function, tag and JSON file behind it:

![The lobby, fighting and victory states, with start_fight moving the pack to fighting and win_fight moving it to victory](/images/kore-boss-fight/state-flow.svg)

All the pieces are built inside one extension function, `fun DataPack.bossFight()`. Each snippet below is a part of its body, in the order
shown, because later parts use the values declared by earlier ones. Step 6 calls it from `main()`.

## Step 1: Forging the legendary weapon

In vanilla, giving a player a customized item means writing a wall of nested JSON inside a `/give` command, with no autocomplete. One typo in
a component name and the command silently does nothing.

With Kore, an item is a typed builder. This is the sword the player uses against the boss:

```kotlin
import io.github.ayfri.kore.arguments.chatcomponents.text
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.components.data.EquipmentSlot
import io.github.ayfri.kore.arguments.components.item.*
import io.github.ayfri.kore.commands.AttributeModifierOperation
import io.github.ayfri.kore.generated.Attributes
import io.github.ayfri.kore.generated.Enchantments
import io.github.ayfri.kore.generated.Items

val dragonSlayer = Items.NETHERITE_SWORD {
	customName(textComponent("Dragon Slayer", Color.GOLD) { bold = true })

	lore(
		textComponent("Forged to end the fight.", Color.GRAY) +
			text(" Hits harder than it should.", Color.DARK_GRAY)
	)

	enchantments(mapOf(Enchantments.SHARPNESS to 5, Enchantments.FIRE_ASPECT to 2))
	unbreakable()
	rarity(Rarities.EPIC)

	attributeModifiers {
		modifier(
			type = Attributes.ATTACK_DAMAGE,
			slot = EquipmentSlot.MAINHAND,
			name = "slayer_strike",
			amount = 6.0,
			operation = AttributeModifierOperation.ADD_VALUE,
		)
	}
}
```

A modifier needs an id (here `minecraft:slayer_strike`), so `name` must be a valid resource location: lowercase, no spaces. An
`attribute_modifiers` component also replaces the sword's default modifiers, so this sword loses its default damage and attack speed and
deals 6 damage on top of the player's base 1.

Every key comes from the generated registries (`Enchantments.SHARPNESS`, `Attributes.ATTACK_DAMAGE`, `Items.NETHERITE_SWORD`), so a
misspelled name does not compile. For the full catalog of components (food, fireworks, custom data, profiles, and more), see the
[Components guide](https://kore.ayfri.com/docs/concepts/components).

## Step 2: The fight state machine

Instead of juggling scoreboard scores by hand, we use the OOP module's state machine. We declare the states once and Kore generates the
objective and the initial state:

```kotlin
import io.github.ayfri.kore.gamestate.registerGameStates

val fight = registerGameStates {
	state("lobby")
	state("fighting")
	state("victory")
}
```

Switching phases is then one call, `fight.transitionTo("fighting")`, and reacting to a phase is `fight.whenState("...") { }`. The first state
declared is the one set on every load. The [Game State Machine docs](https://kore.ayfri.com/docs/oop/game-state-machine) also cover helpers that
tie a state to a timer, a spawner or a cooldown.

## Step 3: The boss bar

The OOP module wraps boss bars in a config and a handle. You register the bar once with its initial settings, and Kore generates a load
function that creates it. A second handle, `players`, stands for every player, which is who the bar is shown to:

```kotlin
import io.github.ayfri.kore.arguments.colors.BossBarColor
import io.github.ayfri.kore.bossbar.registerBossBar
import io.github.ayfri.kore.commands.BossBarStyle
import io.github.ayfri.kore.entities.entity
import io.github.ayfri.kore.generated.EntityTypes

val bossBar = registerBossBar("dragon_bar") {
	displayName = textComponent("The Ender Warden", Color.LIGHT_PURPLE)
	color = BossBarColor.PURPLE
	style = BossBarStyle.NOTCHED_10
	max = 100
	value = 100
}

val players = entity(EntityTypes.PLAYER, limitToOne = false)
```

Later, from any function, `bossBar.setValue(...)`, `bossBar.show()` and `bossBar.hide()` update it. One place to configure, reused everywhere.
The [Boss Bars docs](https://kore.ayfri.com/docs/oop/boss-bars) list every method.

## Step 4: Arena VFX

A boss fight needs presence. The `helpers` VFX engine computes geometric particle shapes at generation time and writes them into a function
with one `/particle` command per point, so you describe the shape once instead of writing dozens of lines:

```kotlin
import io.github.ayfri.kore.data.particle.simpleParticle
import io.github.ayfri.kore.generated.Particles
import io.github.ayfri.kore.helpers.vfx.Shape
import io.github.ayfri.kore.helpers.vfx.drawShape

val arenaIntro = drawShape("arena_intro") {
	shape = Shape.SPIRAL
	particle = simpleParticle(Particles.SOUL_FIRE_FLAME)
	radius = 4.0
	points = 60
	height = 6.0
	turns = 5
}

val victoryBurst = drawShape("victory_burst") {
	shape = Shape.SPHERE
	particle = simpleParticle(Particles.HAPPY_VILLAGER)
	radius = 3.0
	points = 80
}
```

`drawShape` returns the generated function, which the next steps call. Positions are relative by default, so the shapes are centered on
whoever runs the function. The [VFX Particles docs](https://kore.ayfri.com/docs/helpers/vfx-particles) list every shape and parameter.

## Step 5: Wiring the fight together

We have a weapon, a state machine, a boss bar and two effects. Now the gameplay functions connect them.

### Winning

Victory hides the bar, plays the particle sphere, congratulates the players and moves to the `victory` state, which stops the fight loop.
It is declared first because the loop below calls it:

```kotlin
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.commands.tellraw
import io.github.ayfri.kore.functions.function

val winFight = function("win_fight") {
	bossBar.hide()
	function(victoryBurst)
	tellraw(allPlayers(), textComponent("The Ender Warden has fallen!", Color.GREEN) { bold = true })
	fight.transitionTo("victory")
}
```

### Starting the fight

When the player starts the fight, we give everyone the weapon, play the intro spiral, summon the boss, show the bar and flip into the
`fighting` state:

```kotlin
import io.github.ayfri.kore.arguments.maths.vec3
import io.github.ayfri.kore.commands.give
import io.github.ayfri.kore.commands.summon
import io.github.ayfri.kore.utils.nbt
import io.github.ayfri.kore.utils.nbtListOf
import io.github.ayfri.kore.utils.set

function("start_fight") {
	give(allPlayers(), dragonSlayer)
	function(arenaIntro)

	// A Warden has 500 health by default, so the boss gets 1000 on top of its name and tag.
	summon(EntityTypes.WARDEN, vec3(), nbt {
		this["CustomName"] = nbt {
			this["text"] = "The Ender Warden"
			this["color"] = "light_purple"
		}
		this["Tags"] = nbtListOf("boss")
		this["attributes"] = nbtListOf(nbt {
			this["id"] = "minecraft:max_health"
			this["base"] = 1000.0
		})
		this["Health"] = 1000f
	})

	bossBar.apply {
		setPlayers(players)
		setValue(100)
		show()
	}

	fight.transitionTo("fighting")
}
```

`summon` takes the entity type, a position and an NBT block. The NBT DSL is the same typed `nbt { }` you use everywhere else, so there is no
string concatenation. In the loop below the `boss` tag is how we find the Warden again.

### The fight loop

Each tick, while the state is `fighting`, we keep the boss bar visible for as long as a `boss` entity exists. When no entity carries the tag
any more, the fight is won:

```kotlin
import io.github.ayfri.kore.arguments.types.literals.allEntities
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.functions.tick

tick {
	fight.whenState("fighting") {
		execute {
			asTarget(allEntities { tag = "boss" })
			run { bossBar.show() }
		}

		execute {
			unlessCondition {
				entity(allEntities { tag = "boss" })
			}
			run { function(winFight) }
		}
	}
}
```

## Step 6: Assembling the datapack

Wrap steps 1 to 5 in `fun DataPack.bossFight() { ... }`, keeping their order. Then `main()` reads like a table of contents:

```kotlin
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.pack.pack
import kotlin.io.path.Path

fun main() {
	dataPack("boss_fight") {
		pack {
			description = textComponent("Boss Fight", Color.GOLD) +
				text(" powered by Kore", Color.AQUA)
		}

		bossFight()

		path = Path("path/to/your/minecraft/saves/[Your World Name]/datapacks")
	}.generateZip()
}
```

Run it, load the world, `/reload`, then run `/function boss_fight:start_fight`. The Warden spawns under a purple boss bar, and when it dies
everyone gets a victory burst. The whole fight is one short Kotlin file instead of a folder of JSON and `.mcfunction` files.

## Going further

This is a base you can push in several directions:

- **Phases**: change the boss bar color and value at health thresholds, and use `fight.whenState(...)` to spawn adds or change attacks.
- **A start menu**: instead of a raw `/function` call, open a [Dialog](https://kore.ayfri.com/docs/data-driven/dialogs) so players pick a
  difficulty before the fight begins.
- **Rewards**: give a custom loot table or an advancement on victory, built with the same typed builders.
- **Real health tracking**: store the boss health in a scoreboard each tick and feed it to `bossBar.setValue(...)`, so the bar follows the
  fight instead of staying full.

Each of these is a small, local change because the logic lives in typed builders and not in scattered strings.

## Conclusion

The result is a complete boss fight with no hand-written `.mcfunction` or `.json` file: a legendary weapon from item components, a custom
boss, an OOP boss bar, generated particle VFX and a state machine driving the flow, all in one Kotlin file.

The small tutorials show the syntax. The payoff is everything you stop tracking in your head once a pack grows. For the full API, see the
[Kore documentation](https://kore.ayfri.com/docs/home) and the [Kore repository](https://github.com/Ayfri/Kore).
