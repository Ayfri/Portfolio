package io.github.ayfri.pages.projects

import androidx.compose.runtime.*
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.core.Page
import com.varabyte.kobweb.core.rememberPageContext
import com.varabyte.kobweb.silk.components.icons.lucide.*
import io.github.ayfri.AppStyle
import io.github.ayfri.components.ChipGroup
import io.github.ayfri.components.FiltersStyle
import io.github.ayfri.components.IconHeading
import io.github.ayfri.components.IconLabel
import io.github.ayfri.components.SearchField
import io.github.ayfri.components.countedByFrequency
import io.github.ayfri.data.DataStyle
import io.github.ayfri.data.GITHUB_PROFILE
import io.github.ayfri.data.GitHubRepository
import io.github.ayfri.data.ProjectCard
import io.github.ayfri.data.portfolioData
import io.github.ayfri.jsonld.PageType
import io.github.ayfri.jsonld.projectsListNode
import io.github.ayfri.layouts.PageLayout
import kotlinx.browser.window
import org.jetbrains.compose.web.attributes.selected
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.dom.*
import org.w3c.dom.url.URLSearchParams

/** Dates are ISO 8601 strings, so comparing them as text orders them chronologically. */
private enum class ProjectSort(val label: String, val comparator: Comparator<GitHubRepository>) {
	Stars("Stars", compareByDescending(GitHubRepository::stargazersCount)),
	Name("Name", compareBy(String.CASE_INSENSITIVE_ORDER, GitHubRepository::name)),
	CreationDate("Creation Date", compareByDescending(GitHubRepository::createdAt)),
	LastUpdated("Last Updated", compareByDescending(GitHubRepository::updatedAt)),
	Commits("Commits", compareByDescending(GitHubRepository::commitsCount)),
}

@Page
@Composable
fun Projects() {
	val portfolio = portfolioData
	val allRepos = remember(portfolio) {
		portfolio.repos.sortedWith(
			compareByDescending(GitHubRepository::stargazersCount)
				.thenBy(String.CASE_INSENSITIVE_ORDER, GitHubRepository::fullName)
		)
	}

	PageLayout(
		"Projects",
		description = "Open-source projects by Pierre Roy (Ayfri) on GitHub: Kotlin libraries, Minecraft tools, web apps, and more, searchable by language and tag.",
		schemaType = PageType.CollectionPage,
		jsonLD = arrayOf(projectsListNode(allRepos)),
	) {
		Style(ProjectsStyle)
		Style(DataStyle)

		rememberPageContext()
		val searchParams = URLSearchParams(window.location.search)

		val allTags = remember(allRepos) { allRepos.flatMap { it.topics.toList() }.countedByFrequency() }
		val allLanguages = remember(allRepos) { allRepos.mapNotNull { it.language }.countedByFrequency() }
		val allUsers = remember(allRepos) { allRepos.map { it.owner.login }.countedByFrequency() }

		var searchQuery by remember { mutableStateOf("") }
		var tagFilter by remember { mutableStateOf(searchParams.get("tag") ?: "") }
		var selectedLanguage by remember { mutableStateOf("") }
		var selectedUser by remember { mutableStateOf(searchParams.get("user") ?: "") }

		var sort by remember { mutableStateOf(ProjectSort.Stars) }

		val filteredRepos = remember(allRepos, searchQuery, tagFilter, selectedLanguage, selectedUser, sort) {
			allRepos.filter { repo ->
				(searchQuery.isEmpty() || repo.name.contains(searchQuery, true) || repo.description?.contains(searchQuery, true) == true) &&
					(tagFilter.isEmpty() || tagFilter in repo.topics) &&
					(selectedLanguage.isEmpty() || repo.language == selectedLanguage) &&
					(selectedUser.isEmpty() || repo.owner.login == selectedUser)
			}.sortedWith(sort.comparator.then(compareBy(String.CASE_INSENSITIVE_ORDER, GitHubRepository::fullName)))
		}

		/** The first run only normalizes the landing URL, so it replaces the history entry instead of needing a second Back press. */
		val isFirstRun = remember { booleanArrayOf(true) }
		LaunchedEffect(tagFilter, selectedUser) {
			val query = listOf("tag" to tagFilter, "user" to selectedUser)
				.filter { it.second.isNotEmpty() }
				.joinToString("&") { (key, value) -> "$key=$value" }
			val url = window.location.pathname + if (query.isEmpty()) "" else "?$query"
			if (isFirstRun[0]) window.history.replaceState(null, "", url) else window.history.pushState(null, "", url)
			isFirstRun[0] = false
		}

		Div({
			classes(AppStyle.sections)
		}) {
			H1({
				classes(AppStyle.title)
			}) {
				Text("Projects")
			}

			P({
				classes(ProjectsStyle.intro)
			}) {
				Text(
					"My open-source projects and the ones I contributed to, read from GitHub every week. " +
						"${allRepos.size} of the ${portfolio.stats.repositories} repositories are listed here, those with more than one star or with " +
						"activity in the last three years. The others are on "
				)
				A(GITHUB_PROFILE) { Text("my GitHub profile") }
				Text(".")
			}

			Div({
				classes(AppStyle.card, ProjectsStyle.filters)
			}) {
				Div({
					classes(ProjectsStyle.searchRow)
				}) {
					SearchField(searchQuery, "Search projects") { searchQuery = it }

					Select({
						classes(AppStyle.input)
						attr("aria-label", "Language")
						onChange { selectedLanguage = it.target.value }
					}) {
						Option("") { Text("All languages") }

						allLanguages.forEach { (language, count) ->
							Option(language, {
								if (language == selectedLanguage) selected()
							}) {
								Text("$language ($count)")
							}
						}
					}

					Select({
						classes(AppStyle.input)
						attr("aria-label", "Owner")
						onChange { selectedUser = it.target.value }
					}) {
						Option("") { Text("All owners") }

						allUsers.forEach { (user, count) ->
							Option(user, {
								if (user == selectedUser) selected()
							}) {
								Text("$user ($count)")
							}
						}
					}

					Select({
						classes(AppStyle.input)
						attr("aria-label", "Sort by")
						onChange { event -> sort = ProjectSort.entries.first { it.name == event.target.value } }
					}) {
						ProjectSort.entries.forEach { option ->
							Option(option.name, {
								if (option == sort) selected()
							}) {
								Text("Sort: ${option.label}")
							}
						}
					}
				}

				ChipGroup("Tags", { LucideTags() }, allTags.take(16), tagFilter) { tagFilter = it }
			}

			P({
				classes(FiltersStyle.label, ProjectsStyle.resultsCount)
			}) {
				IconLabel("Showing ${filteredRepos.size} of ${allRepos.size} projects") { LucideFunnel() }
			}

			Section({
				classes(ProjectsStyle.projectsList)
			}) {
				if (filteredRepos.isEmpty()) Div({
					classes(ProjectsStyle.noResults)
				}) {
					IconHeading({ LucideSearch() }, "No project matches these filters")

					Button({
						classes(AppStyle.button)
						onClick {
							searchQuery = ""
							tagFilter = ""
							selectedLanguage = ""
							selectedUser = ""
						}
					}) {
						LucideRotateCcw()
						Text("Reset all filters")
					}
				} else filteredRepos.forEach { ProjectCard(it) }
			}
		}
	}
}

object ProjectsStyle : StyleSheet() {
	val intro by style {
		color(Color(AppStyle.TEXT_MUTED_COLOR))
		fontSize(1.1.cssRem)
		margin(0.px, 0.px, 1.4.cssRem)
		maxWidth(44.cssRem)

		"a" {
			color(Color(AppStyle.LINK_COLOR))
		}
	}

	/** Two short rows, the controls then the tags, so the project cards start in the first screen. */
	val filters by style {
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		gap(.75.cssRem)
		padding(.9.cssRem, 1.cssRem)

		desc(self, className(FiltersStyle.chipGroup)) style {
			alignItems(AlignItems.Center)
			flexDirection(FlexDirection.Row)
			gap(.75.cssRem)
			minWidth(0.px)
		}

		desc(self, className(FiltersStyle.label)) style {
			whiteSpace(WhiteSpace.NoWrap)
		}

		/** One scrolling line instead of wrapped rows, faded at the right edge to show that more tags follow. */
		desc(self, className(FiltersStyle.chips)) style {
			flexWrap(FlexWrap.Nowrap)
			minWidth(0.px)
			paddingBottom(2.px)
			property("mask-image", "linear-gradient(to right, black calc(100% - 2.5rem), transparent)")
			property("overflow-x", "auto")
			property("scrollbar-width", "none")
		}

		desc(desc(self, className(FiltersStyle.chips)), type("button")) style {
			flexShrink(0)
		}
	}

	val searchRow by style {
		display(DisplayStyle.Flex)
		flexWrap(FlexWrap.Wrap)
		gap(.6.cssRem)

		"select" {
			flex("0 1 auto")
		}
	}

	val resultsCount by style {
		margin(.75.cssRem, 0.px)
		textAlign(TextAlign.Right)
	}

	val noResults by style {
		alignItems(AlignItems.Center)
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		gap(1.cssRem)
		gridColumn(1, -1)
		padding(3.cssRem)

		"h2" {
			fontSize(1.3.cssRem)
			margin(0.px)
		}
	}

	val projectsList by style {
		display(DisplayStyle.Grid)
		gridTemplateColumns {
			repeat(GridEntry.Repeat.Auto.Type.AutoFill) {
				minmax(25.cssRem, 1.fr)
			}
		}
		gap(1.5.cssRem)

		media(mediaMaxWidth(AppStyle.mobileFirstBreak)) {
			self {
				display(DisplayStyle.Flex)
				flexDirection(FlexDirection.Column)
			}
		}
	}
}
