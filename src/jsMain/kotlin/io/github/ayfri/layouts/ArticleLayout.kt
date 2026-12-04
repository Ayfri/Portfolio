package io.github.ayfri.layouts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.compose.css.functions.min
import com.varabyte.kobweb.core.AppGlobals
import com.varabyte.kobweb.core.rememberPageContext
import com.varabyte.kobwebx.markdown.markdown
import io.github.ayfri.*
import io.github.ayfri.components.*
import io.github.ayfri.components.articles.*
import io.github.ayfri.externals.HighlightCode
import io.github.ayfri.jsonld.AVATAR_URL
import io.github.ayfri.jsonld.PageType
import io.github.ayfri.jsonld.articleNodes
import io.github.ayfri.jsonld.pageGraph
import io.github.ayfri.utils.list
import io.github.ayfri.utils.webkitScrollbar
import io.github.ayfri.utils.webkitScrollbarThumb
import io.github.ayfri.utils.webkitScrollbarTrack
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.dom.*

@Composable
fun ArticleLayout(content: @Composable () -> Unit) {
	Style(AppStyle)
	Style(MarkdownStyle)
	Style(ArticleListStyle)
	Style(CodeTheme)

	val context = rememberPageContext()
	val frontMatter = context.markdown!!.frontMatter
	fun field(name: String) = frontMatter[name]?.firstOrNull()

	val title = field("title")!!
	val description = field("description")!!
	val keywords = field("keywords") ?: ""
	val date = field("date-created") ?: ""
	val dateModified = field("date-modified") ?: date
	val entry = remember(title) { articlesEntries.find { it.title == title } }
	val plainDescription = remember(description) { description.withoutMarkdownLinks().replace("`", "") }

	/** The entry holds the headings of the body only, the title is always the first line of the table of contents. */
	val headings = remember(title, entry) { listOf(1 to title) + entry?.headings.orEmpty() }

	/** The path only: with the export query attached this never matched an entry, so each article listed itself. */
	val currentPath = context.route.path
	val keywordsList = remember(keywords) { keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
	val relatedArticles = remember(currentPath, keywordsList) { findRelatedArticles(currentPath, keywordsList) }

	val canonicalUrl = context.canonicalUrl
	val image = remember(entry) { entry?.image?.let { AppGlobals["url"] + it } ?: AVATAR_URL }
	/** X and Facebook share cards don't render AVIF, while Google reads it fine in the BlogPosting image. */
	val shareImage = image.takeUnless { it == AVATAR_URL || it.endsWith(".avif") }
	val jsonLD = remember(entry, canonicalUrl) {
		entry?.let { pageGraph(canonicalUrl, PageType.WebPage, title, plainDescription, *articleNodes(it, canonicalUrl, plainDescription, image)) }
	}

	setPageHead(
		"$title - ${AppGlobals["author"]}'s Blog",
		plainDescription,
		canonicalUrl,
		markdownAlternate = canonicalUrl + "index.md",
		article = entry,
		image = shareImage ?: AVATAR_URL,
		imageAlt = shareImage?.let { title } ?: "Portrait of Pierre Roy",
		jsonLD = jsonLD,
	)

	HighlightCode()
	ReadingProgressBar()
	BackToTopButton()
	Header()

	Main({
		id("main")
	}) {
		Article({
			classes(MarkdownStyle.article)
		}) {
			Header({
				classes(MarkdownStyle.header)
			}) {
				ArticleMeta(date, dateModified, entry?.readingTime ?: 1)

				H1 { Text(title) }

				TagList(keywordsList)

				/** The size attributes reserve the 1200x630 box of the share image before it loads, and it is the largest paint of the page. */
				field("image")?.let { cover ->
					Img(cover, title) {
						classes(MarkdownStyle.cover)
						attr("width", "1200")
						attr("height", "630")
						attr("fetchpriority", "high")
					}
				}
			}

			if (headings.isNotEmpty()) TableOfContents(headings)

			content()

			if (relatedArticles.isNotEmpty()) RelatedArticles(relatedArticles)

			ShareSection(title, canonicalUrl)

			PreferredSource()
		}
	}

	Footer()
}

object MarkdownStyle : StyleSheet() {
	val article by style {
		boxSizing(BoxSizing.BorderBox)
		fontSize(1.1.cssRem)
		lineHeight(1.75.number)
		margin(0.px, autoLength)
		maxWidth(50.cssRem)
		padding(3.cssRem, 1.25.cssRem)
		property("tab-size", 4)

		"h1" {
			color(Color.white)
			fontSize(2.6.cssRem)
			margin(.6.cssRem, 0.px, 1.cssRem)
		}

		"h2" {
			fontSize(1.7.cssRem)
			margin(2.8.cssRem, 0.px, 1.cssRem)
		}

		"h3" {
			fontSize(1.3.cssRem)
			margin(2.cssRem, 0.px, .8.cssRem)
		}

		"h4" {
			fontSize(1.1.cssRem)
		}

		list("h2", "h3", "h4", "h5", "h6") style {
			color(Color.white)
		}

		list("p", "li", "td") style {
			color(Color(AppStyle.ARTICLE_TEXT_COLOR))
		}

		linkStyle(desc(self, "li"))

		"p" {
			self + lastOfType style {
				marginBottom(0.px)
			}
		}

		":not(pre) > code" {
			backgroundColor(Color(AppStyle.SURFACE_RAISED))
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
			borderRadius(.35.cssRem)
			fontSize(.9.em)
			padding(.1.cssRem, .35.cssRem)
		}

		"img" {
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
			borderRadius(.6.cssRem)
			maxWidth(100.percent)
		}

		"pre" {
			backgroundColor(Color(AppStyle.CARD_BACKGROUND))
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
			borderRadius(.7.cssRem)
			fontSize(.9.cssRem)
			lineHeight(1.6.number)
			overflowX(Overflow.Auto)
			padding(1.25.cssRem)

			self + webkitScrollbar style {
				height(8.px)
			}

			self + webkitScrollbarThumb style {
				backgroundColor(Color(tint("white", 20)))
				borderRadius(.5.cssRem)
			}

			self + webkitScrollbarTrack style {
				backgroundColor(Color.transparent)
			}
		}

		"table" {
			borderCollapse(BorderCollapse.Collapse)
			display(DisplayStyle.Block)
			fontSize(.9.cssRem)
			margin(1.5.cssRem, 0.px)
			overflowX(Overflow.Auto)
		}

		list("td", "th") style {
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
			padding(.5.cssRem, .75.cssRem)
			textAlign("left")
			property("vertical-align", "top")
		}

		"th" {
			backgroundColor(Color(AppStyle.SURFACE_RAISED))
			color(Color.white)
		}

		"blockquote" {
			borderLeft(2.px, LineStyle.Solid, Color(AppStyle.ACCENT_COLOR))
			color(Color(AppStyle.TEXT_MUTED_COLOR))
			margin(1.5.cssRem, 0.px)
			padding(.2.cssRem, 0.px, .2.cssRem, 1.25.cssRem)
		}

		media(mediaMaxWidth(AppStyle.mobileThirdBreak)) {
			"h1" {
				fontSize(2.cssRem)
			}

			"h2" {
				fontSize(1.45.cssRem)
			}
		}
	}

	/**
	 * Wider than the text column it sits in: centered on the column and capped by the viewport, so it stays almost full-bleed on phones. `img.cover`
	 * outranks the `.article img` rule, which would cap it to the column.
	 */
	val cover by style {
		type("img") + self style {
			display(DisplayStyle.Block)
			height(autoLength)
			marginTop(2.2.cssRem)
			marginLeft(50.percent)
			borderRadius(1.cssRem)
			boxShadow(offsetY = 30.px, blurRadius = 90.px, color = Color(tint(AppStyle.VIOLET_COLOR, 18)))
			maxWidth(MaxWidth.None)
			translate((-50).percent)
			width(min(72.cssRem, 100.vw - 2.5.cssRem))
		}
	}

	val header by style {
		borderBottom(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
		marginBottom(2.5.cssRem)
		paddingBottom(1.8.cssRem)
	}
}
