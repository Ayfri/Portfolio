package io.github.ayfri.data

import kotlinx.js.JsPlainObject

/** The `downloadData` task writes this shape: the fields declared here and nothing more, for the repositories that get a project page. */
@JsPlainObject
external interface GitHubData {
	val repos: Array<GitHubRepository>
	val stats: GitHubStats
}

/** Totals over every repository, the ones without a project page included. */
@JsPlainObject
external interface GitHubStats {
	val repositories: Int
	val stars: Int
}

@JsPlainObject
external interface GitHubRepository {
	val archived: Boolean
	val commitsCount: Int
	val contributorsCount: Int
	val createdAt: String
	val defaultBranch: String
	val description: String?
	val fork: Boolean
	val forksCount: Int
	val fullName: String
	val hasReadme: Boolean
	val homepage: String?
	val htmlUrl: String
	val isTemplate: Boolean
	val language: String?
	val name: String
	val openIssuesCount: Int
	val owner: PartialUser
	val pushedAt: String
	val size: Int
	val stargazersCount: Int
	val topics: Array<String>
	val updatedAt: String
	val visibility: String
	val watchersCount: Int
}

@JsPlainObject
external interface PartialUser {
	val avatarUrl: String
	val htmlUrl: String
	val login: String
}
