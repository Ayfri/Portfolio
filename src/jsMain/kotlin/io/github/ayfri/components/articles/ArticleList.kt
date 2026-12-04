package io.github.ayfri.components.articles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.navigation.Anchor
import com.varabyte.kobweb.silk.components.icons.lucide.LucideCalendar
import com.varabyte.kobweb.silk.components.icons.lucide.LucideClock
import com.varabyte.kobweb.silk.components.icons.lucide.LucideRefreshCw
import io.github.ayfri.*
import io.github.ayfri.components.IconLabel
import io.github.ayfri.components.TagList
import io.github.ayfri.data.ArticleEntry
import io.github.ayfri.utils.gradientBorderBackground
import io.github.ayfri.utils.neonEdgeGradient
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.JustifyContent
import org.jetbrains.compose.web.dom.*

/** Date, reading time and last update line, shared by the featured article card and the article page header. */
@Composable
fun ArticleMeta(date: String, dateModified: String, readingTime: Int) {
	P({
		classes(AppStyle.monoFont, ArticleListStyle.meta)
	}) {
		IconLabel(formatLongDate(date)) { LucideCalendar() }
		IconLabel("$readingTime min read") { LucideClock() }
		if (date != dateModified) IconLabel("updated ${formatLongDate(dateModified)}", ArticleListStyle.updated) { LucideRefreshCw() }
	}
}

/** A grid of article cards. With [featureFirst], the first one takes the whole row, its cover beside its text. */
@Composable
fun ArticleList(entries: List<ArticleEntry>, featureFirst: Boolean = false) {
	Ul({
		classes(ArticleListStyle.grid)
	}) {
		/** Keyed by path: a new filter or order moves the cards that stay instead of recomposing every card by its position. */
		entries.forEachIndexed { index, entry ->
			key(entry.path) {
				val featured = featureFirst && index == 0
				Li({
					if (featured) classes(ArticleListStyle.featuredItem)
				}) {
					ArticleCard(entry, featured)
				}
			}
		}
	}
}

@Composable
private fun ArticleCard(entry: ArticleEntry, featured: Boolean) {
	Anchor(entry.path, {
		classes(AppStyle.litCard, ArticleListStyle.card)
		if (featured) classes(ArticleListStyle.featured)
	}) {
		/** The cover repeats the title, so it is decorative here. Only the featured one is above the fold. */
		entry.image?.let { image ->
			Div({
				classes(ArticleListStyle.cover)
			}) {
				Img(image, "") {
					attr(TRANSITION_NAME_ATTRIBUTE, entry.coverTransition)
					attr("width", "1200")
					attr("height", "630")
					attr("loading", if (featured) "eager" else "lazy")
					attr("decoding", "async")
				}
			}
		}

		Div({
			classes(ArticleListStyle.content)
		}) {
			/** The cover already shows the date and reading time, the featured card adds the last update beside its larger text. */
			if (featured) ArticleMeta(entry.date, entry.dateModified, entry.readingTime)
			H2({ attr(TRANSITION_NAME_ATTRIBUTE, entry.titleTransition) }) { Text(entry.title) }
			P({ classes(ArticleListStyle.description) }) { Text(entry.desc.withoutMarkdownLinks()) }
			TagList(entry.keywords, ArticleListStyle.keywords, max = if (featured) 5 else 3)
		}
	}
}

object ArticleListStyle : StyleSheet() {
	val grid by style {
		display(DisplayStyle.Grid)
		gap(1.5.cssRem)
		gridTemplateColumns {
			repeat(GridEntry.Repeat.Auto.Type.AutoFill) {
				minmax(19.cssRem, 1.fr)
			}
		}
		listStyle(ListStyle.None)
		margin(0.px)
		padding(0.px)

		child(self, type("li")) style {
			display(DisplayStyle.Flex)
		}
	}

	val featuredItem by style {
		gridColumn(1, -1)
	}

	/** Neutral at rest, the neon logo edge, a violet halo, a lift and a slow cover zoom on hover, like the featured projects of the home page. */
	val card by style {
		color(CSSColor.Inherit)
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		overflow(Overflow.Hidden)
		textDecorationLine(TextDecorationLine.None)
		width(100.percent)

		transitions {
			properties("box-shadow", "translate") { duration(.3.s) }
		}

		hover(self) style {
			gradientBorderBackground(neonEdgeGradient)
			boxShadow(offsetY = 14.px, blurRadius = 44.px, spreadRadius = (-18).px, color = Color(tint(AppStyle.VIOLET_COLOR, 60)))
			translate(0.px, (-3).px)
		}

		desc(hover(self), "img") style {
			scale(1.04)
		}

		desc(hover(self), "h2") style {
			color(Color(AppStyle.ACCENT_COLOR))
		}
	}

	val cover by style {
		aspectRatio(AspectRatio.of(1200, 630))
		backgroundColor(Color(AppStyle.CONTENT_BACKGROUND_COLOR))
		borderBottom(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
		overflow(Overflow.Hidden)

		"img" {
			display(DisplayStyle.Block)
			height(100.percent)
			objectFit(ObjectFit.Cover)
			width(100.percent)
			transitions {
				properties("scale") { duration(.6.s) }
			}
		}
	}

	val content by style {
		display(DisplayStyle.Flex)
		flex(1)
		flexDirection(FlexDirection.Column)
		gap(.65.cssRem)
		padding(1.2.cssRem, 1.35.cssRem, 1.4.cssRem)

		"h2" {
			color(Color.white)
			fontFamily(AppStyle.MONO_FONT_FAMILY, "monospace")
			fontSize(1.15.cssRem)
			lineHeight(1.4.number)
			margin(0.px)
			transitions {
				properties("color") { duration(.2.s) }
			}
		}
	}

	val description by style {
		color(Color(AppStyle.TEXT_MUTED_COLOR))
		fontSize(.95.cssRem)
		lineHeight(1.55.number)
		margin(0.px)
	}

	/** The cover beside the text from the first breakpoint up, with a larger title. Declared after the classes it targets, which must exist by then. */
	val featured by style {
		media(mediaMinWidth(AppStyle.mobileFirstBreak)) {
			self {
				flexDirection(FlexDirection.Row)
			}

			desc(self, className(cover)) style {
				borderBottom(0.px)
				borderRight(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
				flex("1 1 58%")
				minWidth(0.px)
			}

			desc(self, className(content)) style {
				flex("1 1 42%")
				justifyContent(JustifyContent.Center)
				minWidth(0.px)
				padding(2.cssRem)
			}

			desc(self, "h2") style {
				fontSize(1.6.cssRem)
			}

			desc(self, className(description)) style {
				fontSize(1.05.cssRem)
			}
		}
	}

	val meta by style {
		color(Color(AppStyle.TEXT_MUTED_COLOR))
		display(DisplayStyle.Flex)
		flexWrap(FlexWrap.Wrap)
		fontSize(.8.cssRem)
		gap(.3.cssRem, 1.2.cssRem)
		margin(0.px)
	}

	val updated by style {
		color(Color(AppStyle.LINK_COLOR))
	}

	/** Pushed to the bottom, so the tags of a row of cards line up. */
	val keywords by style {
		marginTop(autoLength)
		paddingTop(.3.cssRem)
	}
}
