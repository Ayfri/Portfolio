package io.github.ayfri.layouts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.compose.css.functions.clamp
import com.varabyte.kobweb.core.AppGlobals
import com.varabyte.kobweb.core.rememberPageContext
import com.varabyte.kobweb.navigation.Anchor
import com.varabyte.kobweb.silk.components.icons.lucide.LucideArrowLeft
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
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.css.JustifyContent
import org.jetbrains.compose.web.dom.*

/** The text column and the outline beside it, which the hero and the cover line up with. */
private val readingWidth = 46.cssRem
private val outlineWidth = 17.cssRem
private val columnsGap = 4.cssRem
private val layoutWidth = 67.cssRem
/** From this width the outline sits beside the text, and its progress rule replaces the reading progress bar under the header. */
val articleTwoColumnsBreak = 72.cssRem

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
	val headings = entry?.headings.orEmpty()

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
			classes(MarkdownStyle.page)
		}) {
			Header({
				classes(MarkdownStyle.hero)
			}) {
				Anchor("/articles/", {
					classes(MarkdownStyle.back)
				}) {
					LucideArrowLeft()
					Text("All articles")
				}

				H1({
					entry?.let {
						attr(TRANSITION_NAME_ATTRIBUTE, it.titleTransition)
						style { property("view-transition-name", it.titleTransition) }
					}
				}) {
					Text(title)
				}

				P({ classes(MarkdownStyle.lede) }) { Text(plainDescription) }

				/** Author and dates in one row: the cover already shows the main tags, so the header ends here. */
				Div({
					classes(MarkdownStyle.byline)
				}) {
					Avatar("Portrait of Pierre Roy") { classes(MarkdownStyle.avatar) }
					Div {
						Anchor("/about-me/") { Text("Pierre Roy") }
						ArticleMeta(date, dateModified, entry?.readingTime ?: 1)
					}
				}
			}

			field("image")?.let { cover ->
				Figure({
					classes(MarkdownStyle.cover)
				}) {
					/** The size attributes reserve the 1200x630 box before it loads, and it is the largest paint of the page. */
					Img(cover, title) {
						attr("width", "1200")
						attr("height", "630")
						attr("fetchpriority", "high")
						entry?.let {
							attr(TRANSITION_NAME_ATTRIBUTE, it.coverTransition)
							style { property("view-transition-name", it.coverTransition) }
						}
					}
				}
			}

			Div({
				classes(MarkdownStyle.body)
			}) {
				/** Outside the text, whose link colors would take over its links. Hidden in two columns, where it takes no grid cell. */
				if (headings.isNotEmpty()) CompactTableOfContents(headings)

				Div({
					classes(MarkdownStyle.prose)
				}) {
					content()

					ShareSection(title, canonicalUrl)

					PreferredSource()
				}

				if (headings.isNotEmpty()) {
					Aside({ classes(MarkdownStyle.outline) }) {
						TableOfContents(headings, MarkdownStyle.prose)
					}
				}
			}

			if (relatedArticles.isNotEmpty()) {
				Div({ classes(MarkdownStyle.related) }) {
					RelatedArticles(relatedArticles)
				}
			}
		}
	}

	Footer()
}

object MarkdownStyle : StyleSheet() {
	val page by style {
		boxSizing(BoxSizing.BorderBox)
		margin(0.px, autoLength)
		maxWidth(layoutWidth + 3.cssRem)
		padding(2.5.cssRem, 1.5.cssRem, 4.cssRem)

		media(mediaMaxWidth(AppStyle.mobileThirdBreak)) {
			self {
				padding(1.5.cssRem, 1.cssRem, 3.cssRem)
			}
		}
	}

	val hero by style {
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		gap(1.1.cssRem)
		margin(0.px, autoLength)
		maxWidth(layoutWidth)

		"h1" {
			color(Color.white)
			fontSize(clamp(2.cssRem, 4.5.vw, 3.3.cssRem))
			letterSpacing((-0.02).em)
			lineHeight(1.12.number)
			margin(0.px)
			maxWidth(56.cssRem)
			textWrap(TextWrap.Balance)
		}
	}

	val back by style {
		alignItems(AlignItems.Center)
		color(Color(AppStyle.TEXT_MUTED_COLOR))
		display(DisplayStyle.LegacyInlineFlex)
		fontFamily(AppStyle.MONO_FONT_FAMILY, "monospace")
		fontSize(.85.cssRem)
		gap(.4.cssRem)
		textDecorationLine(TextDecorationLine.None)
		width(Width.FitContent)

		hover(self) style {
			color(Color(AppStyle.LINK_COLOR))
		}
	}

	val lede by style {
		color(Color(AppStyle.ARTICLE_TEXT_COLOR))
		fontSize(clamp(1.1.cssRem, 2.vw, 1.3.cssRem))
		lineHeight(1.55.number)
		margin(0.px)
		maxWidth(readingWidth)
		textWrap(TextWrap.Pretty)
	}

	val byline by style {
		alignItems(AlignItems.Center)
		display(DisplayStyle.Flex)
		gap(.85.cssRem)
		marginTop(.4.cssRem)

		child(self, type("div")) style {
			display(DisplayStyle.Flex)
			flexDirection(FlexDirection.Column)
			gap(.2.cssRem)
		}

		"a" {
			color(Color.white)
			fontWeight(600)
			textDecorationLine(TextDecorationLine.None)
			transitions {
				properties("color") { duration(.2.s) }
			}
		}

		"a:hover" {
			color(Color(AppStyle.ACCENT_COLOR))
		}
	}

	val avatar by style {
		border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_STRONG_COLOR))
		borderRadius(50.percent)
		height(2.8.cssRem)
		objectFit(ObjectFit.Cover)
		width(2.8.cssRem)
	}

	/** Exactly as wide as the hero and the two columns below, so the three edges line up. */
	val cover by style {
		margin(2.8.cssRem, autoLength, 3.5.cssRem)
		maxWidth(layoutWidth)

		media(mediaMaxWidth(AppStyle.mobileThirdBreak)) {
			self {
				margin(1.8.cssRem, autoLength, 2.cssRem)
			}
		}

		"img" {
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_STRONG_COLOR))
			borderRadius(1.cssRem)
			display(DisplayStyle.Block)
			height(autoLength)
			width(100.percent)
		}
	}

	/** Lets the outline beside the text follow the timeline the text declares. */
	val body by style {
		property("timeline-scope", ARTICLE_TIMELINE)
		display(DisplayStyle.Grid)
		gap(columnsGap)
		gridTemplateColumns { minmax(0.px, readingWidth) }
		justifyContent(JustifyContent.Center)

		media(mediaMinWidth(articleTwoColumnsBreak)) {
			self {
				gridTemplateColumns {
					minmax(0.px, readingWidth)
					size(outlineWidth)
				}
			}

			desc(self, className(TableOfContentsStyle.compact)) style {
				display(DisplayStyle.None)
			}
		}
	}

	val outline by style {
		display(DisplayStyle.None)

		media(mediaMinWidth(articleTwoColumnsBreak)) {
			self {
				display(DisplayStyle.Block)
			}
		}
	}

	val related by style {
		margin(0.px, autoLength)
		maxWidth(layoutWidth)
	}

	val prose by style {
		property("view-timeline-name", ARTICLE_TIMELINE)
		fontSize(1.1.cssRem)
		lineHeight(1.8.number)
		minWidth(0.px)
		property("tab-size", 4)

		"h2" {
			fontSize(1.6.cssRem)
			margin(3.2.cssRem, 0.px, 1.cssRem)
		}

		"h3" {
			fontSize(1.3.cssRem)
			margin(2.2.cssRem, 0.px, .8.cssRem)
		}

		"h4" {
			fontSize(1.1.cssRem)
		}

		/** Clears the sticky site header when an outline link scrolls to a heading. */
		list("h2", "h3", "h4", "h5", "h6") style {
			color(Color.white)
			lineHeight(1.3.number)
			scrollMarginTop(6.cssRem)
			textWrap(TextWrap.Balance)
		}

		list("p", "li", "td") style {
			color(Color(AppStyle.ARTICLE_TEXT_COLOR))
		}

		"p" {
			textWrap(TextWrap.Pretty)
		}

		linkStyle(desc(self, "li"))

		":not(pre) > code" {
			backgroundColor(Color(AppStyle.SURFACE_RAISED))
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
			borderRadius(.35.cssRem)
			fontSize(.9.em)
			padding(.1.cssRem, .35.cssRem)
		}

		"img" {
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
			borderRadius(.8.cssRem)
			maxWidth(100.percent)
		}

		"pre" {
			backgroundColor(Color(AppStyle.CARD_BACKGROUND))
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
			borderRadius(.8.cssRem)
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
			"h2" {
				fontSize(1.4.cssRem)
			}
		}
	}
}
