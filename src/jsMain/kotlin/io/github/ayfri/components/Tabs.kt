package io.github.ayfri.components

import androidx.compose.runtime.Composable
import androidx.compose.web.events.SyntheticMouseEvent
import com.varabyte.kobweb.navigation.Anchor
import kotlinx.browser.window
import org.jetbrains.compose.web.dom.Text

data class Tab(val name: String, val link: String)

val tabs = listOf(
	Tab("Home", "/"),
	Tab("About Me", "/about-me/"),
	Tab("My Skills", "/skills/"),
	Tab("My Projects", "/projects/"),
	Tab("Experiences", "/experiences/"),
	Tab("Portfolio", "/portfolio/"),
	Tab("Articles", "/articles/"),
)

@Composable
fun Tab(tab: Tab, onClick: (SyntheticMouseEvent) -> Unit) {
	Anchor(tab.link, {
		/** A section owns its sub-pages, so an article keeps Articles active and a project page My Projects. */
		val path = window.location.pathname
		if (path == tab.link || tab.link != "/" && path.startsWith(tab.link)) classes("active")

		onClick(onClick)
	}) {
		Text(tab.name)
	}
}
