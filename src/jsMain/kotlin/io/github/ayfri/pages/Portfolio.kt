package io.github.ayfri.pages

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.core.Page
import com.varabyte.kobweb.silk.components.icons.lucide.*
import io.github.ayfri.AppStyle
import io.github.ayfri.articlesEntries
import io.github.ayfri.components.Dd
import io.github.ayfri.components.Dialog
import io.github.ayfri.components.Dl
import io.github.ayfri.components.Dt
import io.github.ayfri.components.Fact
import io.github.ayfri.components.Figure
import io.github.ayfri.components.GitHubIcon
import io.github.ayfri.components.Icon
import io.github.ayfri.data.REPO_LINK
import io.github.ayfri.data.portfolioData
import io.github.ayfri.layouts.PageLayout
import io.github.ayfri.localImage
import io.github.ayfri.markdownParagraph
import io.github.ayfri.tint
import io.github.ayfri.utils.list
import io.github.ayfri.utils.revealOnScroll
import org.jetbrains.compose.web.attributes.ATarget
import org.jetbrains.compose.web.attributes.target
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.dom.*

/** What the site is built with: the tool, then what it does here. */
private val stack = listOf(
	"Kotlin 2.4" to "Every page, every style rule and the build script.",
	"Kobweb 0.25" to "Routing, static export and the head, on Compose HTML 1.12.",
	"esbuild" to "Bundles and minifies the compiled Kotlin/JS modules into one script.",
	"GitHub data" to "A JSON snapshot on the api branch of the repository, refreshed weekly by a GitHub Actions cron.",
	"Cloudflare Pages" to "Hosts the static export.",
	"GitHub Actions" to "Builds and deploys the site on every push to master.",
)

private class PipelineStep(val title: String, val text: String)

private val pipeline = listOf(
	PipelineStep(
		"Download the GitHub data",
		"The build downloads the snapshot of my repositories and keeps the projects with more than one star or activity in the last three years.",
	),
	PipelineStep(
		"Render the Markdown",
		"Articles and project READMEs go from Markdown to HTML at build time. The build also writes `llms.txt`, a Markdown copy of every article and the RSS feed.",
	),
	PipelineStep(
		"Compile and bundle",
		"Kotlin/JS compiles the pages and the styles, and esbuild bundles and minifies the result into one script.",
	),
	PipelineStep(
		"Prerender every page",
		"`kobwebExport` loads each route in headless Chrome and saves its HTML, project pages included.",
	),
	PipelineStep(
		"Deploy",
		"GitHub Actions publishes the export to Cloudflare Pages on every push to master.",
	),
)

/** What the browser does with the exported site. */
private val browser = listOf(
	"Paint" to "The prerendered HTML shows up first, before any script has run.",
	"Render" to "Compose renders the page again once the script has loaded.",
	"Adopt" to "Article and README bodies are taken from the prerendered HTML instead of being shipped in the JavaScript.",
	"Navigate" to "Page changes use view transitions.",
)

/**
 * Label and value of the measured facts, in the order of [measureIcons]. Measured on 2026-12-04 on the export: Brotli level 11 of the site
 * script, median of 10 warm loads with 4x CPU throttling (`scripts/perf/perf.ts`). Update them when the bundle changes a lot.
 */
val portfolioMeasures = listOf(
	"KB of JavaScript (Brotli)" to "256",
	"s of script on the home page, 4x slower CPU" to "1.7",
)

private val measureIcons = listOf<Icon>({ LucideCode() }, { LucideClock() })

private class Screenshot(val image: String, val caption: String)

private val screenshots = listOf(
	Screenshot(localImage("portfolio-1.png"), "Where it started: my GitHub profile README, which linked to an older portfolio."),
	Screenshot(localImage("portfolio-2.png"), "A Figma mockup of the skills page, with the navbar, the skill cards and the contact form."),
	Screenshot(localImage("portfolio-3.png"), "The first Compose HTML code in IntelliJ, from August 2022, with a hand-written router and a custom marked renderer."),
	Screenshot(localImage("portfolio-4.png"), "A GitHub Pages build and deployment of the Ayfri.github.io repository, 49 seconds in total."),
)

@Page("/portfolio/index")
@Composable
fun Portfolio() {
	PageLayout(
		"Portfolio",
		description = "How this Kotlin and Compose for Web portfolio was designed and built, from the first school-project prototype in 2022 to the site you're browsing today.",
	) {
		Style(PortfolioStyle)

		Div({
			classes(AppStyle.sections, PortfolioStyle.container)
		}) {
			Header({
				classes(PortfolioStyle.header)
			}) {
				H1({
					classes(AppStyle.title, PortfolioStyle.title)
				}) {
					Text("This portfolio")
				}

				P({
					markdownParagraph(
						"""
						I created this portfolio first because my school asked me to, but it turned into a long-running playground I keep coming back to.
						No HTML files, no CSS files, no JavaScript I wrote by hand, every page and every style rule is Kotlin compiled to JavaScript through [Kobweb](https://kobweb.varabyte.com/) and Compose HTML.
					""".trimIndent(), true
					)
					classes(PortfolioStyle.intro)
				})

				Div({
					classes(PortfolioStyle.actions)
				}) {
					A("/articles/building-this-portfolio/", {
						classes(AppStyle.button, AppStyle.primaryButton)
					}) {
						Text("Read the full story")
						LucideArrowRight()
					}

					A(REPO_LINK, {
						classes(AppStyle.button)
						target(ATarget.Blank)
					}) {
						GitHubIcon()
						Text("View source")
					}
				}
			}

			Section({
				classes(PortfolioStyle.section)
			}) {
				H2({ classes(PortfolioStyle.heading) }) { Text("Stack") }

				Div({
					classes(PortfolioStyle.rows)
				}) {
					Dl {
						stack.forEach { (name, text) ->
							Dt { Text(name) }
							Dd { Text(text) }
						}
					}
				}
			}

			Section({
				classes(PortfolioStyle.section)
			}) {
				H2({ classes(PortfolioStyle.heading) }) { Text("From source to page") }

				Ol({
					classes(PortfolioStyle.steps)
				}) {
					pipeline.forEachIndexed { index, step ->
						Li {
							Span({
								classes(AppStyle.monoFont, PortfolioStyle.stepNumber)
								attr("aria-hidden", "true")
							}) {
								Text("0${index + 1}")
							}

							Div {
								B { Text(step.title) }
								P({
									markdownParagraph(step.text)
								})
							}
						}
					}
				}

				H3({ classes(PortfolioStyle.subheading) }) { Text("Then, in the browser") }

				Div({
					classes(PortfolioStyle.rows)
				}) {
					Dl {
						browser.forEach { (name, text) ->
							Dt { Text(name) }
							Dd { Text(text) }
						}
					}
				}
			}

			Section({
				classes(PortfolioStyle.section)
			}) {
				H2({ classes(PortfolioStyle.heading) }) { Text("In numbers") }

				Ul({
					classes(AppStyle.facts)
				}) {
					Fact({ LucidePenTool() }, articlesEntries.size.toString(), "articles")
					Fact({ LucideGitBranch() }, portfolioData.repos.size.toString(), "project pages")
					portfolioMeasures.forEachIndexed { index, (label, value) ->
						Fact(measureIcons[index], value, label)
					}
				}
			}

			Section({
				classes(PortfolioStyle.section)
			}) {
				H2({ classes(PortfolioStyle.heading) }) { Text("How it looked") }

				P({
					markdownParagraph("Four captures from the start of the project, click one to enlarge it. The later versions are in [the full story](/articles/building-this-portfolio/).")
					classes(PortfolioStyle.lead)
				})

				Div({
					classes(PortfolioStyle.shots)
				}) {
					screenshots.forEachIndexed { index, shot ->
						Figure({
							classes(PortfolioStyle.shot)
						}) {
							val dialogId = "portfolio-image-$index"

							Button({
								classes(PortfolioStyle.shotButton)
								attr("aria-label", "Enlarge screenshot ${index + 1}")
								attr("command", "show-modal")
								attr("commandfor", dialogId)
							}) {
								Img(shot.image, shot.caption) { attr("loading", "lazy") }
								LucideExpand()
							}

							Dialog({
								classes(PortfolioStyle.lightbox)
								id(dialogId)
								attr("closedby", "any")
							}) {
								Button({
									attr("aria-label", "Close")
									attr("command", "close")
									attr("commandfor", dialogId)
								}) {
									Img(shot.image, shot.caption)
								}
							}

							P { Text(shot.caption) }
						}
					}
				}
			}

			Section({
				classes(PortfolioStyle.section)
			}) {
				H2({ classes(PortfolioStyle.heading) }) { Text("What's next") }

				P({
					markdownParagraph(
						"""
						I built [Lithe](/articles/imagining-lithe/), a Kotlin web framework where a component is one file of HTML, Kotlin and scoped CSS.
						This portfolio will move to it once it is stable.
					""".trimIndent()
					)
					classes(PortfolioStyle.lead)
				})
			}
		}
	}
}

object PortfolioStyle : StyleSheet() {
	val container by style {
		maxWidth(64.cssRem)
	}

	val header by style {
		marginBottom(1.cssRem)
	}

	val title by style {
		marginBottom(.8.cssRem)
	}

	val intro by style {
		fontSize(1.15.cssRem)
		margin(0.px, 0.px, 1.6.cssRem)
		maxWidth(44.cssRem)
	}

	val actions by style {
		display(DisplayStyle.Flex)
		flexWrap(FlexWrap.Wrap)
		gap(.75.cssRem)
	}

	val section by style {
		paddingTop(3.5.cssRem)
	}

	val heading by style {
		borderBottom(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
		color(Color.white)
		fontSize(1.6.cssRem)
		margin(0.px, 0.px, 1.2.cssRem)
		paddingBottom(.9.cssRem)
	}

	val subheading by style {
		color(Color.white)
		fontSize(1.15.cssRem)
		margin(2.cssRem, 0.px, .8.cssRem)
	}

	val lead by style {
		color(Color(AppStyle.TEXT_MUTED_COLOR))
		margin(0.px, 0.px, 1.4.cssRem)
		maxWidth(44.cssRem)
	}

	/** Wrapper of a `dl`, which takes no class: a name column and a text column, a hairline over every row. */
	val rows by style {
		"dl" {
			display(DisplayStyle.Grid)
			gap(0.px, 1.5.cssRem)
			gridTemplateColumns("12rem minmax(0, 1fr)")
			margin(0.px)
		}

		list("dt", "dd") style {
			borderTop(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
			padding(.8.cssRem, 0.px)
		}

		"dt" {
			color(Color.white)
			fontFamily(AppStyle.MONO_FONT_FAMILY, "monospace")
			fontSize(.95.cssRem)
			fontWeight(600)
		}

		"dd" {
			color(Color(AppStyle.TEXT_MUTED_COLOR))
			margin(0.px)
		}

		media(mediaMaxWidth(AppStyle.mobileThirdBreak)) {
			"dl" {
				gridTemplateColumns("minmax(0, 1fr)")
			}

			"dt" {
				paddingBottom(0.px)
			}

			"dd" {
				borderTop(0.px, LineStyle.None, Color.transparent)
				paddingTop(.2.cssRem)
			}
		}
	}

	val steps by style {
		listStyle(ListStyle.None)
		margin(0.px)
		padding(0.px)

		"li" {
			borderTop(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
			display(DisplayStyle.Grid)
			gap(1.cssRem)
			gridTemplateColumns("2.4rem minmax(0, 1fr)")
			padding(1.cssRem, 0.px)
			revealOnScroll()
		}

		"b" {
			color(Color.white)
			display(DisplayStyle.Block)
			marginBottom(.2.cssRem)
		}

		"p" {
			color(Color(AppStyle.TEXT_MUTED_COLOR))
			margin(0.px)
		}
	}

	val stepNumber by style {
		color(Color(AppStyle.VIOLET_COLOR))
		fontSize(.9.cssRem)
	}

	val shots by style {
		display(DisplayStyle.Grid)
		gap(1.2.cssRem)
		gridTemplateColumns {
			repeat(GridEntry.Repeat.Auto.Type.AutoFit) {
				minmax(14.cssRem, 1.fr)
			}
		}
	}

	val shot by style {
		margin(0.px)
		minWidth(0.px)
		revealOnScroll()

		"p" {
			color(Color(AppStyle.TEXT_MUTED_COLOR))
			fontSize(.9.cssRem)
			margin(.7.cssRem, 0.px, 0.px)
		}
	}

	val lightboxIn by keyframes {
		from {
			opacity(0)
			property("scale", ".94")
		}
	}

	/** Thumbnail button opening its [lightbox], the expand icon only shows up on hover or keyboard focus. */
	val shotButton by style {
		backgroundColor(Color.transparent)
		cursor(Cursor.ZoomIn)
		display(DisplayStyle.Block)
		padding(0.px)
		position(Position.Relative)
		width(100.percent)

		"img" {
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_STRONG_COLOR))
			borderRadius(.6.cssRem)
			boxSizing(BoxSizing.BorderBox)
			display(DisplayStyle.Block)
			objectFit(ObjectFit.Cover)
			property("aspect-ratio", "16 / 10")
			property("object-position", "top left")
			width(100.percent)

			transitions {
				properties("border-color") {
					duration(.25.s)
				}
			}
		}

		"svg" {
			backgroundColor(Color(tint(AppStyle.CONTENT_BACKGROUND_COLOR, 80)))
			borderRadius(.4.cssRem)
			color(Color.white)
			fontSize(.85.cssRem)
			opacity(0)
			padding(.5.cssRem)
			position(Position.Absolute)
			property("right", ".7rem")
			property("top", ".7rem")

			transitions {
				properties("opacity") {
					duration(.25.s)
				}
			}
		}

		group(desc(hover(self), "img"), desc(self + focusVisible, "img")) style {
			borderColor(Color(tint(AppStyle.VIOLET_COLOR, 70)))
		}

		group(desc(hover(self), "svg"), desc(self + focusVisible, "svg")) style {
			opacity(1)
		}
	}

	/** Modal `dialog` opened through invoker commands, closed by Escape or a click anywhere thanks to `closedby="any"`. */
	val lightbox by style {
		backgroundColor(Color.transparent)
		borderStyle(LineStyle.None)
		property("animation", "${lightboxIn.name} .25s cubic-bezier(.2, .8, .2, 1)")
		maxHeight(100.vh)
		maxWidth(100.vw)
		overflow(Overflow.Visible)
		padding(0.px)

		self + selector("::backdrop") style {
			backgroundColor(Color(tint(AppStyle.CONTENT_BACKGROUND_COLOR, 85)))
			property("backdrop-filter", "blur(6px)")
		}

		"button" {
			backgroundColor(Color.transparent)
			cursor(Cursor.ZoomOut)
			display(DisplayStyle.Block)
			padding(0.px)
		}

		"img" {
			border(1.px, LineStyle.Solid, Color(AppStyle.BORDER_STRONG_COLOR))
			borderRadius(.8.cssRem)
			boxShadow("0 30px 90px -20px ${tint(AppStyle.VIOLET_COLOR, 45)}")
			display(DisplayStyle.Block)
			maxHeight(90.vh)
			maxWidth(94.vw)
		}
	}
}
