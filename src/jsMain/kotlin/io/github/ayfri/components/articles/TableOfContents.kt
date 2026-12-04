package io.github.ayfri.components.articles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.silk.components.icons.lucide.LucideChevronDown
import com.varabyte.kobweb.silk.components.icons.lucide.LucideList
import io.github.ayfri.AppStyle
import io.github.ayfri.components.Details
import io.github.ayfri.components.Summary
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.dom.*
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement
import org.w3c.dom.SMOOTH
import org.w3c.dom.ScrollBehavior
import org.w3c.dom.ScrollToOptions
import web.intersection.IntersectionObserver
import web.intersection.IntersectionObserverInit

private val dashesRegex = Regex("-{2,}")

/** The `id` the build gives the heading (`MarkdownHtml` in `build.gradle.kts`): every character that isn't a letter or a digit becomes a dash. */
fun headingToId(text: String) = text.map { if (it.isLetterOrDigit()) it.lowercase() else "-" }.joinToString("")
	.replace(dashesRegex, "-")
	.trim('-')

/** Scroll-driven timeline of the article text, which the outline's progress line follows. Shared through the `timeline-scope` of their parent. */
const val ARTICLE_TIMELINE = "--article"

/** The headings of the body, each level indented by a rule of [TableOfContentsStyle.list] rather than an inline style per item. */
@Composable
private fun HeadingLinks(headings: List<Pair<Int, String>>) {
	Ul({
		classes(TableOfContentsStyle.list)
	}) {
		headings.forEach { (level, text) ->
			Li({ attr("data-level", level.toString()) }) {
				/** The heading is Markdown source, whose code spans show their backticks. */
				A("#${headingToId(text)}") { Text(text.replace("`", "")) }
			}
		}
	}
}

/**
 * Sticky beside the text on wide screens, the article layout hides it below its two-column breakpoint. The current heading is the last one above
 * a quarter of the viewport: the observer only fires when a heading crosses that line, and only then are the heading positions read.
 *
 * The headings are read in document order inside [textClass] rather than by id, since two headings with the same text share an id. The callback
 * moves `aria-current` between two links itself: going through Compose state would recompose the whole list at every heading.
 */
@Composable
fun TableOfContents(headings: List<Pair<Int, String>>, textClass: String, bodyReady: Boolean) {
	Style(TableOfContentsStyle)

	/** The links show at once, and the nav is created again when the body lands in the page, as that is when its headings can be read. */
	key(bodyReady) { Nav({
		classes(TableOfContentsStyle.sidebar)
		attr("aria-label", "On this page")
		ref { nav ->
			val found = document.querySelectorAll(".$textClass :is(h2, h3, h4, h5, h6)")
			val elements = List(found.length) { found.item(it)!!.unsafeCast<Element>() }
			val links = nav.getElementsByTagName("a")
			val list = nav.querySelector("ul").unsafeCast<HTMLElement>()
			var current: Element? = null
			val observer = IntersectionObserver({ _, _ ->
				val link = links.item(elements.indexOfLast { it.getBoundingClientRect().top < window.innerHeight * .25 })
				if (link != current) {
					current?.removeAttribute("aria-current")
					link?.setAttribute("aria-current", "location")
					current = link
					link?.unsafeCast<HTMLElement>()?.let { list.keepInView(it) }
				}
			}, IntersectionObserverInit(rootMargin = "0px 0px -75% 0px"))
			elements.forEach { observer.observe(it.unsafeCast<web.dom.Element>()) }
			onDispose { observer.disconnect() }
		}
	}) {
		P({ classes(TableOfContentsStyle.title) }) { Text("On this page") }
		HeadingLinks(headings)
	} }
}

/**
 * Scrolls this outline list, never the page, so [link] keeps about two entries (64 px, at most a fifth of the list) above and below it.
 * `offsetTop` of both is measured from the sticky `nav`, their nearest positioned ancestor.
 */
private fun HTMLElement.keepInView(link: HTMLElement) {
	val margin = minOf(64.0, clientHeight / 5.0)
	val top = (link.offsetTop - offsetTop).toDouble()
	if (top < scrollTop + margin || top + link.offsetHeight > scrollTop + clientHeight - margin) {
		scrollTo(ScrollToOptions(top = top - margin, behavior = ScrollBehavior.SMOOTH))
	}
}

/** The same links folded into a `details` above the text, for the screens without the sidebar: one ruled line while closed. */
@Composable
fun CompactTableOfContents(headings: List<Pair<Int, String>>) {
	Style(TableOfContentsStyle)

	Details({
		classes(TableOfContentsStyle.compact)
	}) {
		Summary({ classes(TableOfContentsStyle.title) }) {
			LucideList()
			Text("Contents")
			LucideChevronDown()
		}
		HeadingLinks(headings)
	}
}

object TableOfContentsStyle : StyleSheet() {
	val fill by keyframes {
		from { transform { scaleY(0) } }
		to { transform { scaleY(1) } }
	}

	/**
	 * The left rule fills with the reading progress of the article text: from its top reaching the top of the viewport to its end reaching the
	 * bottom (`contain` range of a view timeline). Pure CSS, browsers without scroll-driven animations keep the plain rule.
	 */
	val sidebar by style {
		borderLeft(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
		paddingLeft(1.2.cssRem)
		position(Position.Sticky)
		top(6.cssRem)

		self + before style {
			backgroundColor(Color(AppStyle.ACCENT_COLOR))
			content("")
			height(100.percent)
			left((-1).px)
			position(Position.Absolute)
			top(0.px)
			transformOrigin(TransformOrigin.of(Edge.Top))
			width(1.px)
			property("animation", "${fill.name} linear both")
			property("animation-timeline", ARTICLE_TIMELINE)
			property("animation-range", "contain 0% contain 100%")
			transform { scaleY(0) }
		}
	}

	/** The chevron is the last icon of the summary and turns when the list opens. */
	val compact by style {
		borderBottom(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
		borderTop(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
		marginBottom(2.cssRem)
		padding(.75.cssRem, 0.px)

		"summary" {
			cursor(Cursor.Pointer)
			listStyle(ListStyle.None)
			margin(0.px)
		}

		"summary svg:last-child" {
			marginLeft(autoLength)
			transitions {
				properties("rotate") { duration(.2.s) }
			}
		}

		desc(self + attr("open"), "summary") style {
			marginBottom(.7.cssRem)
		}

		desc(self + attr("open"), "summary svg:last-child") style {
			rotate(180.deg)
		}
	}

	val title by style {
		alignItems(AlignItems.Center)
		color(Color(AppStyle.TEXT_MUTED_COLOR))
		display(DisplayStyle.Flex)
		fontFamily(AppStyle.MONO_FONT_FAMILY, "monospace")
		fontSize(.75.cssRem)
		fontWeight(700)
		gap(.5.cssRem)
		letterSpacing(.08.em)
		margin(0.px, 0.px, .8.cssRem)
		textTransform(TextTransform.Uppercase)

		"svg" {
			color(Color(AppStyle.VIOLET_COLOR))
		}
	}

	/** Long outlines scroll inside the sticky box, which keeps the progress rule on its edge. */
	val list by style {
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		gap(.15.cssRem)
		listStyle(ListStyle.None)
		margin(0.px)
		maxHeight(70.vh)
		overflowX(Overflow.Hidden)
		overflowY(Overflow.Auto)
		padding(0.px)
		scrollbarWidth(ScrollbarWidth.Thin)

		"a" {
			color(Color(AppStyle.TEXT_MUTED_COLOR))
			display(DisplayStyle.Block)
			overflowWrap(OverflowWrap.Anywhere)
			fontSize(.88.cssRem)
			lineHeight(1.45.number)
			padding(.25.cssRem, 0.px)
			textDecorationLine(TextDecorationLine.None)
			transitions {
				properties("color") { duration(.15.s) }
			}
		}

		"a:hover" {
			color(Color(AppStyle.LINK_COLOR))
		}

		"li[data-level='3']" {
			paddingLeft(.9.cssRem)
		}

		"li[data-level='4']" {
			paddingLeft(1.8.cssRem)
		}

		/** Marked by color only: bold text is wider and would wrap some headings onto a new line. */
		"a[aria-current]" {
			color(Color.white)
		}
	}
}
