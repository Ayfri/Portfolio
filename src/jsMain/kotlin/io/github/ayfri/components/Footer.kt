package io.github.ayfri.components

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.silk.components.icons.lucide.*
import io.github.ayfri.AppStyle
import io.github.ayfri.MAIL_TO
import io.github.ayfri.data.*
import io.github.ayfri.ifNotBlank
import js.uri.encodeURIComponent
import kotlinx.browser.window
import org.jetbrains.compose.web.attributes.*
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.css.JustifyContent
import org.jetbrains.compose.web.css.selectors.Nth
import org.jetbrains.compose.web.dom.*
import org.w3c.dom.HTMLFormElement
import org.w3c.dom.HTMLInputElement
import kotlin.js.Date

data class FooterSocial(val name: String, val icon: Icon, val url: String)

val footerSocials = listOf(
	FooterSocial("Discord", { DiscordIcon() }, DISCORD_LINK),
	FooterSocial("GitHub", { GitHubIcon() }, GITHUB_PROFILE),
	FooterSocial("LinkedIn", { LinkedInIcon() }, LINKEDIN_LINK),
	FooterSocial("Twitch", { TwitchIcon() }, TWITCH_LINK),
	FooterSocial("X", { XIcon() }, TWITTER_LINK),
)

data class FooterLink(val name: String, val url: String, val icon: Icon, val download: String? = null)

val footerResources = listOf(
	FooterLink("CV (English, PDF)", "/cv-en.pdf", { LucideFileDown() }, "CV Pierre Roy EN.pdf"),
	FooterLink("CV (French, PDF)", "/cv.pdf", { LucideFileDown() }, "CV Pierre Roy FR.pdf"),
	FooterLink("RSS feed of the articles", "/feed.xml", { LucideRss() }),
	FooterLink("Source code of this site", REPO_LINK, { LucideCode() }),
)

@Composable
fun FooterContactField(
	label: String,
	name: String,
	range: IntRange,
	autocomplete: String,
	placeholder: String,
	required: Boolean = false,
	textArea: Boolean = false,
) {
	Div {
		Label("contact-$name") {
			Text(label)
		}

		val attrs: AttrsScope<*>.() -> Unit = {
			classes(AppStyle.input)
			id("contact-$name")
			attr("name", name)
			if (required) attr("required", "")
			attr("minlength", range.first.toString())
			attr("maxlength", range.last.toString())
			attr("autocomplete", autocomplete)
			attr("placeholder", placeholder)
		}

		if (textArea) TextArea(attrs = attrs) else Input(InputType.Text, attrs)
	}
}

@Composable
fun FooterColumn(heading: String, icon: Icon, content: @Composable () -> Unit) {
	Div({
		classes(FooterStyle.footerColumn)
	}) {
		H3({
			classes(FooterStyle.footerHeading)
		}) {
			icon()
			Text(heading)
		}

		content()
	}
}

/** A real form, so the browser enforces `required` and the lengths before the submit handler builds the mail. */
@Composable
private fun ContactForm() {
	Form(attrs = {
		classes(FooterStyle.contactForm)
		onSubmit { event ->
			event.preventDefault()
			val form = event.target.unsafeCast<HTMLFormElement>()
			fun field(name: String) = form.elements.namedItem(name).unsafeCast<HTMLInputElement>().value.trim()

			val name = field("name")
			val subject = field("subject")
			val body = "${field("message")}${name.ifNotBlank { "\n\n$name" }}"
			window.location.href = "mailto:$MAIL_TO?subject=${encodeURIComponent(subject)}&body=${encodeURIComponent(body)}"
		}
	}) {
		Div({
			classes(FooterStyle.contactInputs)
		}) {
			FooterContactField(label = "Name", name = "name", range = 1..64, autocomplete = "name", placeholder = "Jane Doe")
			FooterContactField(
				label = "Subject", name = "subject", required = true, range = 5..96, autocomplete = "off",
				placeholder = "A project, a question, an opportunity",
			)
			FooterContactField(
				label = "Message", name = "message", textArea = true, required = true, range = 16..2000, autocomplete = "off",
				placeholder = "Tell me more about it",
			)
		}

		Button({
			classes(AppStyle.button, AppStyle.primaryButton, FooterStyle.sendButton)
			type(ButtonType.Submit)
		}) {
			LucideSend()
			Text("Send message")
		}
	}
}

@Composable
fun Footer() {
	Style(FooterStyle)

	Footer({
		classes(FooterStyle.footer)
	}) {
		Div({
			classes(FooterStyle.footerInner)
		}) {
			Div({
				classes(FooterStyle.contact)
			}) {
				IconHeading({ LucideMailOpen() }, "Contact me", FooterStyle.contactHeading)

				P({
					classes(FooterStyle.contactHint)
				}) {
					Text("The form opens your mail app with the message ready. You can also write to ")
					A("mailto:$MAIL_TO") { Text(MAIL_TO) }
					Text(" directly.")
				}

				ContactForm()
			}

			Div({
				classes(FooterStyle.columns)
			}) {
				FooterColumn("Elsewhere", { LucideAtSign() }) {
					Div({
						classes(FooterStyle.socialLinks)
					}) {
						footerSocials.forEach { footerSocial ->
							A(footerSocial.url, {
								classes(FooterStyle.socialIcon)
								target(ATarget.Blank)
								title(footerSocial.name)
								attr("aria-label", footerSocial.name)
							}) {
								footerSocial.icon()
							}
						}
					}

					A("https://buymeacoffee.com/ayfri", {
						classes(AppStyle.button, FooterStyle.coffeeLink)
						target(ATarget.Blank)
						title("Support me on Buy Me A Coffee")
					}) {
						LucideCoffee()
						Text("Buy me a coffee")
					}
				}

				FooterColumn("Resources", { LucideFolderOpen() }) {
					Ul({
						classes(FooterStyle.footerList)
					}) {
						footerResources.forEach { link ->
							Li {
								A(link.url, {
									link.download?.let {
										target(ATarget.Blank)
										attr("download", it)
									}
								}) {
									link.icon()
									Text(link.name)
								}
							}
						}
					}
				}
			}
		}

		Div({
			classes(FooterStyle.copyright)
		}) {
			P("© ${Date().getFullYear()} Pierre Roy")
			P {
				Text("Built with ")
				A("https://kotlinlang.org", { target(ATarget.Blank) }) { Text("Kotlin") }
				Text(" and ")
				A("https://kobweb.varabyte.com", { target(ATarget.Blank) }) { Text("Kobweb") }
			}
		}
	}
}

object FooterStyle : StyleSheet() {
	val footer by style {
		backgroundColor(Color(AppStyle.FOOTER_BACKGROUND))
		borderTop(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
		color(Color(AppStyle.TEXT_MUTED_COLOR))
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		marginTop(4.cssRem)
		width(100.percent)
	}

	val footerInner by style {
		boxSizing(BoxSizing.BorderBox)
		display(DisplayStyle.Grid)
		gap(4.cssRem)
		gridTemplateColumns("minmax(0, 1.4fr) minmax(0, 1fr)")
		margin(0.px, autoLength)
		maxWidth(1200.px)
		padding(4.cssRem, 2.cssRem, 3.cssRem)
		width(100.percent)

		media(mediaMaxWidth(AppStyle.mobileFirstBreak)) {
			self {
				gap(3.cssRem)
				gridTemplateColumns("minmax(0, 1fr)")
				padding(3.cssRem, 1.25.cssRem, 2.cssRem)
			}
		}
	}

	val contact by style {
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
	}

	val contactHeading by style {
		color(Color.white)
		fontSize(1.6.cssRem)
		margin(0.px)
	}

	val contactHint by style {
		fontSize(.95.cssRem)
		margin(.4.cssRem, 0.px, 1.5.cssRem)

		"a" {
			color(Color(AppStyle.LINK_COLOR))
		}
	}

	val contactForm by style {
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
	}

	val contactInputs by style {
		display(DisplayStyle.Grid)
		gap(.9.cssRem)
		gridTemplateColumns("1fr 1fr")

		child(self, nthChild(Nth.Functional(1, 3))) style {
			gridColumn("1 / -1")
		}

		child(self, universal) style {
			display(DisplayStyle.Flex)
			flexDirection(FlexDirection.Column)
			gap(.35.cssRem)
			minWidth(0.px)

			type("label") style {
				color(Color(AppStyle.TEXT_COLOR))
				fontSize(.9.cssRem)
				fontWeight(600)
			}

			/** Grows with its content from 130px up, instead of a fixed box with its own scrollbar. */
			type("textarea") style {
				property("field-sizing", "content")
				maxHeight(24.cssRem)
				minHeight(130.px)
				resize(Resize.Vertical)
			}
		}

		media(mediaMaxWidth(AppStyle.mobileThirdBreak)) {
			self {
				gridTemplateColumns("1fr")
			}
		}
	}

	val sendButton by style {
		alignSelf("flex-start")
		marginTop(1.2.cssRem)
	}

	val columns by style {
		property("align-content", "start")
		display(DisplayStyle.Grid)
		gap(2.cssRem)
		gridTemplateColumns("repeat(2, minmax(0, 1fr))")

		media(mediaMaxWidth(AppStyle.mobileThirdBreak)) {
			self {
				gridTemplateColumns("1fr")
			}
		}
	}

	val footerColumn by style {
		minWidth(0.px)
	}

	val footerHeading by style {
		alignItems(AlignItems.Center)
		color(Color.white)
		display(DisplayStyle.Flex)
		fontSize(.95.cssRem)
		fontWeight(700)
		gap(.5.cssRem)
		margin(0.px, 0.px, 1.cssRem)

		"svg" {
			color(Color(AppStyle.VIOLET_COLOR))
			fontSize(.8.em)
		}
	}

	val footerList by style {
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		gap(.55.cssRem)
		listStyle(ListStyle.None)
		margin(0.px)
		padding(0.px)

		"a" {
			alignItems(AlignItems.Center)
			color(Color(AppStyle.TEXT_MUTED_COLOR))
			display(DisplayStyle.LegacyInlineFlex)
			fontSize(.95.cssRem)
			gap(.55.cssRem)

			hover(self) style {
				color(Color.white)
			}
		}

		"a svg" {
			fontSize(.8.em)
			opacity(.7)
		}
	}

	val socialLinks by style {
		display(DisplayStyle.Flex)
		flexWrap(FlexWrap.Wrap)
		gap(.7.cssRem)
	}

	val socialIcon by style {
		color(Color(AppStyle.TEXT_MUTED_COLOR))
		fontSize(1.4.cssRem)

		hover(self) style {
			color(Color.white)
		}
	}

	val coffeeLink by style {
		fontSize(.9.cssRem)
		marginTop(1.4.cssRem)

		"svg" {
			color(Color("#FFDD11"))
		}
	}

	val copyright by style {
		borderTop(1.px, LineStyle.Solid, Color(AppStyle.BORDER_COLOR))
		boxSizing(BoxSizing.BorderBox)
		display(DisplayStyle.Flex)
		flexWrap(FlexWrap.Wrap)
		fontSize(.85.cssRem)
		gap(1.cssRem)
		justifyContent(JustifyContent.SpaceBetween)
		margin(0.px, autoLength)
		maxWidth(1200.px)
		padding(1.2.cssRem, 2.cssRem)
		width(100.percent)

		"p" {
			margin(0.px)
		}

		"a" {
			color(Color(AppStyle.TEXT_COLOR))

			hover(self) style {
				color(Color(AppStyle.LINK_COLOR))
			}
		}

		media(mediaMaxWidth(AppStyle.mobileFirstBreak)) {
			self {
				padding(1.2.cssRem, 1.25.cssRem)
			}
		}
	}
}
