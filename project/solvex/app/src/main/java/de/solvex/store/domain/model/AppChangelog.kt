package de.solvex.store.domain.model

private val changelogEntryBoundary = Regex("""\r?\n(?=[ \t]*\d{2}\.\d{2}\.\d{4}[ \t]+·[ \t]+)""")
private val watchChangelogEntry = Regex("""^\d{2}\.\d{2}\.\d{4}[ \t]+·[ \t]+Watch-Version\b""", RegexOption.IGNORE_CASE)

/**
 * Änderungen führt allein die Handy-App; Uhr-APKs tragen keinen Changelog.
 * Ältere Einträge mit „Watch-Version“ aus früheren Uploads werden ausgeblendet.
 */
fun AppModel.phoneChangelog(): String =
    changelogEntryBoundary.split(changelog.trim())
        .map { it.trim() }
        .filter { it.isNotEmpty() && !watchChangelogEntry.containsMatchIn(it) }
        .joinToString("\n\n")
