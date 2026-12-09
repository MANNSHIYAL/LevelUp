package com.hunter.system

/**
 * Switches for whole features. The code stays in the app; a flag only decides if it is reachable.
 *
 * GATE_TAB
 *   false: the GATE tab is hidden. Gate details (budget, sealed apps and sites, rules, defences)
 *          live in the desktop Architect controller. Only a small setup screen remains on the
 *          phone, because Android needs the person holding the phone to grant the permissions.
 *   true:  shows the full GATE tab again (read-only; rules still cannot be edited on the phone).
 */
object FeatureFlags {
    const val GATE_TAB = false
}
