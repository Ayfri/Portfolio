---
nav-title: Kore Timer
title: Simple Timer Datapack with Kore
description: Create a timer datapack that displays a message every 20 seconds using the Kore library for Minecraft.
keywords: minecraft, datapack, kore, kotlin, tutorial, timer, minecraft scoreboard timer, kotlin datapack timer, minecraft datapack tick loop
date-created: 2024-05-19
date-modified: 2026-12-04
root: .layouts.ArticleLayout
image: /images/articles/kore-timer.webp
routeOverride: /articles/kore-timer/index
---

This tutorial builds a datapack that says "20 seconds have passed!" in the chat every 20 seconds, using the `tick` function. We do it with
plain commands first, then with [Kore](https://kore.ayfri.com), and finally with the scheduler of Kore's `helpers` module, which needs no
tick function at all.

## Prerequisites

Before we begin, ensure you have the following:

- Minecraft 26.3 installed
- JDK 25 or higher
- Basic understanding of Minecraft commands
- Kotlin and Kore setup (refer to the [Kore Template](https://github.com/Kore-Minecraft/Kore-Template) for setup instructions)

Check [Kore Introduction](https://ayfri.com/articles/kore-introduction/) for more information on how to set up Kore in your Kotlin project.

## Creating the Timer Datapack with Commands

The idea: the `tick` function runs 20 times per second, so a score that goes up by 1 every tick reaches 400 after 20 seconds. When it does,
the player gets the message and the score goes back to 0.

### Step 1: Setting Up the Datapack

Create a `timer_datapack` folder in the `datapacks` folder of your world, with its `pack.mcmeta`, as in [the Hello World tutorial](/articles/kore-hello-world/#step-1-setting-up-the-datapack-folder) (steps 1 and 2). Use `A simple timer datapack` as the description.

### Step 2: Adding the Timer Functionality

Add these files inside `timer_datapack`, with the content given below. Since 1.21 these directories are singular: `function`, not `functions`.

```text
timer_datapack/
└── data/
    ├── timer/function/
    │   ├── tick.mcfunction
    │   └── load.mcfunction
    └── minecraft/tags/function/
        ├── tick.json
        └── load.json
```

1. **`tick.mcfunction`** adds 1 to the score every tick, and after 400 ticks says the message and resets the score:
   ```mcfunction
   scoreboard players add @a timer 1
   execute as @a[scores={timer=400..}] run say 20 seconds have passed!
   execute as @a[scores={timer=400..}] run scoreboard players set @s timer 0
   ```

2. **`load.mcfunction`** creates the objective:
   ```mcfunction
   scoreboard objectives add timer dummy
   ```

3. **`tick.json`** makes Minecraft run `timer:tick` every tick:
   ```json
   {
   	"values": [
   		"timer:tick"
   	]
   }
   ```

4. **`load.json`** runs `timer:load` on every reload:
   ```json
   {
   	"values": [
   		"timer:load"
   	]
   }
   ```

### Step 3: Loading the Datapack

1. **Load the Datapack:**
	- Start Minecraft and open the world where you added the datapack.
	- Use the command `/reload` to load the datapack.

2. **Test the Timer:**
	- Wait for 20 seconds and you should see the message "20 seconds have passed!" in the chat, then again every 20 seconds.

## Creating the Timer Datapack with Kore

### Step 1: Setting Up the Project

1. **Clone the Kore Template:**
	- Clone the [Kore Template](https://github.com/Kore-Minecraft/Kore-Template) repository to your local machine.

2. **Open the Project:**
	- Open the project in your preferred Kotlin IDE (e.g., IntelliJ IDEA).

3. **Name the Datapack:**
	- In `build.gradle.kts`, set `packName = "timer"` and `worlds` to the name of your world (`./gradlew koreWorlds` lists them).

### Step 2: Adding the Timer Functionality

1. **Create the Timer Function:**
	- In `src/main/kotlin/Main.kt`, replace the content with the following Kotlin code:
   ```kotlin
   import io.github.ayfri.kore.arguments.scores.ScoreboardCriteria
   import io.github.ayfri.kore.arguments.types.literals.allPlayers
   import io.github.ayfri.kore.arguments.types.literals.self
   import io.github.ayfri.kore.commands.execute.execute
   import io.github.ayfri.kore.commands.say
   import io.github.ayfri.kore.commands.scoreboard.scoreboard
   import io.github.ayfri.kore.dataPack
   import io.github.ayfri.kore.functions.load
   import io.github.ayfri.kore.functions.tick
   import io.github.ayfri.kore.path

   fun main() {
	   val seconds = 20 // Change this value to the number of seconds you want to wait between two messages.
	   dataPack("timer") {
		   // The Gradle plugin passes its output directory here, `out` is the fallback when running `main` from the IDE.
		   path(System.getProperty("kore.output") ?: "out")

		   load {
			   scoreboard.objectives.add("timer", ScoreboardCriteria.DUMMY)
		   }

		   tick {
			   scoreboard.objective("timer").add(allPlayers(), 1)

			   execute {
				   asTarget(allPlayers())
				   ifCondition {
					   score(self(), "timer") greaterThanOrEqualTo seconds * 20
				   }

				   run {
					   say("$seconds seconds have passed!")
					   scoreboard.objective("timer").set(self(), 0)
				   }
			   }
		   }
	   }.generate()
   }
   ```

`seconds * 20` turns seconds into ticks. The `execute` block runs once per player (`asTarget(allPlayers())`), so `self()` is the player whose
score is checked and reset. Without `asTarget`, the tick function has no executor and `self()` matches nothing.

### Step 3: Building and Loading the Datapack

1. **Build and Copy the Datapack:**
	- Run `./gradlew koreRun`. It runs `main`, generates the datapack and copies it into the `datapacks` folder of the worlds listed in `kore { worlds }`.

2. **Load the Datapack:**
	- Start Minecraft and open the world.
	- Use the command `/reload` to load the datapack.

3. **Test the Timer:**
	- Wait for 20 seconds and you should see the message "20 seconds have passed!" in the chat, then again every 20 seconds.

## A Simpler Approach: the Scheduler

The version above counts ticks by hand with a scoreboard, which is good for learning how timers work under the hood. But Kore has a
`helpers` module with a **Scheduler** that wraps Minecraft's `/schedule` command, so you do not have to manage objectives, the `tick`
function, or `execute` checks at all.

First, add the `helpers` module to your dependencies (alongside the core `kore` one, same version):

```kotlin
implementation("io.github.ayfri.kore:helpers:2.28.0-26.3")
```

Then the whole timer becomes a few lines:

```kotlin
import io.github.ayfri.kore.arguments.numbers.seconds
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.helpers.schedulerManager
import io.github.ayfri.kore.path

fun main() {
	dataPack("timer") {
		path(System.getProperty("kore.output") ?: "out")

		schedulerManager {
			// Runs 20 seconds after load, then repeats every 20 seconds.
			addScheduler(20.seconds, 20.seconds) {
				say("20 seconds have passed!")
			}
		}
	}.generate()
}
```

`addScheduler(delay, period)` takes a first delay and a repeat period, both as readable `TimeNumber` values like `20.seconds` or
`5.ticks`. Drop the `period` argument and it runs only once. No scoreboard, no `tick` function, no manual reset. For delayed tasks,
cancellation, and scheduling by function reference, see the [Scheduler docs](https://kore.ayfri.com/docs/helpers/scheduler).

The two versions do not work the same way:

| | Scoreboard and `tick` | Scheduler |
|---|---|---|
| Runs | Every tick, for every player | Once per period, through `/schedule` |
| Executor | Each player in turn, so `@s` works | None, a scheduled function runs without `@s` |
| State | A `timer` objective, one score per player | None |
| Per-player timer | Yes, each score counts alone | No, one global timer |

Use the scoreboard version when each player needs their own countdown, and the scheduler when one global timer is enough.

> Need a per-entity countdown without writing the scoreboard yourself (a respawn delay, an ability cooldown)? The `oop` module has a
> `registerTimer(...)` helper with `start(entity)` and `onComplete(entity) { ... }` methods, plus a boss-bar variant. Check the
> [OOP module docs](https://kore.ayfri.com/docs/oop/oop-utilities).

You now have a timer that says a message every 20 seconds, first with plain commands, then with Kore's scoreboard DSL, and finally with
the scheduler from the `helpers` module.
