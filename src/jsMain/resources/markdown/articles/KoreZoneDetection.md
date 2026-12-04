---
nav-title: Kore Zone Detection
title: Detect an entity in a zone with Kore
description: Detect when a player enters a specific area in Minecraft using a Kore Kotlin library. Learn how to create a datapack that triggers an event when a player enters a defined zone.
keywords: minecraft, datapack, kore, kotlin, tutorial, zone detection, predicate, location check, minecraft area trigger, minecraft datapack predicate tutorial
date-created: 2024-05-19
date-modified: 2026-12-04
root: .layouts.ArticleLayout
image: /images/articles/kore-zone-detection.webp
routeOverride: /articles/kore-zone-detection/index
---

This tutorial builds a Minecraft datapack that detects when a player is inside a box of coordinates, using the Kore Kotlin library. The
detection is a predicate (a reusable condition), checked every tick for every player.

## Prerequisites

Before we begin, ensure you have the following:

- Minecraft 26.3 installed
- JDK 25 or higher
- Basic understanding of Minecraft commands
- Kotlin and Kore setup (refer to the [Kore Template](https://github.com/Kore-Minecraft/Kore-Template) for setup instructions)

Check [Kore Introduction](https://ayfri.com/articles/kore-introduction/) for more information on how to set up Kore in your Kotlin project.

## Step 1: Creating the Datapack

First, let's create the basic structure of our datapack.

```kotlin
fun main() {
	dataPack("player_detection") {
		pack {
			description = textComponent("Player Detection Datapack", Color.GOLD)
		}
	}.generate()
}
```

This code initializes a new datapack named "player_detection" with a description.

## Step 2: Defining the Detection Zone

We'll define the coordinates for the detection zone and create a predicate to check if a player is within this range.
Using a predicate will allow us to easily check if a player is within the specified area.

```kotlin
import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.features.predicates.conditions.locationCheck
import io.github.ayfri.kore.features.predicates.predicate
import io.github.ayfri.kore.features.predicates.sub.position
import io.github.ayfri.kore.features.predicates.sub.x
import io.github.ayfri.kore.features.predicates.sub.y
import io.github.ayfri.kore.features.predicates.sub.z

// Define the zone where the player can be detected.
val ZONE_X = -20..20
val ZONE_Y = 40..80
val ZONE_Z = -20..20

fun DataPack.rangePredicate() = predicate("in_range") {
	locationCheck {
		position {
			x(ZONE_X)
			y(ZONE_Y)
			z(ZONE_Z)
		}
	}
}
```

`rangePredicate` writes `data/player_detection/predicate/in_range.json`, a `location_check` that matches when the position is inside the
box:

```json
{
	"type": "minecraft:location_check",
	"predicate": {
		"position": {
			"x": { "min": -20.0, "max": 20.0 },
			"y": { "min": 40.0, "max": 80.0 },
			"z": { "min": -20.0, "max": 20.0 }
		}
	}
}
```

A `location_check` looks at the position the command runs at, not at an entity, which matters in the next steps.

## Step 3: Creating the Player Detected Function

Now, let's create the function that will be executed when a player is detected in the specified area.

```kotlin
import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.commands.tellraw
import io.github.ayfri.kore.functions.function

fun DataPack.playerDetected() = function("player_detected") {
	tellraw(allPlayers(), "A player has been detected in the area!", Color.RED)
}
```

This function sends a message to all players informing them that a player has been detected in the area.

## Step 4: Combining the Functions

The `tick` function runs once per game tick, with no executor and no position. So it has to visit every player and move the check to
where that player stands: `asTarget(allPlayers())` runs the chain once per player, and `at(self())` sets the position to theirs.

![The tick function runs the chain once per player: as every player, at the player's position, if the predicate matches, run player_detected](/images/kore-zone-detection/tick-chain.svg)

```kotlin
import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.commands.tellraw
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.features.predicates.conditions.locationCheck
import io.github.ayfri.kore.features.predicates.predicate
import io.github.ayfri.kore.features.predicates.sub.position
import io.github.ayfri.kore.features.predicates.sub.x
import io.github.ayfri.kore.features.predicates.sub.y
import io.github.ayfri.kore.features.predicates.sub.z
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.functions.tick
import io.github.ayfri.kore.pack.pack
import io.github.ayfri.kore.path

// Define the zone where the player can be detected.
val ZONE_X = -20..20
val ZONE_Y = 40..80
val ZONE_Z = -20..20

fun DataPack.rangePredicate() = predicate("in_range") {
	locationCheck {
		position {
			x(ZONE_X)
			y(ZONE_Y)
			z(ZONE_Z)
		}
	}
}

fun DataPack.playerDetected() = function("player_detected") {
	tellraw(allPlayers(), "A player has been detected in the area!", Color.RED)
}

fun main() {
	dataPack("player_detection") {
		// The Gradle plugin of the template passes its output directory here, `out` is the fallback.
		path(System.getProperty("kore.output") ?: "out")

		pack {
			description = textComponent("Player Detection Datapack", Color.GOLD)
		}

		tick {
			execute {
				asTarget(allPlayers()) // Visit every player.
				at(self()) // Run the check at that player's position.
				ifCondition(rangePredicate()) // Is that position inside the zone?
				run {
					function(playerDetected()) // Run the player_detected function if so.
				}
			}
		}
	}.generate()
}
```

The `tick` function ends up with one line, roughly `execute as @a at @s if predicate player_detection:in_range run function
player_detection:player_detected`.

Run `./gradlew koreRun` with the template (set `packName` to `player_detection`), type `/reload`, then walk into the box. Without the
template, `generate()` writes a `player_detection` folder in `out`, which you copy into your world's `datapacks` folder.

The function runs every tick, so a player standing in the zone gets 20 messages per second.

## Customizing the Detection Area

You can customize the detection area by changing the ranges for `ZONE_X`, `ZONE_Y`, and `ZONE_Z`. The ranges are inclusive and use the
world coordinates of the player's feet. Additionally, you can add more conditions or actions based on your requirements.

## Going Beyond the Tutorial

To extend this tutorial, you can:

- Run the function once per entry, by tagging the player in the zone and skipping the players that already have the tag.
- Add more complex conditions for detection, like a dimension or a biome in the same `locationCheck`.
- Trigger different functions based on the player's actions.
- Use scoreboards to keep track of player activities.
- Dynamically generate the detection zone based on player interactions, storages and macros.
