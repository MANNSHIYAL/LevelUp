package com.hunter.system

/**
 * Switches for whole features. The code stays in the app; a flag only decides if it is reachable.
 *
 * GATE_TAB
 *   true:  the GATE tab is shown. It holds the budget, the sealed apps and websites, and the
 *          special occasions, all editable on the phone.
 *   false: hides the tab.
 */
object FeatureFlags {
    const val GATE_TAB = true
}
