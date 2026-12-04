package io.github.ayfri.pages

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.core.Page
import io.github.ayfri.AppStyle
import io.github.ayfri.components.*
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.dom.*

private const val INK = AppStyle.CONTENT_BACKGROUND_COLOR
private const val GLASS = AppStyle.CARD_BACKGROUND
private const val SUIT = AppStyle.TEXT_COLOR
private const val SHADE = AppStyle.TEXT_MUTED_COLOR
private const val VIOLET = AppStyle.VIOLET_COLOR
private const val CYAN = AppStyle.ACCENT_COLOR
private const val ORCHID = AppStyle.ACCENT_SECONDARY_COLOR

/** The export writes this page as `404.html`, which Cloudflare Pages serves with a real 404 status. */
@Page("/404")
@Composable
fun NotFound404Page() = NotFoundPage()

@Composable
fun NotFoundPage() {
	Style(AppStyle)
	Style(NotFoundStyle)

	setPageHead("404 - Page Not Found", "This page doesn't exist, or it moved.", canonical = null, robots = "noindex, nofollow")

	Header()

	Main({
		id("main")
	}) {
		Div({ classes(NotFoundStyle.page) }) {
			Div({
				classes(NotFoundStyle.art)
				ref {
					it.innerHTML = illustration()
					onDispose {}
				}
			})
			H1({
				classes(AppStyle.title)
				style { margin(0.px) }
			}) {
				Text("Houston, we have a 404")
			}
			P("This page floated off into the void. The cat tried to plug it back in, then got distracted.")
			Div({ classes(NotFoundStyle.actions) }) {
				A("/", "Back to the home page", AppStyle.button, AppStyle.primaryButton)
				A("/articles/", "Read the articles", AppStyle.button)
			}
		}
	}

	Footer()
}

/**
 * A cat in a space suit under a "404" drawn as constellations, eyeing a network cable whose plug floats loose while the lost page drifts away.
 * Inline rather than an image so the cat, the page and the plug can animate on their own, and so the colors come from the palette. The `swing`
 * origin is the cable's socket on the backpack, in viewBox units.
 */
private fun illustration() = """
<svg viewBox="0 0 400 340" role="img" aria-labelledby="not-found-art">
<title id="not-found-art">An astronaut cat floating under a constellation that spells 404, staring at a network cable whose plug came loose, while a page drifts away.</title>
<defs><clipPath id="not-found-suit"><rect x="178" y="220" width="74" height="76" rx="26"/></clipPath></defs>
<g stroke="$VIOLET" stroke-opacity=".5" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none">
<path d="M106 10 66 67 106 66 130 65M106 10V92"/>
<path d="M200 10 223 21 232 51 223 81 200 92 177 81 168 51 177 21Z"/>
<path d="M310 10 270 67 310 66 334 65M310 10V92"/>
</g>
<g fill="$CYAN" fill-opacity=".14">
<circle cx="106" cy="66" r="10"/><circle cx="232" cy="51" r="10"/><circle cx="310" cy="66" r="10"/>
</g>
<g fill="$SUIT">
<circle cx="106" cy="10" r="3.5"/><circle cx="66" cy="67" r="3.5"/><circle cx="130" cy="65" r="3"/><circle cx="106" cy="92" r="3"/>
<circle cx="200" cy="10" r="3.5"/><circle cx="223" cy="21" r="2.5"/><circle cx="223" cy="81" r="2.5"/><circle cx="177" cy="81" r="3"/><circle cx="177" cy="21" r="2.5"/><circle cx="168" cy="51" r="3.5"/>
<circle cx="310" cy="10" r="3.5"/><circle cx="270" cy="67" r="3.5"/><circle cx="334" cy="65" r="3"/><circle cx="310" cy="92" r="3"/>
</g>
<g fill="$CYAN">
<circle cx="106" cy="66" r="5"/><circle cx="232" cy="51" r="5"/><circle cx="200" cy="92" r="3"/><circle cx="310" cy="66" r="5"/>
</g>
<g fill="$SHADE" fill-opacity=".7">
<circle cx="34" cy="44" r="1.8"/><circle cx="370" cy="30" r="1.8"/><circle cx="378" cy="128" r="1.5"/><circle cx="24" cy="168" r="1.5"/><circle cx="366" cy="226" r="1.8"/><circle cx="148" cy="120" r="1.2"/><circle cx="262" cy="118" r="1.2"/>
</g>
<path fill="$CYAN" d="M362 70l2.4 5.6 5.6 2.4-5.6 2.4-2.4 5.6-2.4-5.6-5.6-2.4 5.6-2.4z"/>
<path fill="$ORCHID" d="M44 100l2 4.6 4.6 2-4.6 2-2 4.6-2-4.6-4.6-2 4.6-2z"/>
<g class="${NotFoundStyle.drift}" style="animation-delay:-3s">
<g transform="translate(58 270) rotate(-16)">
<path d="M30-8H38M33 4H42M30 16H36" stroke="$SHADE" stroke-opacity=".45" stroke-width="2.5" stroke-linecap="round"/>
<path d="M-22-24q0-4 4-4H10l12 12V24q0 4-4 4h-36q-4 0-4-4Z" fill="$SUIT"/>
<path d="M10-28V-20q0 4 4 4H22Z" fill="$SHADE"/>
<path d="M-14-14H2M-14-5H14M-14 4H14M-14 13H6" stroke="$SHADE" stroke-width="3" stroke-linecap="round"/>
</g>
</g>
<g class="${NotFoundStyle.drift}">
<path d="M248 294C292 314 314 276 344 292" fill="none" stroke="$VIOLET" stroke-width="14" stroke-linecap="round"/>
<rect x="166" y="230" width="98" height="62" rx="14" fill="$SHADE"/>
<rect x="160" y="261" width="10" height="14" rx="3" fill="$INK"/>
<g class="${NotFoundStyle.swing}">
<path d="M164 268C140 276 122 258 116 238" fill="none" stroke="$CYAN" stroke-width="4" stroke-linecap="round"/>
<g transform="translate(116 238) rotate(-24)">
<rect x="-6" y="-10" width="12" height="11" rx="2" fill="$SHADE"/>
<rect x="-10" y="-34" width="20" height="25" rx="3" fill="$CYAN"/>
<path d="M-6-30v-3M-2-30v-3M2-30v-3M6-30v-3" stroke="$INK" stroke-opacity=".6" stroke-width="2" stroke-linecap="round"/>
<path d="M0-44v-6M-10-41l-5-4M10-41l5-4" stroke="$ORCHID" stroke-width="3.5" stroke-linecap="round" fill="none"/>
</g>
</g>
<path d="M200 290 192 316M232 290 240 314" stroke="$SUIT" stroke-width="18" stroke-linecap="round"/>
<path d="M232 290 240 314" stroke="$SHADE" stroke-opacity=".35" stroke-width="18" stroke-linecap="round"/>
<path d="M187.3 300.3 204.7 305.7M227.5 304.8 244.5 299.2" stroke="$SHADE" stroke-width="4" stroke-linecap="round"/>
<rect x="177" y="312" width="28" height="15" rx="7.5" fill="$SHADE"/>
<rect x="228" y="310" width="28" height="15" rx="7.5" fill="$SHADE"/>
<path d="M246 250 276 269" stroke="$SUIT" stroke-width="18" stroke-linecap="round"/>
<path d="M246 250 276 269" stroke="$SHADE" stroke-opacity=".35" stroke-width="18" stroke-linecap="round"/>
<rect x="-4" y="-11" width="8" height="22" rx="4" fill="$SHADE" transform="translate(272 266.5) rotate(32.3)"/>
<circle cx="281" cy="272" r="10" fill="$VIOLET"/>
<rect x="178" y="220" width="74" height="76" rx="26" fill="$SUIT"/>
<ellipse cx="264" cy="262" rx="26" ry="56" fill="$SHADE" fill-opacity=".35" clip-path="url(#not-found-suit)"/>
<rect x="178" y="278" width="74" height="7" fill="$SHADE" clip-path="url(#not-found-suit)"/>
<path d="M215 232V246M215 272V278" stroke="$SHADE" stroke-width="2" stroke-linecap="round"/>
<circle cx="238" cy="237" r="5.5" fill="$VIOLET"/>
<path d="M238 234.2l.8 2 2 .8-2 .8-.8 2-.8-2-2-.8 2-.8z" fill="$SUIT"/>
<rect x="196" y="246" width="38" height="26" rx="7" fill="$INK"/>
<circle cx="206" cy="259" r="3" fill="$CYAN"/><circle cx="215" cy="259" r="3" fill="$VIOLET"/><circle cx="224" cy="259" r="3" fill="$ORCHID"/>
<path d="M186 252 148 222" stroke="$SUIT" stroke-width="18" stroke-linecap="round"/>
<rect x="-4" y="-11" width="8" height="22" rx="4" fill="$SHADE" transform="translate(151 224.5) rotate(38.3)"/>
<circle cx="141" cy="212" r="11" fill="$VIOLET"/>
<path d="M136 203.5v3.5M141 202.5v4M146 203.5v3.5" stroke="$INK" stroke-width="2" stroke-linecap="round"/>
<ellipse cx="215" cy="224" rx="31" ry="9" fill="$SHADE"/>
<circle cx="215" cy="172" r="54" fill="$GLASS"/>
<ellipse cx="215" cy="180" rx="40" ry="34" fill="$VIOLET"/>
<path d="M185 160 188 130 209 148ZM245 160 242 130 221 148Z" fill="$VIOLET"/>
<path d="M188.4 153.4 190 136.8 201 145.4ZM241.6 153.4 240 136.8 229 145.4Z" fill="$ORCHID" fill-opacity=".7"/>
<ellipse cx="200" cy="176" rx="8" ry="9" fill="$SUIT"/><ellipse cx="232" cy="176" rx="8" ry="9" fill="$SUIT"/>
<circle cx="197" cy="178" r="4.5" fill="$INK"/><circle cx="229" cy="178" r="4.5" fill="$INK"/>
<circle cx="198.6" cy="176.6" r="1.3" fill="$SUIT"/><circle cx="230.6" cy="176.6" r="1.3" fill="$SUIT"/>
<path d="M192.8 172A8 9 0 0 1 207.2 172ZM224.8 172A8 9 0 0 1 239.2 172Z" fill="$VIOLET"/>
<path d="M192.8 172H207.2M224.8 172H239.2" stroke="$INK" stroke-width="2" stroke-linecap="round"/>
<ellipse cx="193" cy="191" rx="5" ry="3" fill="$ORCHID" fill-opacity=".35"/><ellipse cx="239" cy="191" rx="5" ry="3" fill="$ORCHID" fill-opacity=".35"/>
<path d="M211 187h10l-5 6z" fill="$ORCHID"/>
<path d="M216 193q-5 6-11 2M216 193q5 6 11 2" fill="none" stroke="$INK" stroke-width="2" stroke-linecap="round"/>
<path d="M188 188 170 184M188 194 170 197M244 188 262 184M244 194 262 197" stroke="$SUIT" stroke-opacity=".7" stroke-width="1.5" stroke-linecap="round"/>
<circle cx="215" cy="172" r="49" fill="none" stroke="$CYAN" stroke-opacity=".12" stroke-width="6"/>
<path d="M173.7 157A44 44 0 0 1 189.8 136" fill="none" stroke="$SUIT" stroke-opacity=".55" stroke-width="4" stroke-linecap="round"/>
<circle cx="198" cy="131" r="2.5" fill="$SUIT" fill-opacity=".55"/>
<circle cx="215" cy="172" r="54" fill="none" stroke="$SUIT" stroke-width="4"/>
</g>
</svg>
"""

object NotFoundStyle : StyleSheet() {
	val bob by keyframes {
		to {
			property("translate", "0 -8px")
		}
	}

	val sway by keyframes {
		from {
			property("rotate", "-5deg")
		}

		to {
			property("rotate", "5deg")
		}
	}

	val page by style {
		alignItems(AlignItems.Center)
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		gap(1.cssRem)
		justifyContent(JustifyContent.Center)
		minHeight(60.vh)
		padding(2.cssRem, 1.cssRem)
		property("box-sizing", "border-box")
		property("text-align", "center")
	}

	/** Beats the global `svg` rule (a 1.15em icon box) by being a descendant selector. */
	val art by style {
		maxWidth(26.cssRem)
		width(100.percent)

		"svg" {
			display(DisplayStyle.Block)
			property("height", "auto")
			width(100.percent)
		}
	}

	val actions by style {
		display(DisplayStyle.Flex)
		flexWrap(FlexWrap.Wrap)
		gap(.75.cssRem)
		justifyContent(JustifyContent.Center)
		marginTop(.5.cssRem)
	}

	/** Both motions only run when the visitor hasn't asked for reduced motion. */
	val drift by style {
		media(CSSMediaQuery.MediaFeature("prefers-reduced-motion", StylePropertyValue("no-preference"))) {
			self {
				property("animation", "${bob.name} 6s ease-in-out infinite alternate")
			}
		}
	}

	val swing by style {
		property("transform-origin", "164px 268px")

		media(CSSMediaQuery.MediaFeature("prefers-reduced-motion", StylePropertyValue("no-preference"))) {
			self {
				property("animation", "${sway.name} 3.5s ease-in-out infinite alternate")
			}
		}
	}
}
