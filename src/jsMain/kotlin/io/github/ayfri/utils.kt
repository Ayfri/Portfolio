package io.github.ayfri

import org.jetbrains.compose.web.attributes.AttrsScope
import org.w3c.dom.HTMLParagraphElement

inline fun localImage(path: String) = "/images/$path"

private val codeSpan = Regex("`([^`]+)`")
private val emphasis = Regex("""(?<!\w)_([^_\n]+)_(?!\w)""")
private val link = Regex("""\[([^\]]+)\]\(([^)\s]+)\)""")

/** The inline Markdown the texts of the site use, links, code spans and `_emphasis_`, in a paragraph as a Markdown renderer wraps it. Raw HTML such as `<br>` stays. */
private fun inlineMarkdown(text: String) =
	"<p>${text.replace(codeSpan, "<code>$1</code>").replace(emphasis, "<em>$1</em>").replace(link, "<a href=\"$2\">$1</a>")}</p>"

fun AttrsScope<HTMLParagraphElement>.markdownParagraph(
	text: String,
	breaks: Boolean = false,
	vararg classes: String,
) {
	ref {
		if (classes.isNotEmpty()) it.classList.add(*classes)

		it.innerHTML = inlineMarkdown(if (breaks) text.replace("\n", "<br>") else text)
		onDispose {}
	}
}

private val monthNames = listOf(
	"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December",
)

/**
 * "November 13, 2023", read from the first 10 characters (`yyyy-MM-dd`) of an ISO string: `Date` and `Intl` cost about 110 ms on the first
 * call of a throttled phone, and `Date` shows the previous day west of UTC.
 */
fun formatLongDate(isoDate: String): String {
	val (year, month, day) = isoDate.take(10).split('-')
	return "${monthNames[month.toInt() - 1]} ${day.toInt()}, $year"
}

/** "13/11/2023". */
fun formatShortDate(isoDate: String) = isoDate.take(10).split('-').asReversed().joinToString("/")
