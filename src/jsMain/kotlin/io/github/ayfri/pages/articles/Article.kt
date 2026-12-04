package io.github.ayfri.pages.articles

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.core.Page
import com.varabyte.kobweb.core.rememberPageContext
import io.github.ayfri.articlesEntries
import io.github.ayfri.layouts.ArticleLayout
import io.github.ayfri.pages.NotFoundPage

/** Every article, whose entry and body the `generateArticles` task writes from the Markdown files. */
@Page("{slug}")
@Composable
fun ArticlePage() {
	val path = "/articles/${rememberPageContext().route.params["slug"]}/"
	val entry = articlesEntries.find { it.path == path }

	if (entry == null) NotFoundPage() else ArticleLayout(entry)
}
