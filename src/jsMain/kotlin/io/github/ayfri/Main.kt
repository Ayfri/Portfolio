package io.github.ayfri

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.core.App
import com.varabyte.kobweb.core.KobwebApp
import com.varabyte.kobweb.core.init.InitKobweb
import com.varabyte.kobweb.core.init.InitKobwebContext
import io.github.ayfri.components.keepPrerenderedHtml
import io.github.ayfri.components.listenToStaticHtml
import io.github.ayfri.pages.NotFoundPage

const val MAIL_TO = "pierre@ayfri.com"

@App
@Composable
fun AppEntry(content: @Composable () -> Unit) = KobwebApp { content() }

@InitKobweb
fun initKobweb(context: InitKobwebContext) {
	keepPrerenderedHtml()
	listenToStaticHtml()
	context.router.setErrorPage {
		NotFoundPage()
	}
	enableViewTransitions(context.router)
}
