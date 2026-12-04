package io.github.ayfri

import io.github.ayfri.externals.parse
import org.jetbrains.compose.web.attributes.AttrsScope
import org.w3c.dom.Element
import org.w3c.dom.HTMLParagraphElement
import org.w3c.dom.asList

inline fun localImage(path: String) = "/images/$path"

fun AttrsScope<HTMLParagraphElement>.markdownParagraph(
	text: String,
	breaks: Boolean = false,
	vararg classes: String,
) {
	ref {
		if (classes.isNotEmpty()) it.classList.add(*classes)

		val textToParse = if (breaks) text.replace("\n", "<br>") else text
		it.innerHTML = parse(textToParse)
		/** Code blocks are tagged after parsing because `marked.use()` only reads enumerable renderer props, which Kotlin class methods never are. */
		it.querySelectorAll("pre > code").asList().forEach { node ->
			val code = node.unsafeCast<Element>()
			if (code.className.isEmpty()) code.classList.add("nohighlight")
			code.classList.add("line-numbers")
		}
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
