package com.lagradost.cloudstream3.actions

import com.lagradost.cloudstream3.utils.UiText

/**
 * Minimal host-side stand-in for the upstream `app` module class of the same name, so the
 * ported [com.lagradost.cloudstream3.plugins.Plugin] (and any `.cs3` plugin that calls
 * `registerVideoClickAction`) resolves at runtime. Only the members plugins touch are kept.
 */
abstract class VideoClickAction {
    abstract val name: UiText

    /** if true, the app will show dialog to select source - result.links[index] */
    open val oneSource: Boolean = false

    /** if true, this action could be selected as default player (one press action) in settings */
    open val isPlayer: Boolean = false

    /** Determines which plugin a given provider is from. This is the full path to the plugin. */
    var sourcePlugin: String? = null
}

object VideoClickActionHolder {
    val allVideoClickActions = mutableListOf<VideoClickAction>()
}
