package io.github.ayfri.externals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.github.ayfri.utils.highlight
import kotlinx.browser.document
import org.w3c.dom.Element
import kotlin.js.Promise

external object Prism {
	val hooks: PrismHooks
	fun highlightAll()
	fun highlightAllUnder(container: Element)
}

external interface PrismHooks {
	fun add(name: String, callback: (PrismEnv) -> Unit)
}

external interface PrismEnv {
	val code: String
	val element: Element
	val language: String
	var highlightedCode: String
}

/** The languages the bundled Prism has no grammar for and the Lithe highlighter knows, `lithe` being a `.lithe` component. */
private val LITHE_LANGUAGES = setOf("lithe", "css", "shell", "sh", "bash", "powershell", "ps1", "console", "yaml", "yml", "toml")

/** Loads Prism and its CSS once, on the first page with code. The CSS goes first in `<head>` so `CodeTheme` overrides the stock theme. */
private val prism by lazy {
	Promise<Unit> { resolve, _ ->
		if (js("'Prism' in window") as Boolean) return@Promise resolve(Unit)
		val head = document.head!!
		document.querySelector("link[href='/prism.min.css']") ?: head.prepend(document.createElement("link").apply {
			setAttribute("rel", "stylesheet")
			setAttribute("href", "/prism.min.css")
		})
		val script = document.querySelector("script[src='/prism.min.js']") ?: document.createElement("script").apply {
			setAttribute("async", "")
			setAttribute("data-manual", "")
			setAttribute("src", "/prism.min.js")
			head.append(this)
		}
		script.addEventListener("load", { resolve(Unit) })
	}.then {
		extendGrammars()
		/** Prism escapes the code of a language it has no grammar for, then runs `before-insert`, so line numbers and the copy button still come from Prism. */
		Prism.hooks.add("before-insert") { env ->
			if (env.language in LITHE_LANGUAGES) env.highlightedCode = highlight(env.code, env.language)
		}
		/**
		 * Numbers the lines with the plugin's markup, `line-numbers` on the `pre` and a row of empty spans the stock CSS counts. The plugin
		 * measures every block with `getComputedStyle` (about 1 s on the kotlinx.serialization article at 4x CPU), but only for a `code`
		 * carrying `line-numbers`, which nothing sets: this hook runs after the plugin's own and adds the markup alone.
		 */
		Prism.hooks.add("complete") { env ->
			val pre = env.element.parentElement?.takeIf { it.tagName == "PRE" } ?: return@add
			if (env.code.isEmpty()) return@add
			pre.classList.add("line-numbers")
			env.element.append(document.createElement("span").apply {
				setAttribute("aria-hidden", "true")
				className = "line-numbers-rows"
				innerHTML = "<span></span>".repeat(env.code.removeSuffix("\n").count { it == '\n' } + 1)
			})
		}
	}
}

/** Prism misses most classes and calls: PascalCase is a class except after a dot (`Machin.Truc` is an entry), plus Kotlin `buildString {` and `{ k -> }`. */
private fun extendGrammars(): Unit = js("""
	['javascript', 'typescript', 'kotlin'].forEach(function (lang) {
		Prism.languages.insertBefore(lang, 'operator', { 'type-name': { pattern: /(^|[^.$\w])[A-Z](?=[$\w]*[a-z])[$\w]*/, lookbehind: true, alias: 'class-name' } });
	});
	Prism.languages.insertBefore('kotlin', 'operator', {
		'lambda-call': { pattern: /\b[a-z_]\w*(?=\s*\{)/, alias: 'function' },
		'lambda-parameter': { pattern: /(\{\s*)[\w\s,()]+?(?=\s*->)/, lookbehind: true, alias: 'parameter', inside: { punctuation: /[(),]/ } }
	});
""")

@Composable
fun HighlightCode() = LaunchedEffect(Unit) {
	prism.then { Prism.highlightAll() }
}

/** Highlights the code blocks under [container], once Prism has loaded. */
fun highlightCode(container: Element) {
	prism.then { Prism.highlightAllUnder(container) }
}
