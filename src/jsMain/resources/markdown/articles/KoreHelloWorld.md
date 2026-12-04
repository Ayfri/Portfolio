---
nav-title: Kore Hello World
title: Creating an Hello World Datapack with Kore
description: Learn how to create a simple Minecraft datapack that displays a "Hello World" message using the Kore library.
keywords: minecraft, datapack, kore, kotlin, tutorial, kotlin datapack tutorial, minecraft datapack for beginners, kore library
date-created: 2024-05-19
date-modified: 2026-12-04
root: .layouts.ArticleLayout
image: /images/articles/kore-hello-world.webp
routeOverride: /articles/kore-hello-world/index
---

This tutorial builds a datapack that writes "Hello World" in the chat when the game loads. First by hand, with a few files and commands,
then with [Kore](https://kore.ayfri.com), a Kotlin library that generates those same files from code.

## Prerequisites

Before we begin, make sure you have the following:

- Minecraft Java Edition 26.3 installed.
- A basic understanding of Minecraft commands.
- JDK 25 or higher, and a Kotlin-compatible IDE like IntelliJ IDEA.
- Kore set up in a Kotlin project, the [Kore Template](https://github.com/Kore-Minecraft/Kore-Template) is the quickest way.

Check [Kore Introduction](https://ayfri.com/articles/kore-introduction/) for more information on how to set up Kore in your Kotlin project.

## Creating the Datapack with Commands

### Step 1: Setting Up the Datapack Folder

1. Navigate to your Minecraft saves folder. This is usually located at `%APPDATA%\.minecraft\saves\[Your World Name]` on Windows.
2. Inside your world folder, create a new folder named `datapacks`.
3. Inside the `datapacks` folder, create a new folder for your datapack. Let's name it `hello_world`.

### Step 2: Creating the Datapack Files

1. Inside the `hello_world` folder, create a file named `pack.mcmeta` with the following content:
   ```json
   {
        "pack": {
            "min_format": 121,
            "max_format": 121,
            "description": "Hello World Datapack"
        }
   }
   ```
   > Since 1.21.9, `pack.mcmeta` uses `min_format`/`max_format` instead of the old single `pack_format` integer. `121` is the data pack
   > format of Minecraft 26.3.

2. Create a folder named `data` inside the `hello_world` folder.
3. Inside the `data` folder, create another folder named `minecraft`.
4. Inside the `minecraft` folder, create a folder named `tags`.
5. Inside the `tags` folder, create a folder named `function`.
6. Inside the `function` folder, create a file named `load.json` with the following content:
   ```json
   {
        "values": [
            "hello_world:load"
        ]
   }
   ```
   > In 1.21 the data pack directories were renamed to singular, so it is `tags/function` (not `tags/functions`).

### Step 3: Creating the Function File

1. Inside the `data` folder, create a new folder named `hello_world`.
2. Inside the `hello_world` folder, create a folder named `function`.
3. Inside the `function` folder, create a file named `load.mcfunction` with the following content:
    ```mcfunction
    tellraw @a {"text":"Hello World","color":"green"}
    ```

The folder now looks like this:

```text
hello_world/
├── pack.mcmeta
└── data/
    ├── minecraft/tags/function/load.json
    └── hello_world/function/load.mcfunction
```

### Step 4: Loading the Datapack

1. Open Minecraft and load your world.
2. Use the command `/reload` to load the new datapack.
3. You should see the "Hello World" message in the chat.

## Creating the Datapack with Kore

### Step 1: Setting Up Your Kotlin Project

1. Open the [Kore Template](https://github.com/Kore-Minecraft/Kore-Template) ("Use this template" on GitHub, or clone it) in your IDE.
2. In `build.gradle.kts`, set `packName = "hello_world"` and `worlds` to the name of your world. `./gradlew koreWorlds` lists the world names
   Minecraft knows about.

To add Kore to an existing project instead, follow the [Getting Started](https://kore.ayfri.com/docs/getting-started) page.

### Step 2: Creating the Datapack with Kore

Replace the content of `src/main/kotlin/Main.kt` with the following code:

```kotlin
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.commands.tellraw
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.pack.pack
import io.github.ayfri.kore.path

fun main() {
	dataPack("hello_world") {
		// The Gradle plugin passes its output directory here, `out` is the fallback when running `main` from the IDE.
		path(System.getProperty("kore.output") ?: "out")

		pack {
			description = textComponent("Hello World Datapack")
		}

		load {
			tellraw(allPlayers(), "Hello World", Color.GREEN)
		}
	}.generate()
}
```

### Step 3: Running the Kotlin Code

Run `./gradlew koreRun`. It runs `main`, generates the datapack and copies it into the worlds listed in `kore { worlds }`.

### Step 4: Loading the Datapack

1. Open Minecraft and load your world.
2. Use the command `/reload` to load the new datapack.
3. You should see the "Hello World" message in the chat.

### Under the Hood

Each part of the Kotlin code writes one of the files you made by hand:

| Kotlin | Generated file |
|--------|----------------|
| `dataPack("hello_world")` | The `hello_world` folder and the `hello_world` namespace |
| `pack { ... }` | `pack.mcmeta`, with the description and the data pack format of the Minecraft version your Kore release targets |
| `load { ... }` | `data/minecraft/tags/function/load.json`, which points to the function below |
| The body of `load { ... }` | `data/hello_world/function/generated_scopes/load_<hash>.mcfunction`, holding the `tellraw` line |

You never name the function: `load` without a name calls it `load_` followed by a hash of its content, and puts it in `generated_scopes`.
Pass a name, `load("main") { ... }`, to get `generated_scopes/main.mcfunction` instead. `generate()` writes the folder, `generateZip()` would write a
`hello_world.zip` that Minecraft loads the same way.

## Conclusion

The datapack you wrote by hand is three files and a folder tree. The Kore version is one Kotlin file where the folders, the tag and the
function name are handled for you, and where commands are typed Kotlin calls, so a typo is a compile error instead of a line the game skips. The
[Kore documentation](https://kore.ayfri.com/docs/getting-started) and the [repository](https://github.com/Ayfri/Kore) cover the rest, the
[timer](/articles/kore-timer/) and [zone detection](/articles/kore-zone-detection/) tutorials are the next step.
