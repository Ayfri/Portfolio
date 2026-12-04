package io.github.ayfri.externals

import io.github.ayfri.utils.highlight
import kotlinx.browser.document
import org.w3c.dom.Element
import kotlin.js.Promise

external object Prism {
	val hooks: PrismHooks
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
		mcfunctionGrammar()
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

/**
 * Adds the `mcfunction` grammar of the Kore website, one command per line. Token order is matching order: the greedy tokens (strings, selectors,
 * compounds, brackets) run before the word-level ones, which would otherwise match inside them. Aliases reuse the stock token colors, and
 * the nesting depth of `{}` and `[]` is fixed at 4 because a regex cannot recurse.
 */
private fun mcfunctionGrammar(): Unit = js($$"""
	var BOOLEAN = /\b(?:true|false|True|False)\b/.source;
	var RANGE = /\.\.\.?/.source;
	var ESCAPED_STRING = /"(?:\\.|[^\\"\r\n])*"/.source;
	var QUOTED_STRING = ESCAPED_STRING + '|' + /'(?:\\.|[^\\'\r\n])*'/.source;
	var NUMBER = /[+-]?(?:\d+(?:\.\d+)?|\.\d+)(?:[eE][+-]?\d+)?[bBsSlLfFdD]?(?!\w)/.source;
	var UNQUOTED = /[^{}\[\]"']/.source;
	var body = UNQUOTED + '|' + QUOTED_STRING;
	for (var i = 0; i < 4; i++) body = UNQUOTED + '|' + QUOTED_STRING + '|\\{(?:' + body + ')*\\}|\\[(?:' + body + ')*\\]';
	var BRACKETS = '\\[(?:' + body + ')*\\]';
	var COMPOUND = '\\{(?:' + body + ')*\\}';
	var EMBEDDED_NUMBER = '(?<![\\w.])' + NUMBER;
	var RESOURCE_NAME = /(?<![\w.:\/-])#?[a-z_][a-z0-9_\.-]*:[a-z0-9_\.\/-]+/.source;

	function quotedString() { return { pattern: new RegExp(QUOTED_STRING), greedy: true }; }
	function resourceName() { return { pattern: new RegExp(RESOURCE_NAME), alias: 'function' }; }

	function compoundBody() {
		return {
			placeholder: PLACEHOLDER,
			quotedKey: { pattern: new RegExp('(?:' + QUOTED_STRING + ')(?=\\s*[:=])'), greedy: true, alias: 'property' },
			string: quotedString(),
			property: /[\w.+-]+(?=\s*[:=])/,
			keyword: /(?<=\[)[BIL](?=;)/,
			operator: new RegExp(RANGE),
			number: new RegExp(EMBEDDED_NUMBER),
			boolean: new RegExp(BOOLEAN),
			punctuation: /[{}\[\](),;:=]/
		};
	}

	function bracketBody() {
		return {
			placeholder: PLACEHOLDER,
			string: quotedString(),
			compound: { pattern: new RegExp(COMPOUND), greedy: true, inside: compoundBody() },
			property: /[\w.:\/+-]+(?=\s*=)/,
			resourceName: resourceName(),
			operator: new RegExp(RANGE + '|[=!]'),
			number: new RegExp(EMBEDDED_NUMBER),
			boolean: new RegExp(BOOLEAN),
			punctuation: /[{}\[\](),;:]/
		};
	}

	function selectorArguments() {
		return {
			placeholder: PLACEHOLDER,
			string: quotedString(),
			compound: { pattern: new RegExp(COMPOUND), greedy: true, inside: compoundBody() },
			'selector-tag': { pattern: /\w+(?=\s*=)/, alias: 'keyword' },
			boolean: new RegExp(BOOLEAN),
			uuid: /\b[0-9a-fA-F]+(?:-[0-9a-fA-F]+){4}\b/,
			resourceName: resourceName(),
			operator: new RegExp(RANGE + '|[=!,]'),
			number: new RegExp(EMBEDDED_NUMBER),
			punctuation: /[\[\]]/
		};
	}

	var PLACEHOLDER = { pattern: /\$\(\w*\)/, greedy: true, alias: 'symbol' };

	/** Macro lines (`$` prefix, `$(name)` placeholders), the command after `run` and the free text of `say` follow the MinecraftCommands/syntax-mcfunction grammar. */
	Prism.languages.mcfunction = {
		comment: { pattern: /^\s*#.*$/m, greedy: true },
		placeholder: PLACEHOLDER,
		'say-text': { pattern: /((?:^\s*\$?\s?|\brun\s+)say\s).+/m, lookbehind: true, greedy: true, alias: 'string', inside: { placeholder: PLACEHOLDER } },
		command: { pattern: /(^\s*\$?\s?|\brun\s+)[a-z_]+(?=\s|$)/m, lookbehind: true, greedy: true, alias: 'keyword' },
		'macro-prefix': { pattern: /^\s*\$/m, alias: 'interpolation-punctuation' },
		string: { pattern: new RegExp(ESCAPED_STRING), greedy: true, inside: { placeholder: PLACEHOLDER } },
		selector: { pattern: new RegExp('@[aenprs](?:' + BRACKETS + ')?'), greedy: true, alias: 'class-name', inside: selectorArguments() },
		compound: { pattern: new RegExp(COMPOUND), greedy: true, inside: compoundBody() },
		brackets: { pattern: new RegExp(BRACKETS), greedy: true, inside: bracketBody() },
		resourceName: resourceName(),
		'score-holder': { pattern: /(^|\s)[#$%][\w.#%$-]+/, lookbehind: true, alias: 'symbol' },
		range: { pattern: new RegExp(RANGE), alias: 'operator' },
		coordinate: { pattern: new RegExp('[~^]|(?<!\\w)' + NUMBER), alias: 'number' },
		operator: { pattern: /[\-%?!+*<>\/|&=.:,;]/, alias: 'operator' },
		property: /[\w\-.]+/,
		punctuation: /[\[\](){}:,]/
	};
""")

/** Highlights the code blocks under [container], once Prism has loaded. */
fun highlightCode(container: Element) {
	prism.then { Prism.highlightAllUnder(container) }
}
