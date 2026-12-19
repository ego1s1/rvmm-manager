package com.sciencekadard.rvmm.data

import android.content.Context

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("rvmm_manager", Context.MODE_PRIVATE)

    fun get(): AppSettings = AppSettings(
        themeMode = prefs.getString(KEY_THEME, "system") ?: "system",
        notificationsEnabled = prefs.getBoolean(KEY_NOTIF, true),
        notifyNewRelease = prefs.getBoolean(KEY_NOTIF_RELEASE, true),
        notifyDownloads = prefs.getBoolean(KEY_NOTIF_DOWNLOADS, true),
        autoCheckHours = prefs.getInt(KEY_AUTO_CHECK, 6),
        onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false),
        autoUpdate = prefs.getBoolean(KEY_AUTO_UPDATE, false),
        microgHideIcon = prefs.getBoolean(KEY_MICROG_HIDE_ICON, false),
    )

    fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val updated = transform(get())
        prefs.edit()
            .putString(KEY_THEME, updated.themeMode)
            .putBoolean(KEY_NOTIF, updated.notificationsEnabled)
            .putBoolean(KEY_NOTIF_RELEASE, updated.notifyNewRelease)
            .putBoolean(KEY_NOTIF_DOWNLOADS, updated.notifyDownloads)
            .putInt(KEY_AUTO_CHECK, updated.autoCheckHours)
            .putBoolean(KEY_ONBOARDING_DONE, updated.onboardingDone)
            .putBoolean(KEY_AUTO_UPDATE, updated.autoUpdate)
            .putBoolean(KEY_MICROG_HIDE_ICON, updated.microgHideIcon)
            .apply()
        return updated
    }

    fun repos(): List<String> {
        val raw = prefs.getString(KEY_REPOS, null)
        val defaults = listOf(DEFAULT_REPO, NULLSTORE_REPO)
        if (raw.isNullOrBlank()) {
            setRepos(defaults)
            setDisabledRepos(setOf(NULLSTORE_REPO))
            prefs.edit()
                .putBoolean(KEY_NULLSTORE_MIGRATED, true)
                .putBoolean(KEY_OWN_REPO_REMOVED, true)
                .putBoolean(KEY_NULLSTORE_DEFAULT_OFF, true)
                .apply()
            return defaults
        }
        var saved = raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        var changed = false
        if (!prefs.getBoolean(KEY_NULLSTORE_MIGRATED, false)) {
            if (saved.none { it.equals(NULLSTORE_REPO, ignoreCase = true) }) {
                saved = saved + NULLSTORE_REPO
                changed = true
            }
            prefs.edit().putBoolean(KEY_NULLSTORE_MIGRATED, true).apply()
        }
        if (!prefs.getBoolean(KEY_OWN_REPO_REMOVED, false)) {
            saved = saved.filterNot { it.equals(OWN_REPO, ignoreCase = true) }
            if (saved.isEmpty()) saved = defaults
            changed = true
            if (prefs.getString(KEY_ACTIVE_REPO, null).equals(OWN_REPO, ignoreCase = true)) {
                prefs.edit().remove(KEY_ACTIVE_REPO).apply()
            }
            prefs.edit().putBoolean(KEY_OWN_REPO_REMOVED, true).apply()
        }
        if (changed) {
            setRepos(saved)
            val disabled = disabledRepos().filterNot { repo -> saved.any { it == repo } }
            setDisabledRepos(disabled.toSet())
        }
        // The second source starts off. The user can turn it on in Repositories.
        if (!prefs.getBoolean(KEY_NULLSTORE_DEFAULT_OFF, false)) {
            val nullstore = saved.firstOrNull { it.equals(NULLSTORE_REPO, ignoreCase = true) }
            if (nullstore != null) {
                val disabled = disabledRepos().toMutableSet()
                if (disabled.add(nullstore)) {
                    prefs.edit().putString(KEY_DISABLED_REPOS, disabled.joinToString("\n")).apply()
                }
            }
            prefs.edit().putBoolean(KEY_NULLSTORE_DEFAULT_OFF, true).apply()
        }
        return saved
    }

    fun setRepos(repos: List<String>) {
        prefs.edit().putString(KEY_REPOS, repos.joinToString("\n")).apply()
    }

    fun disabledRepos(): Set<String> =
        prefs.getString(KEY_DISABLED_REPOS, "")?.split('\n')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
            ?: emptySet()

    fun setDisabledRepos(repos: Set<String>) {
        prefs.edit().putString(KEY_DISABLED_REPOS, repos.joinToString("\n")).apply()
    }

    fun enabledRepos(): List<String> {
        val list = repos()
        val disabled = disabledRepos()
        val enabled = list.filterNot { it in disabled }
        return enabled.ifEmpty { list.take(1) }
    }

    private fun repoKey(prefix: String, repo: String): String = "${prefix}::$repo"

    fun cachedReleasesJson(repo: String): String? = prefs.getString(repoKey(KEY_CACHE, repo), null)

    fun setCachedReleasesJson(repo: String, value: String?) {
        prefs.edit().putString(repoKey(KEY_CACHE, repo), value).apply()
    }

    fun etag(repo: String): String? = prefs.getString(repoKey(KEY_ETAG, repo), null)

    fun setEtag(repo: String, value: String?) {
        prefs.edit().putString(repoKey(KEY_ETAG, repo), value).apply()
    }

    fun lastChecked(repo: String): Long = prefs.getLong(repoKey(KEY_LAST_CHECKED, repo), 0L)

    fun setLastChecked(repo: String, value: Long) {
        prefs.edit().putLong(repoKey(KEY_LAST_CHECKED, repo), value).apply()
    }

    fun lastNotifiedTag(repo: String): String? = prefs.getString(repoKey(KEY_LAST_NOTIFIED, repo), null)

    fun setLastNotifiedTag(repo: String, value: String?) {
        prefs.edit().putString(repoKey(KEY_LAST_NOTIFIED, repo), value).apply()
    }

    fun microgJson(): String? = prefs.getString(KEY_MICROG, null)

    fun setMicrogJson(value: String?) {
        prefs.edit().putString(KEY_MICROG, value).apply()
    }

    fun clearReleaseCache(repo: String) {
        prefs.edit()
            .remove(repoKey(KEY_CACHE, repo))
            .remove(repoKey(KEY_ETAG, repo))
            .putLong(repoKey(KEY_LAST_CHECKED, repo), 0L)
            .apply()
    }

    companion object {
        const val DEFAULT_REPO = "j-hc/revanced-magisk-module"
        private const val OWN_REPO = "sciencekadard-bit/revanced-magisk-module"
        const val NULLSTORE_REPO = "nullcpy/rvb"

        private const val KEY_THEME = "theme_mode"
        const val KEY_NOTIF = "notifications_enabled"
        const val KEY_NOTIF_RELEASE = "notify_new_release"
        const val KEY_NOTIF_DOWNLOADS = "notify_downloads"
        const val KEY_AUTO_CHECK = "auto_check_hours"
        const val KEY_CACHE = "cache_releases"
        const val KEY_ETAG = "cache_etag"
        const val KEY_LAST_CHECKED = "last_checked"
        const val KEY_LAST_NOTIFIED = "last_notified_tag"
        const val KEY_REPOS = "repos"
        const val KEY_ACTIVE_REPO = "active_repo"
        private const val KEY_DISABLED_REPOS = "disabled_repos"
        private const val KEY_OWN_REPO_REMOVED = "own_repo_removed"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_MICROG = "microg_release"
        private const val KEY_AUTO_UPDATE = "auto_update"
        private const val KEY_MICROG_HIDE_ICON = "microg_hide_icon"
        private const val KEY_NULLSTORE_MIGRATED = "nullstore_source_added"
        private const val KEY_NULLSTORE_DEFAULT_OFF = "nullstore_default_off"
    }
}
