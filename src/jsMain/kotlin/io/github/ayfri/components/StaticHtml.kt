package io.github.ayfri.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.varabyte.kobweb.core.AppGlobals
import com.varabyte.kobweb.core.isExporting
import io.github.ayfri.articlesEntries
import io.github.ayfri.data.portfolioData
import io.github.ayfri.externals.highlightCode
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Div
import org.w3c.dom.Element
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLDivElement
import org.w3c.dom.asList
import org.w3c.xhr.XMLHttpRequest
import web.navigator.navigator
import kotlin.js.Promise

/** Marks a block whose HTML came from the exported page, where Prism already ran and the copy buttons have no listener. */
private const val KEPT = "data-kept"
private const val COPY_BUTTON = ".copy-to-clipboard-button"

/** The `[data-html]` blocks of the loaded page by source, until a [StaticHtml] of the same source takes its block. */
private val prerendered = mutableMapOf<String, Element>()

/** Every source asked for so far: [listenToStaticHtml] starts the request of the page a click opens, and [StaticHtml] reuses it. */
private val fetched = mutableMapOf<String, Promise<String>>()

/**
 * Keeps the [StaticHtml] blocks of the exported page, highlighted code included. Kobweb's generated `main` calls `initKobweb` before it empties
 * the root it renders into, so this has to run first there: afterwards the blocks are gone from the document.
 */
fun keepPrerenderedHtml() {
	document.querySelectorAll("[data-html]").asList().forEach { prerendered[(it as Element).getAttribute("data-html")!!] = it }
}

/**
 * Two document listeners. The first fetches the block of the page behind a link as soon as the pointer goes down, which saves the duration
 * of the click. The second makes the copy buttons of kept blocks work, since Prism only wires the buttons it creates.
 */
fun listenToStaticHtml() {
	document.addEventListener("pointerdown", { event ->
		val anchor = (event.target as? Element)?.closest("a[href]") as? HTMLAnchorElement ?: return@addEventListener
		if (anchor.origin == window.location.origin) staticHtmlSource(anchor.pathname)?.let(::fetchHtml)
	}, true)

	document.addEventListener("click", { event ->
		val button = (event.target as? Element)?.closest("[$KEPT] $COPY_BUTTON") ?: return@addEventListener
		val code = button.closest(".code-toolbar")?.querySelector("pre > code") ?: return@addEventListener
		navigator.clipboard.writeTextAsync(code.textContent.orEmpty()).then {
			button.setCopyState("copy-success", "Copied!")
			window.setTimeout({ button.setCopyState("copy", "Copy") }, 2000)
		}
	})
}

/** The same state attribute and label as Prism's own button, which the stylesheet reads. */
private fun Element.setCopyState(state: String, label: String) {
	setAttribute("data-copy-state", state)
	firstElementChild?.textContent = label
}

/** The HTML source of the block a route shows, `null` for the routes without one. */
private fun staticHtmlSource(path: String) = when {
	articlesEntries.any { it.path == path } -> "${path}body.html"
	portfolioData.repos.any { "/projects/${it.fullName}/" == path && it.hasReadme } -> "${path}readme.html"
	else -> null
}

private fun fetchHtml(src: String): Promise<String> = fetched.getOrPut(src) {
	window.fetch(src).then { response ->
		check(response.ok) { "$src answered ${response.status}." }
		response.text()
	}.unsafeCast<Promise<String>>()
}

/** The export snapshots the page right after `load`, which does not wait for a request made during composition, so it reads the block synchronously. */
private fun fetchSync(src: String) = XMLHttpRequest().run {
	open("GET", src, false)
	send()
	check(status.toInt() == 200) { "$src answered $status." }
	responseText
}

/**
 * A block of HTML generated at build time and served as a file, which keeps its text out of the site script: the body of an article or the
 * README of a project. The block of the exported page is reused when the browser loaded it, [onReady] runs once the HTML is in the element.
 */
@Composable
fun StaticHtml(src: String, attrs: AttrsScope<HTMLDivElement>.() -> Unit = {}, onReady: () -> Unit = {}) = key(src) {
	Div({
		attrs()
		attr("data-html", src)
		ref { div ->
			val kept = prerendered.remove(src)
			when {
				kept != null -> {
					div.append(*kept.childNodes.asList().toTypedArray())
					div.setAttribute(KEPT, "")
					onReady()
				}

				AppGlobals.isExporting -> {
					div.innerHTML = fetchSync(src)
					onReady()
					highlightCode(div)
				}

				else -> fetchHtml(src).then {
					div.innerHTML = it
					onReady()
					highlightCode(div)
				}
			}
			onDispose {}
		}
	})
}
