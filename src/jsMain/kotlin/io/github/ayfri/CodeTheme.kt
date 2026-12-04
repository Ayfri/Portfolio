package io.github.ayfri

import com.varabyte.kobweb.compose.css.*
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.css.selectors.CSSSelector

object CodeTheme : StyleSheet() {
	val textColor = Color.white
	val classColor = Color("#ffcb6b")
	val commentColor = Color("#757575")
	val functionColor = Color("#82aaff")
	val keywordColor = Color("#c792ea")
	val propertyColor = Color("#b2ccd6")
	val punctuationColor = Color("#89ddff")
	val stringColor = Color("#c3e88d")
	val symbolColor = Color("#467cda")
	val tagColor = Color("#f07178")
	val valueColor = Color("#f78c6c")

	fun scope(vararg names: String): CSSSelector {
		val initial = className("token")
		val subClasses = names.map { initial + className(it) }
		return group(*subClasses.toTypedArray())
	}

	init {
		val toolbarSelector = child(type("div") + className("code-toolbar"), className("toolbar"))
		toolbarSelector style {
			display(DisplayStyle.Flex)
			gap(0.5.cssRem)
			alignItems(AlignItems.Center)

			fun buttonType(type: String) = child(toolbarSelector, child(className("toolbar-item"), type(type)))
			group(buttonType("button"), buttonType("a"), buttonType("span")) style {
				backgroundColor(Color("#333339"))
				cursor(Cursor.Default)
				padding(0.5.cssRem, 1.cssRem)
			}

			buttonType("button") style {
				cursor(Cursor.Pointer)
			}
		}

		desc(className("line-numbers"), className("line-numbers-rows")) style {
			left((-2.75).cssRem)
			width(1.75.cssRem)
		}

		child(type("pre") + attrContains("class", "language-"), type("code") + attrContains("class", "language-")) style {
			color(textColor)
			textShadow(TextShadow.of(color = Color.transparent, offsetX = 0.px, offsetY = 0.px, blurRadius = 0.px))
		}

		scope("comment", "doctype") style {
			color(commentColor)
		}

		scope("number", "boolean", "constant", "entity", "parameter", "uuid") style {
			color(valueColor)
		}

		scope("string", "char", "regex", "attr-value") style {
			color(stringColor)
		}

		scope("keyword", "annotation.builtin", "property", "attr-name") style {
			color(keywordColor)
		}

		scope("keyword", "boolean") style {
			fontStyle(FontStyle.Italic)
		}

		scope("symbol") style {
			color(symbolColor)
		}

		scope("punctuation", "operator") style {
			backgroundColor(Color.transparent)
			color(punctuationColor)
		}

		scope("interpolation-punctuation") style {
			color(classColor)
		}

		scope("function") style {
			color(functionColor)
		}

		scope("class-name", "builtin") style {
			color(classColor)
		}

		scope("tag") style {
			color(tagColor)
		}

		/** The command is already a keyword, so its arguments and the NBT keys take the tag red, as on the Kore website, to stay apart from it. */
		desc(className("language-mcfunction"), scope("property")) style {
			color(tagColor)
		}

		/** Inline event handlers (`onload="..."`) are JavaScript inside an attribute value, plain identifiers stay text-coloured. */
		scope("value") style {
			color(textColor)
		}

		litheTokens()
	}

	/** The token classes of `LitheHighlighter.kt`, colored like the Lithe website, whose scheme is the Material Darker of the Prism tokens above. */
	private fun litheTokens() {
		fun tokens(vararg names: String) = group(*names.map { className("t-$it") }.toTypedArray())

		tokens("k", "b", "a") style {
			color(keywordColor)
			fontStyle(FontStyle.Italic)
		}
		tokens("m") style { color(keywordColor) }
		tokens("s") style { color(stringColor) }
		tokens("e", "o", "p") style { color(punctuationColor) }
		tokens("c") style {
			color(commentColor)
			fontStyle(FontStyle.Italic)
		}
		tokens("n", "g") style { color(valueColor) }
		tokens("i") style {
			color(valueColor)
			fontWeight(700)
		}
		tokens("t", "r") style { color(tagColor) }
		tokens("f") style { color(functionColor) }
		tokens("l") style {
			color(functionColor)
			fontStyle(FontStyle.Italic)
		}
		tokens("y") style { color(classColor) }
		tokens("h") style {
			color(classColor)
			fontStyle(FontStyle.Italic)
		}
		tokens("v") style { color(propertyColor) }
		tokens("x") style {
			color(textColor)
			fontStyle(FontStyle.Italic)
		}
		/** An inline block spans the whole line box, so the guides of consecutive lines join into one rule. */
		tokens("u") style {
			display(DisplayStyle.InlineBlock)
			property("box-shadow", "inset 1px 0 rgb(255 255 255 / 0.09)")
		}
		/** A name of the Lithe API links to its documentation, underlined only on hover so the code keeps its look. */
		type("a") + className("t-doc") style {
			property("color", "inherit")
			textDecoration("none")
		}
		type("a") + className("t-doc") + hover style {
			property("text-decoration", "underline dotted")
			property("text-underline-offset", "3px")
		}
	}
}
