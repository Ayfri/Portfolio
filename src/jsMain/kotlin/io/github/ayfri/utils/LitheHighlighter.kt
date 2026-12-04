package io.github.ayfri.utils

/**
 * Copied from the Lithe website (`examples/website/site/src/jsMain/kotlin/website/highlight/Highlighter.kt` of Ayfri/lithe), with its links made absolute:
 * copy it again rather than editing it here, so the two stay the same.
 *
 * Highlights code as HTML: escaped text, with the tokens in `<span class="t-…">`, which `CodeTheme` colors. It knows the languages of the documentation:
 * `.lithe` files (HTML with Kotlin in `<script kotlin>`, braces, `@` blocks and Kotlin values in `<style>`), Kotlin, CSS, shell, YAML, JSON and TOML.
 * Anything else is only escaped. It reads tokens, not a grammar, so a construct it misreads keeps its text and only loses its colors.
 *
 * The classes: `k` keyword, `s` string, `e` escape or CSS color, `c` comment, `n` number or CSS value, `t` tag, `h` CSS class, `a` attribute, key or CSS
 * pseudo-class, `f` declared function or command, `l` call, `y` type, component or CSS custom property, `b` Lithe block, `p` braces of an expression,
 * `o` operator or punctuation, `v` CSS property, `m` annotation or CSS id, `r` variable, `i` the `it` of a lambda, `g` named argument, `x` constant, and
 * `u` an indent guide, see [indentGuides]. CSS takes the colors of the Material Darker scheme of IntelliJ IDEA.
 *
 * With [links], the blocks, keywords and calls of the Lithe API that [DOC_LINKS] names link to their page of the documentation.
 */
fun highlight(code: String, language: String, guides: Boolean = true, links: Boolean = true): String =
	Highlighter(code.replace("\r\n", "\n"), links).render(language).let { if (guides) indentGuides(it) else it }

private const val DOCS = "https://lithe.ayfri.com/docs"
private const val CONTROL_FLOW = "$DOCS/components/control-flow"
private const val STATE = "$DOCS/components/state"

/** The Lithe names that link to the section of the documentation that explains them. */
private val DOC_LINKS = mapOf(
	"@if" to "$CONTROL_FLOW#if-and-else",
	"@else" to "$CONTROL_FLOW#if-and-else",
	"@for" to "$CONTROL_FLOW#lists",
	"@when" to "$CONTROL_FLOW#when",
	"@key" to "$CONTROL_FLOW#key",
	"@val" to "$CONTROL_FLOW#local-values",
	"@fun" to "$CONTROL_FLOW#local-markup",
	"@await" to "$DOCS/components/async#loading-values",
	"@pending" to "$DOCS/components/async#loading-values",
	"@try" to "$DOCS/components/async#error-boundaries",
	"@catch" to "$DOCS/components/async#error-boundaries",
	"@html" to "$DOCS/components/markup#raw-html",
	"state" to "$STATE#state",
	"derived" to "$STATE#derived-values",
	"mount" to "$STATE#effects",
	"effect" to "$STATE#effects",
	"untracked" to "$STATE#effects",
	"onDispose" to "$STATE#effects",
	"prop" to "$DOCS/components/files#props",
)

/** The kinds of token that [DOC_LINKS] looks up: a block, a call and a keyword. */
private const val LINKED_KINDS = "blk"

/**
 * Wraps each nested indent unit of [html] in `t-u`, which draws a guide like IntelliJ IDEA: the first level stays bare. A file indented by two spaces has a
 * guide every two, any other every tab or four spaces. The playground leaves them out, since its text has to line up with the editor under it.
 */
private fun indentGuides(html: String): String {
	val unit = if (TWO_SPACE_LINE.containsMatchIn(html)) "  " else "    "
	val leading = Regex("(^|\\n)(\\t|$unit)([\\t ]*)")
	val units = Regex("\\t|$unit")
	return html.replace(leading) { match ->
		val (start, first, nested) = match.destructured
		start + first + nested.replace(units) { "<span class=\"t-u\">${it.value}</span>" }
	}
}

private val TWO_SPACE_LINE = Regex("^ {2}\\S", RegexOption.MULTILINE)

private class Highlighter(val code: String, val links: Boolean) {
	private val out = StringBuilder()
	private var at = 0
	/** The functions the code declares with `fun` or `@fun`, whose references (`@click={::pick}`) read like calls, unlike `{::name}` on a state. */
	private val functions = FUNCTION.findAll(code).map { it.groupValues[1] }.toSet()

	fun render(language: String): String {
		when (language.lowercase()) {
			"kotlin", "kt", "kts" -> kotlin(code.length)
			"html", "lithe", "xml", "svelte" -> markup()
			"css", "scss" -> css(code.length)
			"shell", "sh", "bash", "powershell", "ps1", "console" -> lines(::shellLine)
			"yaml", "yml" -> lines(::yamlLine)
			"toml" -> lines(::tomlLine)
			"json" -> json()
			else -> span(null, code)
		}
		return out.toString()
	}

	private fun span(kind: Char?, text: String) {
		if (text.isEmpty()) return
		val url = if (links && kind != null && kind in LINKED_KINDS) DOC_LINKS[text] else null
		if (url != null) out.append("<a class=\"t-doc\" href=\"").append(url).append("\">")
		if (kind != null) out.append("<span class=\"t-").append(kind).append("\">")
		for (char in text) when (char) {
			'&' -> out.append("&amp;")
			'<' -> out.append("&lt;")
			'>' -> out.append("&gt;")
			else -> out.append(char)
		}
		if (kind != null) out.append("</span>")
		if (url != null) out.append("</a>")
	}

	/** Writes the code from [at] to [end] as [kind] and moves there. */
	private fun take(kind: Char?, end: Int) {
		span(kind, code.substring(at, end))
		at = end
	}

	private fun match(regex: Regex) = regex.matchAt(code, at)?.value

	private fun endOf(found: Int, fallback: Int) = if (found < 0) fallback else found

	/** The offset after the bracket that closes the [open] one at [start], strings skipped, or the end of the code. */
	private fun closing(start: Int, open: Char = '{', close: Char = '}'): Int {
		var depth = 0
		var index = start
		while (index < code.length) {
			when (code[index]) {
				'"' -> index = stringEnd(index) - 1
				open -> depth++
				close -> if (--depth == 0) return index + 1
			}
			index++
		}
		return code.length
	}

	/** The offset after the Kotlin string that starts at [start], raw or not. */
	private fun stringEnd(start: Int): Int {
		if (code.startsWith("\"\"\"", start)) return endOf(code.indexOf("\"\"\"", start + 3), code.length - 3) + 3
		var index = start + 1
		while (index < code.length && code[index] != '"' && code[index] != '\n') index += if (code[index] == '\\') 2 else 1
		return (index + 1).coerceAtMost(code.length)
	}

	/** `{expr}` of the markup, or `${expr}` of a string or a style when [prefix] is 1: the braces in `p`, the expression as Kotlin. */
	private fun embedded(prefix: Int) {
		val end = closing(at + prefix)
		val lambda = LAMBDA_PARAMETERS.matchAt(code, at + prefix) != null
		take('p', at + prefix + 1)
		/** A handler that names its event, `@click={e -> ...}`. */
		if (lambda) {
			val arrow = code.indexOf("->", at)
			parameters(arrow)
			take('o', arrow + 2)
		}
		kotlin(end - 1)
		take('p', end)
	}

	/**
	 * Kotlin up to [end]: a name before `(` or `{` is a call, unless `fun` declares it, and a name before `=` in parentheses names an argument. [inside] is
	 * true for the inside of parentheses the caller took, like those of a block header.
	 */
	private fun kotlin(end: Int, inside: Boolean = false) {
		var previous = ""
		/** The brackets open around [at]: a name before `=` names an argument only right inside `(`, not in a lambda `{` within it. */
		val open = ArrayDeque<Char>()
		if (inside) open.addLast('(')
		/** True from a `when` to its `{`, whose branches `a -> b` aren't the parameters of a lambda. */
		var branches = false
		/** True from a `fun` to its name, the word before `(`, after its type parameters and receiver: `fun <T> List<T>.pick(`. */
		var declaring = false
		while (at < end) {
			val char = code[at]
			when {
				char == '{' && !branches && match(LAMBDA_PARAMETERS) != null -> {
					open.addLast('{')
					take('o', at + 1)
					val arrow = code.indexOf("->", at)
					parameters(arrow)
					take('o', arrow + 2)
				}
				code.startsWith("//", at) -> take('c', endOf(code.indexOf('\n', at), end).coerceAtMost(end))
				code.startsWith("/*", at) -> take('c', (endOf(code.indexOf("*/", at), end - 2) + 2).coerceAtMost(end))
				char == '"' -> kotlinString(stringEnd(at).coerceAtMost(end))
				char == '\'' -> take('s', at + (match(CHAR)?.length ?: 1))
				char.isDigit() -> take('n', at + match(NUMBER)!!.length)
				/** A label right after a word, `return@effect` or `this@Outer`, names the call of its lambda or a class, an annotation stands alone. */
				char == '@' && code.getOrNull(at + 1)?.isLetter() == true -> {
					val label = code.getOrNull(at - 1)?.isLetter() == true
					take(if (!label) 'm' else if (code[at + 1].isUpperCase()) 'y' else 'l', at + match(WORD_AT)!!.length)
				}
				char.isLetter() || char == '_' || char == '`' -> {
					val word = match(IDENTIFIER)!!
					val next = (at + word.length..<end).firstOrNull { code[it] != ' ' && code[it] != '\t' } ?: end
					val called = code.getOrNull(next) == '(' || code.getOrNull(next) == '{' || match(TYPE_ARGUMENTS_CALL, at + word.length)
					val kind = when {
						keyword(word) -> 'k'
						declaring && code.getOrNull(next) == '(' -> 'f'
						word in functions && code.startsWith("::", at - 2) -> 'l'
						word in INFIX && code.getOrNull(at - 1) == ' ' && previous != "val" && previous != "var" && previous != "fun" &&
							code.getOrNull(next).let { it != null && it !in "=,:;.)}" } -> 'l'
						word == "it" -> 'i'
						CONSTANT.matches(word) -> 'x'
						word.first().isUpperCase() -> 'y'
						called -> 'l'
						open.lastOrNull() == '(' && previous != "val" && code.getOrNull(next) == '=' && code.getOrNull(next + 1) != '=' -> 'g'
						else -> null
					}
					take(kind, at + word.length)
					if (word == "when") branches = true
					if (word == "fun") declaring = true else if (kind == 'f') declaring = false
					previous = word
					/** The parameters a `fun` declares, colored like those of a lambda. */
					if (kind == 'f' && code.getOrNull(next) == '(' && next < end) {
						take(null, next)
						val close = closing(at, '(', ')').coerceAtMost(end)
						take('o', at + 1)
						parameters(close - 1)
						take('o', close)
					}
				}
				char in OPERATORS -> {
					val stop = (at..<end).firstOrNull { code[it] !in OPERATORS || it > at && (code.startsWith("//", it) || code.startsWith("/*", it)) } ?: end
					for (index in at..<stop) when (code[index]) {
						'(', '{', '[' -> open.addLast(code[index])
						')', '}', ']' -> open.removeLastOrNull()
					}
					if ((at..<stop).any { code[it] == '{' }) branches = false
					if ((at..<stop).any { code[it] == '{' || code[it] == '=' }) declaring = false
					take('o', stop)
				}
				else -> take(null, at + 1)
			}
		}
	}

	private fun match(regex: Regex, from: Int) = regex.matchAt(code, from) != null

	/** True when [word], at [at], is a keyword where it stands: the soft ones depend on what follows them, and no word after a `.` is one. */
	private fun keyword(word: String): Boolean {
		if (code.getOrNull(at - 1) == '.') return false
		val after = (at + word.length..<code.length).firstOrNull { code[it] != ' ' && code[it] != '\t' } ?: code.length
		val next = code.getOrNull(after)
		return when (word) {
			in KEYWORDS -> true
			in MODIFIERS -> IDENTIFIER.matchAt(code, after)?.value.let { it in KEYWORDS || it in MODIFIERS }
			in BEFORE_NAME -> next != null && (next.isLetter() || next == '_')
			in BEFORE_BRACKET -> next == '(' || next == '{'
			else -> false
		}
	}

	/** A string that ends at [end], its `${expr}` templates as Kotlin and its escapes apart. */
	private fun kotlinString(end: Int) {
		var index = at
		while (index < end) {
			when {
				code[index] == '\\' -> {
					take('s', index)
					take('e', (index + if (code.getOrNull(index + 1) == 'u') 6 else 2).coerceAtMost(end))
					index = at
				}
				code.startsWith("\${", index) -> {
					take('s', index)
					embedded(1)
					index = at
				}
				/** A short template, `"h$level"`: the `$` like the braces of a long one, the name as Kotlin. */
				TEMPLATE_NAME.matchAt(code, index) != null -> {
					take('s', index)
					take('p', at + 1)
					take(null, index + TEMPLATE_NAME.matchAt(code, index)!!.value.length)
					index = at
				}
				else -> index++
			}
		}
		if (end > at) take('s', end)
	}

	private fun markup() {
		/** The block whose `{` comes next, if any. */
		var opening: String? = null
		/** The open markup braces, each with the block it belongs to: the body of a `@when` holds Kotlin conditions before its branches. */
		val braces = ArrayDeque<String?>()
		while (at < code.length) {
			val char = code[at]
			val next = code.getOrNull(at + 1)
			val arrow = if (braces.lastOrNull() == "@when") branchArrow() else null
			when {
				arrow != null -> {
					kotlin(arrow)
					take('o', arrow + 2)
				}
				code.startsWith("<!--", at) -> take('c', endOf(code.indexOf("-->", at), code.length - 3) + 3)
				code.startsWith("</", at) -> {
					val close = endOf(code.indexOf('>', at), code.length - 1)
					take('o', at + 2)
					take(if (code.getOrNull(at)?.isUpperCase() == true) 'y' else 't', close)
					take('o', close + 1)
				}
				char == '<' && (next?.isLetter() == true || next == '{') -> tag()
				char == '@' && next?.isLetter() == true && code.getOrNull(at - 1)?.isLetterOrDigit() != true -> opening = block()
				/** `@raw { }` writes its content as it is, so it stays text, whatever it holds. */
				char == '{' && opening == "@raw" -> {
					val end = closing(at)
					take('p', at + 1)
					take(null, end - 1)
					take('p', end)
					opening = null
				}
				char == '{' -> {
					val first = code.substring(at + 1).trimStart(' ', '\t').firstOrNull()
					/** Markup that takes parameters, `{ user -> <li>...` between the tags of a component or after `@name`: its parameters are Kotlin. */
					val parameters = opening != "@when" && MARKUP_PARAMETERS.matchAt(code, at) != null
					if (parameters || opening != null || first == null || first == '\n' || first == '<') {
						braces.addLast(opening)
						take('p', at + 1)
						if (parameters) {
							val arrow = code.indexOf("->", at)
							parameters(arrow)
							take('o', arrow + 2)
						}
					} else embedded(0)
					opening = null
				}
				char == '}' -> {
					braces.removeLastOrNull()
					take('p', at + 1)
				}
				else -> take(null, endOf(code.indexOfAny(charArrayOf('<', '@', '{', '}'), at + 1), code.length))
			}
		}
	}

	/**
	 * Declared parameters up to [end], `user`, `(index, item)` or `amount: Int = 1`: their names in the color of Kotlin parameters, and their types and
	 * default values as Kotlin, up to the comma that ends each one outside brackets.
	 */
	private fun parameters(end: Int) {
		while (at < end) {
			val char = code[at]
			when {
				char.isWhitespace() -> take(null, at + 1)
				char == '(' || char == ')' || char == ',' -> take('o', at + 1)
				char == ':' || char == '=' -> {
					var depth = 0
					var index = at
					while (index < end && (depth > 0 || code[index] != ',')) {
						when {
							code[index] == '"' -> index = stringEnd(index) - 1
							/** The arrow of a function type, `(() -> Int)?`, closes no bracket. */
							code.startsWith("->", index) -> index++
							code[index] in "(<[" -> depth++
							code[index] in ")>]" -> depth--
						}
						index++
					}
					kotlin(index.coerceAtMost(end))
				}
				else -> {
					val word = match(IDENTIFIER)
					if (word == null) take(null, at + 1) else take(if (keyword(word)) 'k' else 'g', at + word.length)
				}
			}
		}
	}

	/** The `->` of the branch of a `@when` whose condition starts at [at], after blank space, and ends on the same line, null when markup comes first. */
	private fun branchArrow(): Int? {
		val start = (at..<code.length).firstOrNull { !code[it].isWhitespace() } ?: return null
		if (code[start] in "{}<@") return null
		val lineEnd = endOf(code.indexOf('\n', start), code.length)
		return code.indexOf("->", start).takeIf { it in start..<lineEnd }
	}

	/** An `@` block or directive of the markup, its name when a `{` that opens markup follows it. Its parentheses read like those of a Kotlin call. */
	private fun block(): String? {
		val word = match(WORD_AT)!!
		take('b', at + word.length)
		when (word) {
			"@val" -> {
				kotlin(endOf(code.indexOf('\n', at), code.length))
				return null
			}
			"@fun" -> match(SPACED_IDENTIFIER)?.let { take('f', at + it.length) }
			"@else" -> match(ELSE_IF)?.let { take('k', at + it.length) }
		}
		val gap = match(SPACES)!!.length
		if (code.getOrNull(at + gap) == '(') {
			take(null, at + gap)
			val end = closing(at, '(', ')')
			take('o', at + 1)
			if (word == "@fun" || word == "@catch") parameters(end - 1) else kotlin(end - 1, inside = true)
			take('o', end)
		}
		return word.takeIf { code.substring(at).trimStart(' ', '\t').startsWith("{") }
	}

	private fun tag() {
		take('o', at + 1)
		if (code[at] == '{') {
			embedded(0)
			attributes()
			return
		}
		val name = match(TAG)!!
		take(if (name.first().isUpperCase()) 'y' else 't', at + name.length)
		val (attributes, closed) = attributes()
		if (closed) return
		val end = { close: String -> endOf(code.indexOf(close, at), code.length) }
		/** The content of an element with `@raw` is text, like that of `@raw { }`. */
		if ("@raw" in attributes) return take(null, end("</$name"))
		when (name.lowercase()) {
			"script" -> if ("kotlin" in attributes) kotlin(end("</script")) else take(null, end("</script"))
			"style" -> css(end("</style"))
		}
	}

	/** The attributes of a tag up to its `>`: the names it holds, and whether it ends with `/>`. */
	private fun attributes(): Pair<List<String>, Boolean> {
		val names = ArrayList<String>()
		while (at < code.length && code[at] != '>') {
			val char = code[at]
			when {
				code.startsWith("/>", at) -> {
					take('o', at + 2)
					return names to true
				}
				char == '{' -> embedded(0)
				char == '"' || char == '\'' -> quoted(char)
				char == '=' || char == '/' -> take('o', at + 1)
				char.isWhitespace() -> take(null, at + 1)
				else -> {
					val name = match(ATTRIBUTE) ?: char.toString()
					names += name
					take(if (name.startsWith('@')) 'b' else 'a', at + name.length)
				}
			}
		}
		if (at < code.length) take('o', at + 1)
		return names to false
	}

	/** A quoted attribute value, its `{expr}` parts as Kotlin. */
	private fun quoted(quote: Char) {
		val end = endOf(code.indexOf(quote, at + 1), code.length - 1) + 1
		take('s', at + 1)
		while (at < end - 1) {
			val brace = code.indexOf('{', at).takeIf { it in at..<end - 1 } ?: break
			take('s', brace)
			embedded(0)
		}
		take('s', end.coerceAtLeast(at))
	}

	private fun css(end: Int) {
		while (at < end) {
			val char = code[at]
			when {
				char.isWhitespace() -> take(null, at + 1)
				char == '{' || char == '}' || char == ';' -> take('o', at + 1)
				code.startsWith("/*", at) -> take('c', (endOf(code.indexOf("*/", at), end - 2) + 2).coerceAtMost(end))
				else -> {
					val stop = statementEnd(end)
					if (code.getOrNull(stop) == '{') prelude(stop) else declaration(stop)
				}
			}
		}
	}

	/** Where the CSS statement at [at] ends: its `{`, `;` or `}`, outside strings and `${}`. */
	private fun statementEnd(end: Int): Int {
		var index = at
		while (index < end) {
			when {
				code[index] == '"' || code[index] == '\'' -> index = endOf(code.indexOf(code[index], index + 1), end)
				code.startsWith("\${", index) -> index = closing(index + 1) - 1
				code[index] == '{' || code[index] == ';' || code[index] == '}' -> return index
			}
			index++
		}
		return end
	}

	/** A selector, or the prelude of an at-rule, up to its `{`. */
	private fun prelude(stop: Int) {
		if (code[at] != '@') return selector(stop)
		val rule = match(WORD_AT)!!
		take('k', at + rule.length)
		var depth = 0
		while (at < stop) {
			val char = code[at]
			when {
				code.startsWith("\${", at) -> embedded(1)
				char == '$' && match(TEMPLATE_NAME) != null -> take('r', at + match(TEMPLATE_NAME)!!.length)
				char == '(' || char == ')' -> {
					depth += if (char == '(') 1 else -1
					take('o', at + 1)
				}
				char.isDigit() -> take('n', at + match(CSS_NUMBER)!!.length)
				char.isLetter() || char == '-' && match(CSS_WORD) != null -> {
					/** A media feature in parentheses reads like a property, the name of `@keyframes` like a type, the rest like keywords. */
					val kind = if (depth > 0) 'v' else if (rule == "@keyframes") 'y' else 'k'
					take(kind, at + match(CSS_WORD)!!.length)
				}
				char in "<>=:," -> take('o', at + 1)
				else -> take(null, at + 1)
			}
		}
	}

	/**
	 * A selector, colored like the Material Darker scheme of IntelliJ IDEA: tags in `t`, classes in `h`, ids in `m`, pseudo-classes, pseudo-elements and
	 * attribute names in `a`, combinators in `o`. What `:is()`, `:not()`, `:global()` and the like hold is a selector again, `:nth-child()` keeps its numbers.
	 */
	private fun selector(stop: Int) {
		while (at < stop) {
			val char = code[at]
			val next = code.getOrNull(at + 1)
			when {
				code.startsWith("\${", at) -> embedded(1)
				char == '$' && match(TEMPLATE_NAME) != null -> take('r', at + match(TEMPLATE_NAME)!!.length)
				(char == '.' || char == '#') && next != null && (next.isLetter() || next == '-' || next == '_') ->
					take(if (char == '.') 'h' else 'm', at + 1 + cssWord(at + 1))
				char == ':' -> {
					val colons = if (next == ':') 2 else 1
					take('a', at + colons + cssWord(at + colons))
					if (code.getOrNull(at) == '(') {
						val close = closing(at, '(', ')').coerceAtMost(stop)
						take('o', at + 1)
						selector(close - 1)
						take('o', close)
					}
				}
				char == '[' -> {
					val close = endOf(code.indexOf(']', at), stop - 1).coerceAtMost(stop - 1)
					take('o', at + 1)
					take('a', at + cssWord(at))
					while (at < close) when (code[at]) {
						'"', '\'' -> take('s', (endOf(code.indexOf(code[at], at + 1), close - 1) + 1).coerceAtMost(close))
						'=', '~', '|', '^', '$', '*' -> take('o', at + 1)
						else -> take('s', at + 1)
					}
					take('o', close + 1)
				}
				char.isDigit() -> take('n', at + match(CSS_NUMBER)!!.length)
				char.isLetter() || char == '-' || char == '_' -> take('t', at + cssWord(at).coerceAtLeast(1))
				char in ">+~,*&|" -> take('o', at + 1)
				else -> take(null, at + 1)
			}
		}
	}

	/** The length of the CSS word at [from], 0 when there is none. */
	private fun cssWord(from: Int): Int = CSS_WORD.matchAt(code, from)?.value?.length ?: 0

	/** `property: value`, up to [stop]: keywords and numbers of the value in `n`, colors in `e`, custom properties in `y`, as Material Darker has them. */
	private fun declaration(stop: Int) {
		val colon = code.indexOf(':', at).takeIf { it in at..<stop }
		if (colon != null) {
			take('v', colon)
			take('o', colon + 1)
		}
		while (at < stop) {
			val char = code[at]
			when {
				code.startsWith("\${", at) -> embedded(1)
				char == '$' && match(TEMPLATE_NAME) != null -> take('r', at + match(TEMPLATE_NAME)!!.length)
				char == '"' || char == '\'' -> take('s', (endOf(code.indexOf(char, at + 1), stop - 1) + 1).coerceAtMost(stop))
				char == '#' && match(HEX) != null -> take('e', at + match(HEX)!!.length)
				char.isDigit() || (char == '.' || char == '-') && code.getOrNull(at + 1)?.isDigit() == true -> take('n', at + match(CSS_NUMBER)!!.length)
				char == '!' -> take('n', at + (match(IMPORTANT)?.length ?: 1))
				char.isLetter() || char == '-' && match(CSS_WORD) != null -> {
					val word = match(CSS_WORD)!!
					take(if (code.getOrNull(at + word.length) == '(') 'f' else if (word.startsWith("--")) 'y' else 'n', at + word.length)
				}
				char in ",/()" -> take('o', at + 1)
				else -> take(null, at + 1)
			}
		}
	}

	private fun lines(line: (String) -> Unit) {
		code.split('\n').forEachIndexed { index, text ->
			if (index > 0) out.append('\n')
			line(text)
		}
	}

	private fun shellLine(line: String) {
		val comment = line.indexOf('#').takeIf { it == 0 || it > 0 && line[it - 1] == ' ' }
		val command = if (comment == null) line else line.substring(0, comment)
		val first = command.indexOfFirst { !it.isWhitespace() }
		val last = SHELL_TOKEN.findAll(command).fold(0) { from, token ->
			span(null, command.substring(from, token.range.first))
			val text = token.value
			span(
				when {
					token.range.first == first -> 'f'
					text.startsWith('"') || text.startsWith('\'') -> 's'
					text.startsWith('-') -> 'a'
					text.startsWith('$') -> 'r'
					else -> null
				},
				text,
			)
			token.range.last + 1
		}
		span(null, command.substring(last))
		if (comment != null) span('c', line.substring(comment))
	}

	private fun yamlLine(line: String) {
		val comment = line.indexOf(" #").takeIf { it >= 0 } ?: line.indexOf('#').takeIf { it == 0 }
		val content = if (comment == null) line else line.substring(0, comment)
		val key = YAML_KEY.matchAt(content, 0)
		if (key != null) {
			span(null, key.groupValues[1])
			span('a', key.groupValues[2])
			span(null, ":")
		}
		val rest = content.substring(key?.value?.length ?: 0)
		val value = rest.trim()
		span(if (value.startsWith('"') || value.startsWith('\'')) 's' else if (value in setOf("true", "false", "null")) 'k' else null, rest)
		if (comment != null) span('c', line.substring(comment))
	}

	private fun tomlLine(line: String) {
		val trimmed = line.trimStart()
		when {
			trimmed.startsWith('#') -> span('c', line)
			trimmed.startsWith('[') -> span('t', line)
			'=' in line -> {
				val (key, value) = line.split('=', limit = 2)
				span('a', key)
				span(null, "=")
				span(if (value.trim().startsWith('"')) 's' else null, value)
			}
			else -> span(null, line)
		}
	}

	private fun json() {
		while (at < code.length) {
			val char = code[at]
			when {
				char == '"' -> {
					val end = stringEnd(at)
					take(if (code.substring(end).trimStart().startsWith(':')) 'a' else 's', end)
				}
				char.isDigit() || char == '-' -> take('n', at + (match(NUMBER)?.length ?: 1))
				char.isLetter() -> take('k', at + match(IDENTIFIER)!!.length)
				else -> take(null, at + 1)
			}
		}
	}

	private companion object {
		val IDENTIFIER = Regex("""`[^`\n]*`|[A-Za-z_][A-Za-z0-9_]*""")
		/** Type arguments between a name and its parentheses, `listOf<String>(`. */
		val TYPE_ARGUMENTS_CALL = Regex("""\s*<[\w\s,.?*:<>]*>\s*[({]""")
		val CONSTANT = Regex("""[A-Z][A-Z0-9_]+""")
		const val OPERATORS = "(){}[].,:;=+-*/%<>!?&|^~"
		val SPACED_IDENTIFIER = Regex("""\s*[A-Za-z_][A-Za-z0-9_]*""")
		val WORD_AT = Regex("""@[A-Za-z_][A-Za-z0-9_-]*""")
		val NUMBER = Regex("""-?(0[xX][0-9a-fA-F_]+|\d[\d_]*(\.\d[\d_]*)?([eE][+-]?\d+)?)[fFLuU]*""")
		val CHAR = Regex("""'(\\.[^']*|[^'\\])'""")
		val TAG = Regex("""[A-Za-z][A-Za-z0-9.:-]*""")
		val ATTRIBUTE = Regex("""[@*]?[A-Za-z_:][A-Za-z0-9_:.\-]*""")
		val ELSE_IF = Regex("""\s+if\b""")
		/** The name a `fun` or `@fun` declares, after its type parameters and its receiver: `fun <T> List<T>.pick(`. */
		val FUNCTION = Regex("""(?:@fun|\bfun)\s+(?:<[^>]*>\s*)?(?:[\w.<>?]+\.)?([A-Za-z_]\w*)\s*\(""")
		/** The parameters of a Kotlin lambda on the line of its `{`: `{ entries, _ ->`. */
		val LAMBDA_PARAMETERS = Regex("""\{[ \t]*[\w \t,:()<>?.]*?->""")
		/** The parameters of markup, `{ user ->` or `{ (index, item): Pair<Int, Item> ->`, which a line break or a tag follows. */
		val MARKUP_PARAMETERS = Regex("""\{[ \t]*[\w \t,:()<>?.]*?->[ \t]*(?=\r?\n|<)""")
		val SPACES = Regex("""[ \t]*""")
		val TEMPLATE_NAME = Regex("""\$[A-Za-z_][A-Za-z0-9_]*""")
		val HEX = Regex("""#[0-9a-fA-F]{3,8}\b""")
		val CSS_NUMBER = Regex("""-?\d*\.?\d+(%|[a-zA-Z]+)?""")
		val CSS_WORD = Regex("""-*[A-Za-z_][A-Za-z0-9_-]*""")
		val IMPORTANT = Regex("""!\s*important""")
		val SHELL_TOKEN = Regex(""""[^"]*"|'[^']*'|\$\{?[A-Za-z_][A-Za-z0-9_]*\}?|--?[A-Za-z][\w-]*|[^\s"']+""")
		val YAML_KEY = Regex("""(\s*-?\s*)([A-Za-z_][\w.-]*):(?=\s|$)""")
		/** The words that are keywords wherever they are, unless a `.` comes before them. */
		val KEYWORDS = setOf(
			"package", "import", "class", "interface", "object", "fun", "val", "var", "if", "else", "when", "for", "while", "do", "return", "break", "continue",
			"in", "is", "as", "typealias", "this", "super", "null", "true", "false", "try", "catch", "finally", "throw",
		)
		/** Modifiers, keywords only before another keyword or modifier (`open class`, `private val`), so a variable can be named `open` or `value`. */
		val MODIFIERS = setOf(
			"data", "sealed", "enum", "annotation", "inline", "value", "open", "override", "private", "public", "protected", "internal", "abstract", "final",
			"lateinit", "const", "suspend", "operator", "infix", "tailrec", "external", "companion", "inner", "expect", "actual", "prop",
		)
		/** Infix functions, colored like calls between two values: `"active" on active`, `"color" to "red"`, `0 until n`, `id("plugin") version "1.0"`. */
		val INFIX = setOf("on", "to", "version", "until", "downTo", "step", "and", "or", "xor", "shl", "shr", "ushr", "zip", "union", "intersect", "subtract")
		/** Soft keywords before a name or a type: `by state(0)`, `vararg items`, `out T`, `where T : Any`. */
		val BEFORE_NAME = setOf("by", "vararg", "out", "reified", "crossinline", "noinline", "where")
		/** Soft keywords before a bracket: `init {`, `constructor(`, `get() =`, `context(scope: Scope)`. */
		val BEFORE_BRACKET = setOf("init", "constructor", "get", "set", "context")
	}
}
