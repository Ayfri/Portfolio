import com.google.devtools.ksp.gradle.KspAATask
import com.varabyte.kobweb.common.text.ensureSurrounded
import com.varabyte.kobweb.common.text.splitCamelCase
import com.varabyte.kobweb.gradle.application.util.configAsKobwebApplication
import kotlinx.html.*
import org.commonmark.ext.autolink.AutolinkExtension
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.Code
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.Heading
import org.commonmark.node.Image
import org.commonmark.node.Node
import org.commonmark.node.Text
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.AttributeProvider
import org.commonmark.renderer.html.HtmlRenderer
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrLink
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

buildscript {
	repositories {
		mavenCentral()
	}

	/** CommonMark and the GFM extensions behind `MarkdownHtml`, which renders Markdown to HTML at build time. */
	dependencies {
		classpath(libs.commonmark)
		classpath(libs.commonmark.ext.autolink)
		classpath(libs.commonmark.ext.gfm.strikethrough)
		classpath(libs.commonmark.ext.gfm.tables)
		classpath(libs.commonmark.ext.task.list.items)
	}
}

plugins {
	alias(libs.plugins.kotlin.compose)
	alias(libs.plugins.kotlin.js.plain.objects)
	alias(libs.plugins.kotlin.multiplatform)

	alias(libs.plugins.kobweb.application)
}

group = "io.github.ayfri"
version = "1.0-SNAPSHOT"

repositories {
	google()
	mavenCentral()
	maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
}

operator fun <K : Any, V : Any> MapProperty<K, V>.set(key: K, value: V) {
	put(key, value)
}

val portfolioGeneratedResourcesRoot = layout.buildDirectory.dir("generated/portfolio-resources")
val portfolioGeneratedKotlinRoot = layout.buildDirectory.dir("generated/portfolio-data/src/jsMain/kotlin")
val portfolioProjectsResourcesRoot = layout.buildDirectory.dir("generated/portfolio-projects")
val portfolioArticlesResourcesRoot = layout.buildDirectory.dir("generated/portfolio-articles")

/** `result.json` of the `api` branch, with camelCased keys. */
abstract class PortfolioSnapshot : ValueSource<String, ValueSourceParameters.None> {
	override fun obtain(): String {
		val connection = URI("https://raw.githubusercontent.com/Ayfri/Portfolio/api/result.json").toURL().openConnection() as HttpURLConnection
		if (connection.responseCode != 200) throw GradleException("Error while downloading data, response code: ${connection.responseCode}")

		// Keys are camelCased here so the browser can `JSON.parse` straight into the external interfaces,
		// instead of walking every object of the snapshot through a reviver on first paint.
		return groovy.json.JsonOutput.toJson(camelCaseKeys(groovy.json.JsonSlurper().parseText(connection.inputStream.readBytes().decodeToString())))
	}

	private fun snakeToCamel(key: String) = key.split('_').mapIndexed { i, part ->
		if (i == 0) part else part.replaceFirstChar(Char::uppercase)
	}.joinToString("")

	private fun camelCaseKeys(node: Any?): Any? = when (node) {
		is Map<*, *> -> node.entries.associate { (k, v) -> snakeToCamel(k as String) to camelCaseKeys(v) }
		is List<*> -> node.map { camelCaseKeys(it) }
		else -> node
	}
}

/** Renders Markdown to HTML with the GitHub extensions, in an `object` since task lambdas can't capture script functions. */
object MarkdownHtml {
	private val extensions = listOf(TablesExtension.create(), StrikethroughExtension.create(), AutolinkExtension.create(), TaskListItemsExtension.create())
	private val parser = Parser.builder().extensions(extensions).build()
	private val readmeRenderer = HtmlRenderer.builder().extensions(extensions).build()
	private val articleRenderer = HtmlRenderer.builder().extensions(extensions).attributeProviderFactory { ArticleAttributes() }.build()

	/**
	 * What the article layout and its stylesheet expect of the body: an `id` on every heading, built the way Kobweb's Markdown plugin built them
	 * so the anchors of the published pages keep working, lazy images, and `language-none` on a code block without a language, which Prism
	 * needs to number its lines. A provider lives for one render, which is the scope of the heading ids.
	 */
	private class ArticleAttributes : AttributeProvider {
		private val ids = mutableSetOf<String>()

		/** The text of the nodes under this one, joined with commas like Kobweb joined them: a heading with a code span gives "Text , code". */
		private fun Node.nestedLiteral(): String = when (this) {
			is Text -> literal
			is Code -> literal
			else -> generateSequence(firstChild) { it.next }.joinToString { it.nestedLiteral() }
		}

		/** A heading whose id is taken gets `-2`, `-3` and so on. */
		private fun headingId(heading: Heading): String {
			val base = heading.nestedLiteral().map { if (it.isLetterOrDigit()) it.lowercase() else "-" }.joinToString("")
				.replace(Regex("--+"), "-").removePrefix("-").removeSuffix("-")
			var id = base
			var count = 2
			while (!ids.add(id)) id = "$base-${count++}"
			return id
		}

		override fun setAttributes(node: Node, tagName: String, attributes: MutableMap<String, String>) {
			when {
				node is Heading -> attributes["id"] = headingId(node)
				node is Image -> {
					attributes["loading"] = "lazy"
					attributes["decoding"] = "async"
				}
				node is FencedCodeBlock && tagName == "code" -> attributes.putIfAbsent("class", "language-none")
			}
		}
	}

	fun readme(markdown: String): String = readmeRenderer.render(parser.parse(markdown))

	fun article(markdown: String): String = articleRenderer.render(parser.parse(markdown))
}

/**
 * The part of the GitHub snapshot the site publishes and the files derived from it. It is an `object`, like `KspDeclarations`, because a task
 * lambda that called a script function would capture the script, which the configuration cache can't serialize.
 */
object PortfolioProjects {
	/** A repository without recent activity or a second star only links to GitHub. */
	private const val ACTIVE_DAYS = 1095L
	private val relativeUrl = Regex("""((?:src|href)="|\]\()([^")\s]+)""")
	private val scheme = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:""")

	/** The repositories of `json`, split by the one rule every consumer shares: stars above one, or pushed or created within [ACTIVE_DAYS] days. */
	@Suppress("UNCHECKED_CAST")
	class Snapshot(json: String) {
		val repos = (groovy.json.JsonSlurper().parseText(json) as Map<String, Any?>).getValue("repos") as List<Map<String, Any?>>
		private val today = LocalDate.now()
		private val split = repos.partition { repo ->
			(repo["stargazersCount"] as Int) > 1 || listOf("pushedAt", "createdAt").any {
				ChronoUnit.DAYS.between(LocalDate.parse((repo[it] as String).take(10)), today) <= ACTIVE_DAYS
			}
		}
		val kept = split.first
		val removed = split.second

		/** Counted over every repository, the home page shows them as the GitHub totals. */
		val stats = mapOf("repositories" to repos.size, "stars" to repos.sumOf { it["stargazersCount"] as Int })
	}

	/** The `val`s of the `external interface` [name] in `data/Entities.kt`. */
	private fun fields(entities: String, name: String) =
		Regex("""interface $name \{([^}]*)}""").find(entities)!!.groupValues[1].let { body -> Regex("""val (\w+)""").findAll(body).map { it.groupValues[1] }.toList() }

	/** The Kotlin side of the snapshot: the kept repositories, reduced to the fields `Entities.kt` reads and `hasReadme` in place of the README. */
	@Suppress("UNCHECKED_CAST")
	fun kotlinJson(snapshot: Snapshot, entities: String): String {
		val owner = fields(entities, "PartialUser")
		val repository = fields(entities, "GitHubRepository")
		fun Map<String, Any?>.pick(names: List<String>): Map<String, Any?> = names.associateWith { name ->
			check(name in this || name == "hasReadme") { "The snapshot has no '$name', read by Entities.kt." }
			when (name) {
				"hasReadme" -> !(this["readmeContent"] as String?).isNullOrBlank()
				"owner" -> (this[name] as Map<String, Any?>).pick(owner)
				else -> this[name]
			}
		}

		return groovy.json.JsonOutput.toJson(mapOf("stats" to snapshot.stats, "repos" to snapshot.kept.map { it.pick(repository) }))
	}

	/** README links and images are relative to the repository, so they are rewritten to its raw files. */
	fun readmeHtml(repo: Map<String, Any?>): String? {
		val readme = (repo["readmeContent"] as String?)?.takeIf { it.isNotBlank() } ?: return null
		return MarkdownHtml.readme(readme.replace(relativeUrl) { match ->
			val (prefix, url) = match.destructured
			if (url.startsWith("#") || scheme.containsMatchIn(url)) match.value
			else "$prefix${repo["htmlUrl"]}/raw/${repo["defaultBranch"]}/${url.removePrefix("./").removePrefix("/")}"
		})
	}

	/** The project pages of the repositories the snapshot no longer lists send to GitHub, which is where their old links lead. */
	fun redirects(snapshot: Snapshot) = snapshot.removed.joinToString("") { "/projects/${it["fullName"]}/ ${it["htmlUrl"]} 301\n" }
}

/**
 * The Markdown articles, read for the generated `articlesEntries`, the HTML of their bodies and the LLM files. It is an `object` for the same
 * reason as [PortfolioProjects].
 */
object Articles {
	private val frontMatterKey = Regex("""^([\w-]+):\s*(.*)$""")
	/** `(?U)` makes `\s` match the non-breaking space and the other Unicode spaces, as it does in JavaScript. */
	private val wordSeparator = Regex("(?U)\\s+")
	private val heading = Regex("(?mU)^(#{1,6})\\s+(.+)$")
	private val codeBlock = Regex("```[\\s\\S]*?```")
	private val markdownImage = Regex("""(?U)!\[[^\]]*\]\((/[^)\s]+)""")
	private val requiredFields = listOf("title", "description", "date-created", "date-modified", "nav-title", "routeOverride")

	/** An article file: its front matter fields, and [content], the Markdown after them. */
	class Source(val file: File) {
		private val text = file.readText()
		val content = text.substringAfter("\n---")
		val body = content.trim()
		private val fields: Map<String, String>

		init {
			val lines = text.lines()
			val end = lines.drop(1).indexOfFirst { it.trim() == "---" } + 1
			if (lines.first().trimStart('﻿').trim() != "---" || end == 0) throw GradleException("'${file.name}' has no front matter.")

			fields = lines.subList(1, end)
				.mapNotNull { frontMatterKey.find(it)?.destructured }
				.associate { (key, value) -> key to value.trim().removeSurrounding("\"").removeSurrounding("'") }
			val missing = requiredFields.filter { fields[it].isNullOrBlank() }
			if (missing.isNotEmpty()) throw GradleException("'${file.name}' is missing the front matter fields $missing.")

			val invalidDates = listOf("date-created", "date-modified").filter { runCatching { LocalDate.parse(fields.getValue(it)) }.isFailure }
			if (invalidDates.isNotEmpty()) throw GradleException("'${file.name}' has invalid dates in $invalidDates, expected yyyy-MM-dd.")
		}

		val title = fields.getValue("title")
		val description = fields.getValue("description")
		val navTitle = fields.getValue("nav-title")
		val created = fields.getValue("date-created")
		val modified = fields.getValue("date-modified")
		val image = fields["image"]
		val keywords = fields["keywords"]?.split(Regex(",\\s*")) ?: emptyList()
		val slug = fields.getValue("routeOverride").removeSuffix("/index").trim('/').removePrefix("articles/")
		val path = "/articles/$slug/"
	}

	fun read(dir: File) = (dir.listFiles() ?: emptyArray()).filter { it.extension == "md" }.sortedBy { it.name }.map(::Source)

	private fun String.literal() = "\"" + replace("\\", "\\\\").replace("\"", "\\\"").replace("$", $$"""${"$"}""") + "\""

	/** Dates are formatted as "2023-11-13" and become midnight in Paris, e.g. "2023-11-13T00:00:00+01:00". */
	private fun String.atParisMidnight() =
		LocalDate.parse(this).atStartOfDay(ZoneId.of("Europe/Paris")).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

	/** `articles.kt`: the metadata, reading time, headings and image of every article, newest first, which the pages and the related list read. */
	fun entriesKotlin(articles: List<Source>) = buildString {
		appendLine("// This file is generated. Modify the build script if you need to change it.")
		appendLine()
		appendLine("package io.github.ayfri")
		appendLine()
		appendLine("import io.github.ayfri.data.ArticleEntry")
		appendLine()
		appendLine("val articlesEntries = listOf${if (articles.isEmpty()) "<ArticleEntry>" else ""}( ")

		articles.sortedByDescending { it.created.atParisMidnight() }.forEach { article ->
			val readingTime = maxOf(1, (article.content.split(wordSeparator).size / 250.0).roundToInt())
			/** Code blocks are dropped first because comment lines would be picked up as headings. */
			val headings = heading.findAll(article.content.replace(codeBlock, "")).joinToString {
				"${it.groupValues[1].length} to ${it.groupValues[2].trim().literal()}"
			}
			val image = (article.image ?: markdownImage.find(article.content)?.groupValues?.get(1))?.literal()

			appendLine("	ArticleEntry(${article.path.literal()},")
			appendLine("		\"${article.created.atParisMidnight()}\",")
			appendLine("		${article.title.literal()},")
			appendLine("		${article.description.literal()},")
			appendLine("		${article.navTitle.literal()},")
			appendLine("		listOf(${article.keywords.joinToString { it.literal() }}),")
			appendLine("		\"${article.modified.atParisMidnight()}\",")
			appendLine("		$readingTime,")
			appendLine("		$image,")
			appendLine("		listOf($headings)")
			appendLine("	),")
		}

		appendLine(")")
	}
}

val portfolioSnapshot = providers.of(PortfolioSnapshot::class.java) {}

/** Kobweb only takes extra export routes eagerly, so the export downloads the snapshot at configuration time and writes that same copy. */
val exportSnapshot: String? = portfolioSnapshot.takeIf { gradle.startParameter.taskNames.any { it.substringAfterLast(':') == "kobwebExport" } }?.get()

/** Every project page route with the date of its last update, empty outside the export. */
val projectPages: Map<String, String> = exportSnapshot?.let { json ->
	PortfolioProjects.Snapshot(json).kept.associate { "/projects/${it["fullName"]}/" to (it["updatedAt"] as String).take(10) }
}.orEmpty()

/** Every article route, which the export takes at configuration time like the project pages, empty outside the export. */
val articleRoutes: List<String> = if (exportSnapshot == null) emptyList() else Articles.read(file("src/jsMain/resources/markdown/articles")).map { it.path }

val generateArticlesTask = tasks.register("generateArticles") {
	group = "build"
	description = "Generate the article entries as Kotlin and the HTML body of every article."

	val articleDir = layout.projectDirectory.dir("src/jsMain/resources/markdown/articles")
	val kotlinOutFile = portfolioGeneratedKotlinRoot.map { it.file("io/github/ayfri/articles.kt") }
	val bodiesOut = portfolioArticlesResourcesRoot.map { it.dir("public/articles") }

	inputs.dir(articleDir)
	outputs.file(kotlinOutFile)
	outputs.dir(bodiesOut)

	doLast {
		val articles = Articles.read(articleDir.asFile)
		kotlinOutFile.get().asFile.apply { parentFile.mkdirs() }.writeText(Articles.entriesKotlin(articles))

		val bodies = bodiesOut.get().asFile.apply { deleteRecursively() }
		articles.forEach { bodies.resolve("${it.slug}/body.html").apply { parentFile.mkdirs() }.writeText(MarkdownHtml.article(it.content)) }
		logger.lifecycle("Generated articles.kt and ${articles.size} article bodies in '$bodies'")
	}
}

val downloadDataTask = tasks.register("downloadData") {
	group = "build"
	description = "Download the portfolio GitHub snapshot, then write its Kotlin copy, the rendered README of each project and the redirects of the dropped ones."

	val entities = layout.projectDirectory.file("src/jsMain/kotlin/io/github/ayfri/data/Entities.kt")
	val kotlinOutFile = portfolioGeneratedKotlinRoot.map { it.file("io/github/ayfri/data/PortfolioSnapshot.kt") }
	val projectsOut = portfolioProjectsResourcesRoot.map { it.dir("public") }
	val download = portfolioSnapshot
	val snapshot = exportSnapshot

	inputs.file(entities)
	outputs.file(kotlinOutFile)
	outputs.dir(projectsOut)
	/** Dev builds keep the snapshot they have, `--rerun` refreshes it. The export always writes the copy its routes come from. */
	outputs.upToDateWhen { snapshot == null }

	doLast {
		val data = PortfolioProjects.Snapshot(snapshot ?: download.get())
		val json = PortfolioProjects.kotlinJson(data, entities.asFile.readText())

		kotlinOutFile.get().asFile.apply {
			parentFile.mkdirs()
			writeText(
				listOf(
					"package io.github.ayfri.data",
					"",
					"internal val portfolioSnapshotJson = \"\"\"",
					json.replace("$", $$"""${'$'}"""),
					"\"\"\"",
				).joinToString("\n")
			)
		}

		val publicDir = projectsOut.get().asFile.apply { deleteRecursively() }
		var readmes = 0
		data.kept.forEach { repo ->
			val html = PortfolioProjects.readmeHtml(repo) ?: return@forEach
			publicDir.resolve("projects/${repo["fullName"]}/readme.html").apply { parentFile.mkdirs() }.writeText(html)
			readmes++
		}
		publicDir.resolve("_redirects").writeText(PortfolioProjects.redirects(data))

		logger.lifecycle(
			"Generated '${kotlinOutFile.get()}' (${json.length / 1024} KiB), $readmes READMEs and ${data.removed.size} redirects out of ${data.repos.size} repositories",
		)
	}
}

/**
 * The faces of JetBrains Mono the site uses (regular, medium and bold, plus the regular italic of code comments), pinned to a release. They sit
 * inline in the head because a linked stylesheet, even one preloaded, ends up render-blocking in the exported HTML. The Google Fonts link has no
 * `preconnect`, since Cloudflare Fonts serves that stylesheet and its files from the site's own origin.
 */
val jetBrainsMonoFaces = listOf(Triple("Regular", 400, "normal"), Triple("Italic", 400, "italic"), Triple("Medium", 500, "normal"), Triple("Bold", 700, "normal"))
	.joinToString("") { (file, weight, fontStyle) ->
		"@font-face{font-family:'JetBrains Mono';font-style:$fontStyle;font-weight:$weight;font-display:swap;" +
			"src:url(https://cdn.jsdelivr.net/gh/JetBrains/JetBrainsMono@2.304/fonts/webfonts/JetBrainsMono-$file.woff2) format('woff2')}"
	}

/**
 * Arial and Courier New (or their metric clones) resized to the metrics of Source Sans 3 and JetBrains Mono, so the text keeps its line
 * breaks and the layout stays put when the web fonts replace them (the swap alone measured a CLS of 0.30 on `/articles/`). Computed like
 * Next.js does, from the latin upright faces (Source Sans 3 v20, JetBrains Mono 2.304) and the average width of English text.
 */
val fallbackFaces = listOf(
	"Source Sans 3" to "local('Arial'),local('Arimo'),local('Liberation Sans');size-adjust:89.83%;ascent-override:113.99%;descent-override:44.53%",
	"JetBrains Mono" to "local('Courier New'),local('Cousine'),local('Liberation Mono');size-adjust:99.98%;ascent-override:102.02%;descent-override:30%",
).joinToString("") { (font, metrics) -> "@font-face{font-family:'$font Fallback';src:$metrics;line-gap-override:0%}" }

kobweb {
	app {
		export {
			includeSourceMap = false
			/** Playwright's 30 s default leaves no headroom for project pages, whose `load` waits on README images hosted on GitHub. */
			timeout = 90.seconds
			(projectPages.keys + articleRoutes).forEach { addExtraRoute(it) }
		}

		index {
			val url = "https://ayfri.com"
			val author = "Pierre Roy"
			val twitterHandle = "@Ayfri_"

			val description = "Pierre Roy (Ayfri), a French full-stack and AI developer and open-source creator. " +
				"Projects, experience and a technical blog on Kotlin, Kore and web development."

			globals["author"] = author
			globals["description"] = description
			globals["url"] = url

			faviconPath = "/logo.png"

			head.apply {
				add {
					fun HEAD.meta(property: String, content: String) {
						meta {
							attributes["property"] = property
							this.content = content
						}
					}

					meta(name = "Author", content = author)
					meta(name = "color-scheme", content = "dark")
					meta(name = "theme-color", content = "#0B0916")

					meta(property = "og:locale", content = "en_US")
					meta(property = "og:site_name", content = author)

					meta(name = "twitter:creator", content = twitterHandle)
					meta(name = "twitter:site", content = twitterHandle)

					link(rel = "describedby", href = "/llms.txt")
					link(href = "/feed.xml", rel = "alternate", type = "application/rss+xml") {
						attributes["title"] = "Pierre Roy's Blog"
					}
					link(href = "https://fonts.googleapis.com/css2?family=Source+Sans+3:ital,wght@0,300..800;1,300..800&display=swap", rel = "stylesheet")
					style {
						unsafe { raw(jetBrainsMonoFaces + fallbackFaces) }
					}

					script(src = "https://www.googletagmanager.com/gtag/js?id=G-TS3BHPVFKK", type = "text/javascript") {
						defer = true
					}

					script(type = "text/javascript") {
						unsafe {
							raw(
								"""
							function gtag(){dataLayer.push(arguments)}window.dataLayer=window.dataLayer||[],gtag('js',new Date),gtag('config','G-TS3BHPVFKK')
							""".trimIndent()
							)
						}
					}
				}
			}
		}
	}
}

kotlin {
	configAsKobwebApplication("portfolio")

	js {
		compilerOptions {
			target = "es2015"
			useEsClasses = true

			freeCompilerArgs.addAll(
				"-Xes-long-as-bigint",
				"-Xgenerate-polyfills=false",
				"-Xir-generate-inline-anonymous-functions",
				"-Xir-property-lazy-initialization",
				"-Xwarning-level=NOTHING_TO_INLINE:disabled",
			)
		}

		useEsModules()

		binaries.executable()
	}

	sourceSets {
		all {
			// `transitions`, `transform` and friends are all marked experimental, every stylesheet uses them.
			languageSettings.optIn("org.jetbrains.compose.web.ExperimentalComposeWebApi")
		}

		jsMain {
			resources.srcDir(files(portfolioGeneratedResourcesRoot).builtBy("generateSitemap", "generateLlmsFiles"))
			resources.srcDir(files(portfolioProjectsResourcesRoot).builtBy(downloadDataTask))
			resources.srcDir(files(portfolioArticlesResourcesRoot).builtBy("generateArticles"))
			kotlin.srcDir(portfolioGeneratedKotlinRoot)

			dependencies {
				/** esbuild bundles the site script (see bundleProductionSite), build time only. */
				implementation(devNpm("esbuild", libs.versions.esbuild.get()))
			}
		}
		commonMain {
			dependencies {
				implementation(libs.compose.html.core)
				implementation(libs.compose.runtime)
				implementation(libs.kobweb.core)
				implementation(libs.kobwebx.silk.icons.lucide)
				implementation(libs.kotlinx.wrappers.browser)
			}
		}
	}
}

val generateSitemapTask = tasks.register("generateSitemap") {
	group = "build"
	description = "Generate sitemap.xml listing all canonical URLs."

	val sitemapOut = portfolioGeneratedResourcesRoot.map { it.file("public/sitemap.xml") }
	val articleDir = layout.projectDirectory.dir("src/jsMain/resources/markdown/articles")
	val pagesDir = layout.projectDirectory.dir("src/jsMain/kotlin/io/github/ayfri/pages")

	val pages = projectPages

	inputs.dir(articleDir)
	inputs.dir(pagesDir)
	inputs.property("projectPages", pages)
	outputs.file(sitemapOut)

	doLast {
		val baseUrl = "https://ayfri.com"
		val routes = mutableListOf<String>()

		// Discover static routes from @Page-annotated Kotlin files under pages/. The annotation's own route wins over
		// the file path when it has one, so `@Page("/404")` is not published as `/errors/` and dynamic routes are skipped.
		val pageRegex = Regex("""@Page(?:\("([^"]*)"\))?""")
		pagesDir.asFile.walkTopDown()
			.filter { it.isFile && it.extension == "kt" }
			.forEach { file ->
				val override = pageRegex.find(file.readText())?.groupValues?.get(1) ?: return@forEach

				val route = if (override.isNotEmpty() && override.startsWith("/")) {
					override.removeSuffix("index").ensureSurrounded("/", "/")
				} else if (override.isNotEmpty()) {
					// A relative override is resolved against the file's own directory (e.g. `{user}/{project}`).
					val dir = file.parentFile.relativeTo(pagesDir.asFile).invariantSeparatorsPath
					("/$dir/$override").replace("//", "/").ensureSurrounded("/", "/")
				} else {
					val parts = file.relativeTo(pagesDir.asFile).invariantSeparatorsPath
						.removeSuffix(".kt")
						.split('/')
					buildString {
						append('/')
						parts.forEachIndexed { i, part ->
							if (part != "Index") {
								if (i > 0 && !endsWith('/')) append('/')
								append(part.splitCamelCase().joinToString("-") { it.lowercase() })
							}
						}
						if (!endsWith('/')) append('/')
					}
				}

				// `{}` marks a dynamic route with no single canonical URL; /404/ is served as a noindex error page.
				if (!route.contains('{') && route != "/404/") routes.add(route)
			}

		// Discover article routes + lastmod from markdown frontmatter
		val lastmodMap = mutableMapOf<String, String>()
		val routeRegex = Regex("""routeOverride:\s*(\S+)""")
		val dateRegex = Regex("""date-modified:\s*(\S+)""")
		for (f in articleDir.asFile.listFiles() ?: emptyArray()) {
			if (f.extension != "md") continue
			val content = f.readText()
			val routeOverride = routeRegex.find(content)?.groupValues?.getOrNull(1) ?: continue
			val dateModified = dateRegex.find(content)?.groupValues?.getOrNull(1) ?: continue
			var clean = routeOverride.removeSuffix("/index")
			if (!clean.endsWith('/')) clean += '/'
			lastmodMap[clean] = dateModified
			routes.add(clean)
		}

		/** Project pages come from the export's snapshot, dev builds list none. */
		lastmodMap += pages
		routes += pages.keys

		routes.sort()

		val xml = buildString {
			appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
			appendLine("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">")
			for (path in routes) {
				appendLine("  <url>")
				appendLine("    <loc>$baseUrl$path</loc>")
				lastmodMap[path]?.let { appendLine("    <lastmod>$it</lastmod>") }
				appendLine("  </url>")
			}
			appendLine("</urlset>")
		}

		val out = sitemapOut.get().asFile
		out.parentFile.mkdirs()
		out.writeText(xml)
		logger.lifecycle("Generated '${out}' (${xml.length} chars, ${routes.size} URLs)")
	}
}

class Link(val label: String, val url: String, val note: String)

val generateLlmsFilesTask = tasks.register("generateLlmsFiles") {
	group = "build"
	description = "Generate llms.txt, llms-full.txt, a Markdown copy of every article and the RSS feed for LLMs, agents and feed readers."

	val articleDir = layout.projectDirectory.dir("src/jsMain/resources/markdown/articles")
	val publicOut = portfolioGeneratedResourcesRoot.map { it.dir("public") }
	val articlesOut = publicOut.map { it.dir("articles") }
	val llmsOut = publicOut.map { it.file("llms.txt") }
	val llmsFullOut = publicOut.map { it.file("llms-full.txt") }
	val feedOut = publicOut.map { it.file("feed.xml") }

	inputs.dir(articleDir)
	outputs.dir(articlesOut)
	outputs.files(llmsOut, llmsFullOut, feedOut)

	doLast {
		val baseUrl = "https://ayfri.com"
		val name = "Pierre Roy (Ayfri)"
		val markdownLink = Regex("""\[([^\]]*)]\([^)]*\)""")

		val rootRelativeLink = Regex("""\]\(/(?!/)""")

		class Article(
			val slug: String,
			val title: String,
			val description: String,
			val created: String,
			val body: String,
			val modified: String,
			val image: String?,
		) {
			val url = "$baseUrl/articles/$slug/"
			private val cover = image?.let { "![$title]($baseUrl$it)\n\n" }.orEmpty()
			val markdown = "# $title\n\n> $description\n\nPublished $created, updated $modified. Canonical: $url\n\n$cover$body\n"
		}

		/** A missing field fails the build: `ArticleLayout` always links the Markdown copy, which would be a 404. */
		val articles = Articles.read(articleDir.asFile).map {
			Article(it.slug, it.title, it.description, it.created, it.body.replace(rootRelativeLink, "]($baseUrl/"), it.modified, it.image)
		}.sortedWith(compareByDescending<Article> { it.created }.thenBy { it.title })

		val articlesDir = articlesOut.get().asFile
		articlesDir.deleteRecursively()
		articles.forEach { article ->
			articlesDir.resolve("${article.slug}/index.md").apply { parentFile.mkdirs() }.writeText(article.markdown)
		}

		val summary = "Pierre Roy (Ayfri) is a French full-stack and AI developer and open-source creator. " +
			"This site is his portfolio and a technical blog on Kotlin, Kore (Minecraft datapacks) and web development."

		val pages = listOf(
			Link("Home", "$baseUrl/", "hero, featured projects and a short timeline"),
			Link("About me", "$baseUrl/about-me/", "his story, from first programs in 2014 to Kotlin, Minecraft modding, AI and web projects"),
			Link("Experiences", "$baseUrl/experiences/", "work and internships at Link2Brain, Eliophot, Ynov and BlueFrog"),
			Link("Skills", "$baseUrl/skills/", "languages, frameworks and tools, each backed by real projects"),
			Link("Portfolio", "$baseUrl/portfolio/", "how this Kotlin and Compose for Web portfolio was designed and built"),
			Link("Projects", "$baseUrl/projects/", "open-source projects on GitHub, searchable by language and tag"),
			Link("Blog", "$baseUrl/articles/", "all articles, searchable and filterable by tag"),
			Link("CV in English (PDF)", "$baseUrl/cv-en.pdf", "the resume in English"),
			Link("CV in French (PDF)", "$baseUrl/cv.pdf", "the resume in French"),
		)

		val optional = listOf(
			Link("All articles in one file", "$baseUrl/llms-full.txt", "every article above as a single Markdown document"),
			Link("RSS feed", "$baseUrl/feed.xml", "every article, newest first"),
			Link("GitHub", "https://github.com/Ayfri", "open-source projects and contributions"),
			Link("LinkedIn", "https://www.linkedin.com/in/pierre-roy-ayfri/", "professional profile"),
			Link("Portfolio source code", "https://github.com/Ayfri/Portfolio", "the source of this site"),
			Link("X", "https://x.com/ayfri_", "updates and announcements"),
			Link("Twitch", "https://www.twitch.tv/ayfri_", "live streams"),
			Link("Discord", "https://discord.gg/invite/BySjRNQ9Je", "community server"),
			Link("Kore documentation for LLMs", "https://kore.ayfri.com/llms.txt", "llms.txt of the Kore datapack library docs"),
		)

		val articleLinks = articles.map {
			Link(it.title, "${it.url}index.md", it.description.replace(markdownLink) { match -> match.groupValues[1] })
		}

		fun section(title: String, links: List<Link>) =
			"## $title\n\n" + links.joinToString("\n") { "- [${it.label}](${it.url}): ${it.note}" } + "\n"

		val intro = "Pierre is based in France and holds a Data Scientist Master's degree from Ynov Aix (2026). " +
			"He builds web products with Kotlin, Svelte and TypeScript, ships AI features in Python, " +
			"and maintains Kore, the Kotlin library used to generate Minecraft datapacks. " +
			"He worked as a full-stack developer at Eliophot (2023 to 2025) and as lead full-stack and AI developer at Link2Brain (2025 to 2026). " +
			"His side projects include PokéCards-Collector, Atom Clicker and GPT Images."

		llmsOut.get().asFile.writeText(
			listOf(
				"# $name\n\n> $summary\n\n$intro\n\nEvery HTML page on ayfri.com also returns Markdown when requested with an `Accept: text/markdown` header. Every article is also available as Markdown at `/articles/<slug>/index.md`.\n",
				section("Articles", articleLinks),
				section("Pages", pages),
				section("Optional", optional),
			).joinToString("\n")
		)

		llmsFullOut.get().asFile.writeText(
			"# $name - articles\n\n> $summary\n\n" + articles.joinToString("\n\n---\n\n") { it.markdown }
		)

		fun String.xml() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
		fun String.rfc1123() = LocalDate.parse(this).atStartOfDay(ZoneOffset.UTC).format(DateTimeFormatter.RFC_1123_DATE_TIME)

		val lastBuildDate = articles.maxOfOrNull { it.modified }?.takeIf { it.isNotBlank() }
		val items = articles.joinToString("\n") { article ->
			val pubDate = if (article.created.isBlank()) "" else "\n<pubDate>${article.created.rfc1123()}</pubDate>"
			val plainDescription = article.description.replace(markdownLink) { match -> match.groupValues[1] }.replace("`", "")
			"<item>\n<title>${article.title.xml()}</title>\n<link>${article.url}</link>\n" +
				"<guid isPermaLink=\"true\">${article.url}</guid>\n<description>${plainDescription.xml()}</description>$pubDate\n</item>"
		}

		feedOut.get().asFile.writeText(
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
				"<rss version=\"2.0\" xmlns:atom=\"http://www.w3.org/2005/Atom\">\n<channel>\n" +
				"<title>Pierre Roy's Blog</title>\n<link>$baseUrl/articles/</link>\n<description>${summary.xml()}</description>\n<language>en</language>\n" +
				(lastBuildDate?.let { "<lastBuildDate>${it.rfc1123()}</lastBuildDate>\n" } ?: "") +
				"<atom:link href=\"$baseUrl/feed.xml\" rel=\"self\" type=\"application/rss+xml\"/>\n$items\n</channel>\n</rss>\n"
		)

		logger.lifecycle("Generated llms.txt, llms-full.txt, feed.xml and ${articles.size} article Markdown files in '${publicOut.get()}'")
	}
}

tasks.named("jsProcessResources") {
	dependsOn(downloadDataTask, generateArticlesTask)
}

tasks.matching { it.name.endsWith("KotlinJs") }.configureEach {
	dependsOn(downloadDataTask, generateArticlesTask)
}

/** Kobweb logs a page that timed out and moves on, so without this check a missing project page ships as a 404. */
tasks.named("kobwebExport") {
	/** The full-stack layout, Kobweb's default, writes its pages one folder deeper than the static one. */
	val static = providers.gradleProperty("kobwebExportLayout").orNull == "STATIC"
	val pages = layout.projectDirectory.dir(if (static) ".kobweb/site" else ".kobweb/site/pages")
	val routes = projectPages.keys.toList() + articleRoutes
	doLast {
		val missing = routes.filterNot { pages.file("${it.removePrefix("/")}index.html").asFile.isFile }
		if (missing.isNotEmpty()) throw GradleException("The export has no page for $missing, see the timeouts above.")

		/**
		 * The site script gets its content hash in its name, so `public/_headers` can cache it for a year without a visitor ever running an
		 * old script against new pages.
		 */
		if (static) {
			val script = pages.file("portfolio.js").asFile
			val hash = MessageDigest.getInstance("SHA-256").digest(script.readBytes()).joinToString("") { "%02x".format(it) }.take(8)
			script.renameTo(script.resolveSibling("portfolio.$hash.js"))
			pages.asFile.walkTopDown().filter { it.extension == "html" }.forEach {
				it.writeText(it.readText().replace("src=\"/portfolio.js\"", "src=\"/portfolio.$hash.js\""))
			}
		}
	}
}

/**
 * esbuild bundles the modules the Kotlin compiler links, in place of webpack and SWC: a Gradle run of the bundle task takes 4.0 s where
 * webpack takes 7.4 s for the dev script and 3.4 s where it takes 8.9 s for the minified one, which is 2% larger once brotli-compressed
 * (575 KB against 563 KB). Its source maps point at the Kotlin files.
 */
mapOf(
	"Development" to listOf("--sourcemap=linked"),
	/** The export discards the source map (includeSourceMap = false), so the production bundle builds none. */
	"Production" to listOf("--legal-comments=none", "--minify", "--target=es2020"),
).forEach { (mode, options) ->
	val bundle = tasks.register<Exec>("bundle${mode}Site") {
		group = "build"
		description = "Bundles the ${mode.lowercase()} site script with esbuild, where `.kobweb/conf.yaml` reads it."

		val linked = tasks.named<KotlinJsIrLink>("compile${mode}ExecutableKotlinJs").flatMap { it.destinationDirectory }
		val nodeModules = layout.buildDirectory.dir("js/node_modules").get()
		val script = layout.buildDirectory.file("site-bundle/${mode.lowercase()}/portfolio.js")

		inputs.dir(linked).withPropertyName("linked")
		/** The lock the install writes stands for the npm packages the bundle takes in. */
		inputs.files(tasks.named("kotlinNpmInstall")).withPropertyName("npmInstall")
		outputs.dir(script.map { it.asFile.parentFile }).withPropertyName("bundle")

		// The linked modules sit outside the npm workspace, the npm packages they import resolve through NODE_PATH.
		environment("NODE_PATH", nodeModules.asFile.path)
		executable(project.extensions.getByType<NodeJsEnvSpec>().executable.get())
		args(nodeModules.file("esbuild/bin/esbuild").asFile.path, "--bundle", "--format=iife", "--log-level=warning")
		args(options)
		argumentProviders += CommandLineArgumentProvider {
			listOf(linked.get().file("portfolio.mjs").asFile.path, "--outfile=${script.get().asFile.path}")
		}
	}

	// Kobweb's start and export tasks depend on the webpack task by name: it stays as an empty shell pulling the bundle in, and the
	// copy of the linked modules into the npm workspace, made for webpack alone, is skipped with it.
	tasks.named("js${mode}ExecutableCompileSync") {
		enabled = false
	}
	tasks.named("jsBrowser${mode}Webpack") {
		enabled = false
		dependsOn(bundle)
	}
}

/**
 * The declaration scan behind the `kspKotlinJs` skip below. It lives in an `object` because calls to it are static: a task lambda that
 * called a script function would capture the script, which the configuration cache can't serialize.
 */
object KspDeclarations {
	/**
	 * A package, an annotation, the supertypes closing a constructor, a class-like declaration or a line naming Silk's `CssStyle` or
	 * `Keyframes`: the lines a class hierarchy and the Silk style properties are read from.
	 */
	private val declarationLine = Regex("""^\s*(?:package\s|@|\)\s*:)|(?:^|\s)(?:class|interface|object|typealias)\s+[\w`]|\b(?:CssStyle|Keyframes)""")

	/**
	 * Hashes the declaration lines of [sources] together with the identity of the [processors] reading them and their [options], so the
	 * result survives any edit of a function or property body. A top-level annotation brings the line it marks along, the signature of an
	 * annotated function. It misses a supertype or a parameter wrapped onto a line of its own, a supertype whose import changes, and a
	 * Silk style variant, whose line names neither type.
	 */
	fun digest(sources: Iterable<File>, processors: Iterable<File>, options: Map<String, String>): String {
		val digest = MessageDigest.getInstance("SHA-256")
		digest.update(options.toSortedMap().toString().toByteArray())
		processors.sortedBy { it.path }.forEach { digest.update("${it.path}:${it.length()}:${it.lastModified()}".toByteArray()) }
		sources.sortedBy { it.path }.parallelStream().map { file ->
			buildString {
				append(file.path)
				var annotated = false
				file.forEachLine { line ->
					if (annotated || declarationLine.containsMatchIn(line)) append(line)
					annotated = line.startsWith("@")
				}
			}
		}.forEachOrdered { digest.update(it.toByteArray()) }
		return digest.digest().joinToString("") { "%02x".format(it) }
	}
}

/**
 * Skips `kspKotlinJs` while the digest of the declaration lines is unchanged. Kobweb's processor reads annotated functions and `CssStyle`
 * or `Keyframes` properties, never a body, and this site declares no such property. KSP rebuilds its analysis of the whole module for any
 * edited file, 27 s here: an edited string compiles in 5.5 s without it. When the scan misses a changed page or supertype, the code
 * generated from the stale output stops compiling, where a missed Silk style only loses its CSS. `-Pportfolio.ksp` forces the run.
 */
tasks.withType<KspAATask>().matching { it.name == "kspKotlinJs" }.configureEach {
	val digestFile = layout.buildDirectory.file("kspDeclarations/$name.sha256")
	val forced = providers.gradleProperty("portfolio.ksp").isPresent
	val generated = kspConfig.outputBaseDir.asFileTree
	val options = kspConfig.processorOptions
	val processors = kspConfig.processorClasspath
	val sources = (kspConfig.sourceRoots + kspConfig.commonSourceRoots).asFileTree.matching { include("**/*.kt") }

	outputs.file(digestFile).withPropertyName("declarationDigest")
	onlyIf("a declaration changed since its last run") {
		val previous = digestFile.get().asFile
		forced || generated.isEmpty || !previous.exists() || previous.readText() != KspDeclarations.digest(sources, processors, options.get())
	}
	doLast {
		digestFile.get().asFile.writeText(KspDeclarations.digest(sources, processors, options.get()))
	}
}
