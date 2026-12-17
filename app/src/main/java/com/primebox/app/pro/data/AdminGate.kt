package com.primebox.app.pro.data

import android.content.Context

/**
 * Who is using the app.
 *
 * One profile name is the administrator; every other name, a blank field, or skipping the
 * onboarding name step means a normal user. The flag is stored on the device and read
 * everywhere a GitHub link, repository, release page or developer surface must be hidden.
 */
object AdminGate {

    /** The only name that unlocks the administrator view. */
    const val ADMIN_NAME = "Manik_Debnath"

    private const val PREFS = "primebox_admin"
    private const val KEY_ADMIN = "is_admin"
    private const val KEY_NAME = "profile_name"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** True only when the recorded profile name is exactly the administrator name. */
    fun isAdmin(context: Context): Boolean =
        prefs(context).getString(KEY_NAME, null)?.trim() == ADMIN_NAME

    /** The name that was recorded at onboarding, or null when it was skipped or blank. */
    fun profileName(context: Context): String? =
        prefs(context).getString(KEY_NAME, null)?.takeIf { it.isNotBlank() }

    /** Called once when onboarding finishes, and again whenever the name changes. */
    fun record(context: Context, profileName: String?) {
        val name = profileName?.trim().orEmpty()
        prefs(context).edit()
            .putString(KEY_NAME, name)
            .putBoolean(KEY_ADMIN, name == ADMIN_NAME)
            .apply()
    }

    fun isAdminName(name: String?): Boolean = name?.trim() == ADMIN_NAME
}
