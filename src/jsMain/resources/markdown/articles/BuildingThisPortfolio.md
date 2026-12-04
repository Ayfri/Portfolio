---
nav-title: Building This Portfolio
title: How I Built This Portfolio in Kotlin with Kobweb
description: The story and the tech behind [ayfri.com](https://ayfri.com), a portfolio written entirely in Kotlin with [Kobweb](https://kobweb.varabyte.com/) and Compose for Web.
keywords: kotlin, kobweb, compose for web, compose html, kotlin/js, static site, portfolio, kotlin web framework, css in kotlin, ssg
date-created: 2026-07-10
date-modified: 2026-12-04
root: .layouts.ArticleLayout
image: /images/articles/building-this-portfolio.webp
routeOverride: /articles/building-this-portfolio/index
---

The website you are reading this on is written entirely in [Kotlin](https://kotlinlang.org/). No HTML files, no CSS files, no JavaScript I wrote by hand. Every page, every style rule, and the whole build pipeline is Kotlin compiled to JavaScript through [Kobweb](https://kobweb.varabyte.com/) and [Compose HTML](https://github.com/JetBrains/compose-multiplatform#compose-html).

This article is the story of how it got here, why I picked this stack, and the parts of the build that I think are actually interesting.

## How it started: a school assignment

This portfolio was not a free choice at first. It was a mandatory summer project for my school, [Ynov Aix](https://www.ynov.com/campus/aix-en-provence), at the end of my first year. Everyone had to build a personal portfolio over the break. Most people reached for the usual HTML/CSS/JS or a template. I decided to make mine a bit harder on purpose and write the whole thing in Kotlin, because I wanted to actually learn something instead of filling in a template.

My internship tutor at the time helped me with the design side, which is not my strong suit. I handled the code, he pushed me on how it looked.

Here is the very first shipped version, from June 2023, still a single scrollable page with a contact form at the bottom:

![The June 2023 version of the portfolio, a single page with avatar, skills icons, and a contact form](/images/building-portfolio/2023-06-screenshot.avif)

## Why Kotlin for a website

I like Kotlin. That is honestly most of the reason. But there is a real argument too: I get one language with a strong type system for the UI, the styling, and the build script. If I rename a component, the compiler tells me every place I broke. If I typo a CSS color constant, it does not build. That safety net does not exist when you are gluing together HTML, CSS, and JS by hand.

The tradeoff is that the ecosystem is tiny compared to the JS world, and you feel the bleeding edge regularly. I was fine with that.

## A short history of progression

The project started in **June 2022** as raw [Compose for Web](https://github.com/JetBrains/compose-multiplatform) with the [`routing-compose`](https://github.com/hfhbd/routing-compose) library bolted on for navigation. It worked, but I was hand-rolling what Kobweb gives you for free: routing, the head block, static export, a dev server with live reload.

- **November 2023** - The big one. I [installed Kobweb](https://kobweb.varabyte.com/) and ripped out `routing-compose` in favor of its file-based routing and layouts. A new page is now just a new Kotlin file in the right folder, and the project went from a hobby experiment to something maintainable.
- **2024-2026** - Steady modernization. Kotlin 1.9 to 2.4, Compose 1.5 to 1.12, Kobweb 0.15 to 0.25, plus a 404 page, a generated sitemap, JSON-LD schema, and proper meta descriptions per page and article.
- **September 2026** - A full redesign around the colors of my logo, page transitions, and scroll-driven animations. More on that [below](#the-september-2026-redesign).
- **November and December 2026** - Two build passes: prerendered project pages, esbuild, and articles rendered to HTML at build time.

By August 2024 the home page had grown real project cards pulled from GitHub, an Articles tab, and a cleaner layout:

![The August 2024 version, now with GitHub project cards for Kore, Advanced-Command-Handler and PIXI-Kotlin, plus an Articles tab](/images/building-portfolio/2024-08-screenshot.avif)

## What Kobweb actually gives you

[Kobweb](https://kobweb.varabyte.com/) is a framework built on top of Compose HTML by [Varabyte](https://varabyte.com/). The pieces I lean on most:

- **File-based routing.** A `@Page` annotation on a composable in `pages/` becomes a route. `pages/AboutMe.kt` maps to `/about-me`.
- **Static export.** `./gradlew kobwebExport` renders every route to static HTML, so the site loads fast and is fully crawlable, then hydrates into a single-page app.
- **A typed `head` block and a live reload dev server.** Meta tags and fonts are configured in the Gradle build with a Kotlin DSL, and `./gradlew kobwebStart -t` reloads the page on save.

Here is what a page entry point looks like, trimmed from the real home page:

```kotlin
@Page("/index")
@Composable
fun Home() {
	PageLayout("Full-Stack and AI Developer", description = "Pierre Roy (Ayfri), a Kotlin and Compose Multiplatform developer.") {
		// sections composed here
	}
}
```

`PageLayout` wraps the content with the header, footer, and shared page chrome, and writes the title, description and JSON-LD into the page head. Every article goes through a single `{slug}` page that draws an `ArticleLayout` around the article body.

## CSS in Kotlin, no stylesheet files

There are zero `.css` files I wrote for layout. Styling is done with Compose HTML's `StyleSheet` DSL, which is type-safe and colocated with the component. A trimmed example, the filter chips of the projects and articles pages:

```kotlin
/** Toggleable filter pill, `active` class for the selected state. */
val chip by style {
	border(1.px, LineStyle.Solid, Color(BORDER_STRONG_COLOR))
	borderRadius(2.cssRem)
	color(Color(TEXT_MUTED_COLOR))
	padding(.3.cssRem, .85.cssRem)

	hover(self) style {
		borderColor(Color(tint(VIOLET_COLOR, 70)))
		color(Color.white)
	}

	self + className("active") style {
		backgroundColor(Color(tint(VIOLET_COLOR, 22)))
		borderColor(Color(VIOLET_COLOR))
	}
}
```

`hover(self)` compiles to a `:hover` selector and `self + className("active")` to `.active` on the same element. Units like `1.px` and `.85.cssRem` are real Kotlin extension properties, so a typo is a compile error, not a silently broken rule. `tint` is a one-line helper emitting a `color-mix()`, so translucent variants always derive from the palette instead of new hex literals.

## The build script does the heavy lifting

The most interesting code in this repo is not a page, it is [`build.gradle.kts`](https://github.com/Ayfri/Portfolio/blob/master/build.gradle.kts). A few things happen at build time so the browser never has to.

![The Gradle build: articles, pages, the GitHub snapshot and the Kotlin sources each go through their own task, and the generated files feed kobwebExport](/images/building-portfolio/build-pipeline.svg)

### Markdown to HTML at build time

Articles live as `.md` files with YAML front matter in `resources/markdown/articles/`. The `generateArticles` task reads them all and writes two things: an `articlesEntries` list holding every article's metadata, sorted by date, so the article index page is fully static, and one `body.html` per article, rendered with [commonmark-java](https://github.com/commonmark/commonmark-java) and its GFM extensions:

```kotlin
val articles = Articles.read(articleDir.asFile)
kotlinOutFile.get().asFile.writeText(Articles.entriesKotlin(articles))
articles.forEach { bodies.resolve("${it.slug}/body.html").writeText(MarkdownHtml.article(it.content)) }
```

An attribute provider adds what the article layout expects, like an `id` on every heading and lazy loading on images. Code blocks are then highlighted in the browser with [Prism.js](https://prismjs.com/).

### Project data fetched at build time

My GitHub projects are not fetched in the browser. A `downloadData` Gradle task pulls a [JSON snapshot](https://raw.githubusercontent.com/Ayfri/Portfolio/api/result.json) of my repos, generates Kotlin source from it and renders each README to an HTML file, so crawlers receive the final project content. Only the repositories with more than one star, or pushed or created in the last three years, get a page. The others redirect to GitHub with a 301.

### A sitemap that reads my own source

The `generateSitemap` task walks the `pages/` directory looking for `@Page` annotations, then reads each article's `routeOverride` and `date-modified` from front matter for accurate `lastmod` values, so the sitemap can never drift out of sync with the actual routes. A fourth task, `generateLlmsFiles`, reads the same articles and writes `llms.txt`, a Markdown copy of every article and an RSS feed.

## The September 2026 redesign

By late 2026 the site looked like a patchwork of every year it went through, so I rebuilt the whole theme in one go.

### One palette, taken from the logo

Every color now comes from my logo, a neon tube fading cyan -> violet -> orchid, on a violet-black starfield. All the colors and shared primitives (cards, tags, chips, inputs, buttons, page titles) live in a single `AppStyle` sheet, and pages only compose them. The full logo gradient is reserved for a handful of highlights, like the hovered featured project cards, so it still means something when it shows up.

The home page got the biggest rework: a left-aligned hero with an animated orbit around my photo, and a hand-picked selection of flagship projects with screenshots of the live sites instead of a ranking by GitHub stars.

### Page transitions with the View Transitions API

Navigating between pages runs a [view transition](https://developer.mozilla.org/en-US/docs/Web/API/View_Transition_API): the header stays in place, the old page lifts away, the new one rises in, and the page title and the active tab morph from one page to the next. It only takes a `view-transition-name` on the elements that should morph.

### Scroll-driven animations instead of scroll listeners

Every "on scroll" effect of the site is now pure CSS with [scroll-driven animations](https://developer.mozilla.org/en-US/docs/Web/CSS/CSS_scroll-driven_animations), so no scroll listener is left doing layout reads on the main thread. The back-to-top button, the reading progress bar and the cards fading in all use an `animation-timeline` (`scroll(root)` or `view()`).

### Native HTML over JavaScript

The mobile menu is a native [popover](https://developer.mozilla.org/en-US/docs/Web/API/Popover_API), which brings Escape and click-outside closing for free. The screenshots of the portfolio page open in a modal `<dialog>` through [invoker commands](https://developer.mozilla.org/en-US/docs/Web/API/Invoker_Commands_API), without a single line of JavaScript.

### A faster build and a lighter first paint

- The GitHub snapshot keys are converted to camelCase at build time, so the browser parses the JSON straight into typed external interfaces.
- My photo is an AVIF served through `<picture>`, with a PNG fallback.
- Icons are inline [Lucide](https://lucide.dev/) SVGs, one typed composable per icon, so no icon font is downloaded and only the icons the site uses end up in the bundle.

## The November 2026 build pass

Two months after the redesign I went through the build itself, borrowing what I had just done on the [Kore website](https://kore.ayfri.com), which runs on the same stack.

### 135 project pages that answered 404

Every repository of the [projects page](https://ayfri.com/projects/) had its own page, `/projects/{user}/{project}/`. Kobweb exports the routes it can list, and a route with parameters is not one of them, so none of those pages existed as a file. Cloudflare served `404.html` with a 404 status, and the single-page app then drew the right page on top. It looked fine in a browser, and it was a 404 for every crawler.

The fix is to hand Kobweb the full list of routes from the JSON snapshot. It only takes extra routes while Gradle configures the build, so the export reads the snapshot at configuration time:

```kotlin
kobweb {
	app {
		export {
			(projectPages.keys + articleRoutes).forEach { addExtraRoute(it) }
		}
	}
}
```

Articles are in that list too, and the export now fails if a page is missing, because Kobweb only logs a page that timed out and moves on. It went from 19 pages to 154.

### esbuild instead of webpack

The Kotlin compiler already links the site into ES modules. webpack was only there to turn them into one file, and SWC to minify it. [esbuild](https://esbuild.github.io/) does both in one pass. Kobweb depends on the webpack tasks by name, so they stay as disabled shells that pull the esbuild bundle in. The pages render the same, I compared the computed style of every element on twelve pages.

### Not running KSP for nothing

Kobweb finds the pages with a [KSP](https://kotlinlang.org/docs/ksp-overview.html) processor, which reads `@Page` functions and never looks inside a function body. KSP still analyzes the whole module on every change, so the build now hashes the declaration lines of the sources and skips the task while the hash stays the same. Setting `org.gradle.vfs.watch=true` also fixed builds that stalled for about 25 seconds on my Windows machine with file watching on `auto`.

| Measured on my machine in November 2026 | Before | After |
|---|---|---|
| Bundle step, minified script, Gradle startup included | 8.9 s | 3.4 s |
| Bundle step, dev script | 7.4 s | 4.0 s |
| Compile after changing a string in a page | 27 s | 5.5 s |
| Builds that stalled for about 25 s | 4 out of 18 | 0 out of 16 |
| Script size, brotli | 563 KB | 575 KB |
| Pages in the export | 19 | 154 |

## The December 2026 pass: articles as HTML

The site script was 2.59 MB, and a large share of it was the articles. The Kobweb Markdown plugin compiled each one into a composable, so the text of every article shipped in the script of every page.

The `generateArticles` task now renders each article to a `body.html` at build time. The article page loads it as a static block, and the exported page keeps its HTML, code highlighting included. The script went from 2.59 MB to 1.23 MB, and from 703 KB to 349 KB gzipped (measured). The project READMEs got the same treatment, and a small renderer for links and code spans replaced the [`marked`](https://marked.js.org/) dependency that was left for the site texts.

The exported script is now named after its content hash and served with `Cache-Control: public, max-age=31536000, immutable`, so a returning visitor downloads it again only when a build changed it.

## The current stack

As of December 2026: Kotlin 2.4.21 targeting ES2015 modules, Compose HTML 1.12.2, Kobweb 0.25.1, Gradle 9.9.1 with the configuration cache, esbuild 0.28.2 and commonmark-java 0.33.0.

Here is the home page after the redesign, in October 2026, and the July 2026 version right before it:

![The October 2026 version of the portfolio, with a hero next to an animated orbit around my photo, featured projects, top skills, experiences and articles](/images/building-portfolio/2026-10-screenshot.avif)

![The July 2026 version of the portfolio, with featured projects, a portfolio teaser, professional experience, about me, articles and contact sections on the home page](/images/building-portfolio/2026-07-screenshot.avif)

## Was it worth it

For a production app with a team, I would probably reach for [SvelteKit](https://svelte.dev/). For my own portfolio, Kotlin all the way down has been genuinely enjoyable. I refactor without fear, styling and logic live in the same typed world, and the build script grew into a little static-site generator tailored exactly to what I need.

If you want to poke around, the whole thing is [open source on GitHub](https://github.com/Ayfri/Portfolio). Clone it, run `./gradlew kobwebStart -t`, and you have the same live-reload setup I develop with every day.
