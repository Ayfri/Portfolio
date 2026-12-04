package io.github.ayfri

import com.varabyte.kobweb.navigation.Router
import js.promise.Promise
import js.void.Void
import web.dom.Element
import web.dom.document
import web.performance.performance
import web.window.window
import web.events.AddEventListenerOptions
import web.events.addEventHandler
import web.html.HTMLAnchorElement
import web.html.HTMLElement
import web.location.location
import web.mouse.MAIN
import web.mouse.MouseButton
import web.mutation.MutationObserver
import web.mutation.MutationObserverInit
import web.pointer.CLICK
import web.pointer.PointerEvent
import web.timers.setTimeout
import kotlin.time.Duration.Companion.milliseconds

/** Upper bound for the new page to reach the DOM, in case the route changes nothing. */
private val RENDER_TIMEOUT = 120.milliseconds

/** The writable `window.requestAnimationFrame`, which the wrappers only expose as a function. */
private external interface FrameScheduler {
	var requestAnimationFrame: (callback: (Double) -> Unit) -> Int
}

/**
 * Attribute naming an element only when a transition needs it, see [enableViewTransitions]. An element that also names itself inline, like the
 * cover of an article page, gives its name to the matching element of the next page.
 */
const val TRANSITION_NAME_ATTRIBUTE = "data-transition-name"

private fun Element.nameTransition() = (this as HTMLElement).style.setProperty("view-transition-name", getAttribute(TRANSITION_NAME_ATTRIBUTE)!!)

/**
 * Routes same-origin link clicks through `document.startViewTransition`, so pages cross-fade and elements sharing a
 * `view-transition-name` (header, page title, active tab, article cover and title) morph into each other.
 *
 * Kobweb has no hook around its DOM swap, so a route interceptor would snapshot the page after it already changed. The
 * click is caught in the capture phase instead, before Kobweb's anchor handler. While the update callback runs the
 * browser suppresses rendering, which also pauses `requestAnimationFrame`, the clock Compose recomposes on, so it is
 * swapped for a timeout shim, and the new page is snapshotted as soon as Compose writes it into the DOM, which a
 * `MutationObserver` reports, instead of after a fixed wait.
 *
 * Elements inside the clicked link carrying [TRANSITION_NAME_ATTRIBUTE] get it as their `view-transition-name` just before the old page is
 * captured: a list of article cards names the clicked card alone instead of every card, each one costing a snapshot. Going back, the names
 * the old page shows are given to the matching elements of the new one, so an article's cover and title return into their card.
 */
fun enableViewTransitions(router: Router) {
	/** Without the API the clicks keep Kobweb's own navigation, since the handler below cancels them. */
	if (!js("'startViewTransition' in document").unsafeCast<Boolean>()) return

	document.addEventHandler(PointerEvent.CLICK, AddEventListenerOptions(capture = true)) { click ->
		if (click.defaultPrevented || click.button != MouseButton.MAIN || click.metaKey || click.ctrlKey || click.shiftKey || click.altKey) return@addEventHandler

		val anchor = (click.target as? Element)?.closest("a[href]") as? HTMLAnchorElement ?: return@addEventHandler
		val samePage = anchor.pathname == location.pathname
		if (anchor.hasAttribute("target") || anchor.hasAttribute("download") || anchor.origin != location.origin || samePage) return@addEventHandler

		click.preventDefault()
		click.stopImmediatePropagation()

		anchor.querySelectorAll("[$TRANSITION_NAME_ATTRIBUTE]").forEach { element -> element.nameTransition() }
		/** The names the old page shows, such as the cover of the article being left, which its card on the next page takes back. */
		val leaving = buildList {
			document.querySelectorAll("[$TRANSITION_NAME_ATTRIBUTE][style*='view-transition-name']").forEach { add(it.getAttribute(TRANSITION_NAME_ATTRIBUTE)!!) }
		}

		document.startViewTransition {
			val frames = window.unsafeCast<FrameScheduler>()
			val requestAnimationFrame = frames.requestAnimationFrame
			frames.requestAnimationFrame = { callback -> setTimeout(0.milliseconds) { callback(performance.now()) }.unsafeCast<Int>() }

			Promise<Void> { resolve, _ ->
				var done = false
				lateinit var observer: MutationObserver
				val finish = {
					if (!done) {
						done = true
						observer.disconnect()
						frames.requestAnimationFrame = requestAnimationFrame
						/** A card below the fold stays unnamed, the cover would fly off-screen to reach it. */
						leaving.forEach { name ->
							val target = document.querySelector("[$TRANSITION_NAME_ATTRIBUTE='$name']")
							if (target != null && target.getBoundingClientRect().top < window.innerHeight) target.nameTransition()
						}
						resolve(null)
					}
				}
				observer = MutationObserver { _, _ -> finish() }
				observer.observe(document.body, MutationObserverInit(childList = true, subtree = true))
				setTimeout(RENDER_TIMEOUT) { finish() }
				router.navigateTo(anchor.pathname + anchor.search + anchor.hash)
			}
		}
	}
}
