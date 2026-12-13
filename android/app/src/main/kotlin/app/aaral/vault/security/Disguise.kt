package app.aaral.vault.security

/**
 * App disguise (phase 5): pure selection logic, no Android APIs, so it
 * is unit-testable. MainActivity applies the result through
 * PackageManager.setComponentEnabledSetting.
 *
 * The launcher entry is one of four activity-alias components declared
 * in the manifest, all targeting MainActivity (which itself has no
 * LAUNCHER intent-filter). Exactly one alias is enabled at a time:
 * "aaral" by default, or one of the disguises (Calculator / Notes /
 * Weather) with a plain generic icon and label, no Aaral branding.
 *
 * Switching enables the new component FIRST and only then disables the
 * others, so there is never a moment with no launcher entry at all.
 * The disguise only changes the launcher name/icon; Android Settings
 * still lists the app as Aaral (see README limitations).
 */
object Disguise {

    /** One launcher identity. [componentClass] is the alias class name. */
    data class Option(
        val id: String,
        val label: String,
        val componentClass: String,
        /** android:enabled value declared in the manifest. */
        val manifestEnabled: Boolean
    )

    const val DEFAULT_ID = "aaral"

    val OPTIONS: List<Option> = listOf(
        Option("aaral", "Aaral",
            "app.aaral.vault.AaralLauncher", manifestEnabled = true),
        Option("calculator", "Calculator",
            "app.aaral.vault.CalculatorLauncher", manifestEnabled = false),
        Option("notes", "Notes",
            "app.aaral.vault.NotesLauncher", manifestEnabled = false),
        Option("weather", "Weather",
            "app.aaral.vault.WeatherLauncher", manifestEnabled = false)
    )

    fun fromId(id: String?): Option? = OPTIONS.firstOrNull { it.id == id }

    fun isValidId(id: String?): Boolean = fromId(id) != null

    /**
     * Desired enabled state for every component when [selectedId] is
     * chosen: exactly one true. Unknown ids fall back to the default
     * (Aaral) so the app can never end up with no launcher entry.
     */
    fun enabledStates(selectedId: String?): Map<String, Boolean> {
        val selected = fromId(selectedId)?.id ?: DEFAULT_ID
        return OPTIONS.associate { it.id to (it.id == selected) }
    }

    /**
     * Ordered component changes to switch to [targetId]: enable the
     * target first, then disable every other component. Applying the
     * list in order keeps at least one launcher entry enabled at all
     * times, even if the process dies halfway.
     */
    fun planSwitch(targetId: String?): List<Pair<String, Boolean>> {
        val states = enabledStates(targetId)
        val target = states.entries.first { it.value }.key
        val plan = mutableListOf(target to true)
        for (option in OPTIONS) {
            if (option.id != target) plan.add(option.id to false)
        }
        return plan
    }

    // PackageManager component enabled states (mirrored as plain ints
    // so this file stays Android-free):
    //   COMPONENT_ENABLED_STATE_DEFAULT = 0 (use the manifest value)
    //   COMPONENT_ENABLED_STATE_ENABLED = 1
    //   COMPONENT_ENABLED_STATE_DISABLED = 2 (also _DISABLED_USER = 3,
    //   _DISABLED_UNTIL_USED = 4 — all treated as disabled here)
    const val STATE_DEFAULT = 0
    const val STATE_ENABLED = 1
    const val STATE_DISABLED = 2

    /** Effective enabled-ness of one component given its PM state. */
    fun isEffectivelyEnabled(option: Option, pmState: Int): Boolean =
        when (pmState) {
            STATE_ENABLED -> true
            STATE_DEFAULT -> option.manifestEnabled
            else -> false
        }

    /**
     * Which disguise is currently in effect, from the PackageManager
     * state of each component ([states] maps option id -> PM state;
     * missing entries count as DEFAULT). If none is effectively
     * enabled (should not happen), reports the default so the UI can
     * offer to repair it; if several are, reports the first enabled
     * one in [OPTIONS] order.
     */
    fun currentFromStates(states: Map<String, Int>): String {
        for (option in OPTIONS) {
            val state = states[option.id] ?: STATE_DEFAULT
            if (isEffectivelyEnabled(option, state)) return option.id
        }
        return DEFAULT_ID
    }
}
