package com.avaccari.dnstoggle

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings

// Singleton so MainActivity and DnsTileService always read and write the same
// in-memory state and neither can cache a stale copy of the host list.
object DnsController {

    // Hidden Settings.Global keys used by the system Private DNS UI.
    private const val PRIVATE_DNS_MODE_KEY = "private_dns_mode"
    private const val PRIVATE_DNS_SPECIFIER_KEY = "private_dns_specifier"

    private const val MODE_HOSTNAME = "hostname"
    private const val MODE_AUTOMATIC = "opportunistic"

    private const val PREFS_NAME = "dns_toggle_prefs"
    private const val KEY_HOST_LIST = "host_list"
    private const val KEY_SELECTED_HOST = "selected_host"
    private const val HOST_DELIMITER = "\n"

    const val DEFAULT_HOST = "p2.freedns.controld.com"

    sealed class ToggleResult {
        data class TurnedOn(val host: String) : ToggleResult()
        object TurnedOff : ToggleResult()
        object NoHostSelected : ToggleResult()
        object PermissionMissing : ToggleResult()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Seeds the address list with the default host on first-ever run. */
    fun ensureSeeded(context: Context) {
        if (prefs(context).getString(KEY_HOST_LIST, null) == null) {
            saveHosts(context, listOf(DEFAULT_HOST))
            setSelectedHost(context, DEFAULT_HOST)
        }
    }

    // ---- Persisted address list -------------------------------------------------

    fun loadHosts(context: Context): MutableList<String> {
        val raw = prefs(context).getString(KEY_HOST_LIST, null)
        return if (raw.isNullOrEmpty()) {
            // null  → ensureSeeded hasn't run yet (defensive; shouldn't occur in normal flow)
            // empty → user deleted every entry; surface the default in-memory without
            //         re-persisting it, so the intentionally empty state is preserved
            mutableListOf(DEFAULT_HOST)
        } else {
            raw.split(HOST_DELIMITER).filter { it.isNotBlank() }.toMutableList()
        }
    }

    fun saveHosts(context: Context, hosts: List<String>) {
        prefs(context).edit().putString(KEY_HOST_LIST, hosts.joinToString(HOST_DELIMITER)).apply()
    }

    fun selectedHost(context: Context): String {
        val hosts = loadHosts(context)
        val stored = prefs(context).getString(KEY_SELECTED_HOST, null)
        return if (stored != null && hosts.contains(stored)) stored else hosts.firstOrNull() ?: ""
    }

    fun setSelectedHost(context: Context, host: String) {
        prefs(context).edit().putString(KEY_SELECTED_HOST, host).apply()
    }

    // ---- System Private DNS state ------------------------------------------------

    fun currentMode(context: Context): String? =
        Settings.Global.getString(context.contentResolver, PRIVATE_DNS_MODE_KEY)

    fun currentSpecifier(context: Context): String? =
        Settings.Global.getString(context.contentResolver, PRIVATE_DNS_SPECIFIER_KEY)

    fun isCustomDnsActive(context: Context): Boolean {
        val selected = selectedHost(context)
        return selected.isNotBlank() &&
            currentMode(context) == MODE_HOSTNAME &&
            currentSpecifier(context) == selected
    }

    /** Performs the actual toggle. Returns what happened so callers can show feedback. */
    fun toggle(context: Context): ToggleResult {
        val resolver = context.contentResolver
        return try {
            if (isCustomDnsActive(context)) {
                Settings.Global.putString(resolver, PRIVATE_DNS_MODE_KEY, MODE_AUTOMATIC)
                ToggleResult.TurnedOff
            } else {
                val host = selectedHost(context)
                if (host.isBlank()) {
                    ToggleResult.NoHostSelected
                } else {
                    Settings.Global.putString(resolver, PRIVATE_DNS_SPECIFIER_KEY, host)
                    Settings.Global.putString(resolver, PRIVATE_DNS_MODE_KEY, MODE_HOSTNAME)
                    ToggleResult.TurnedOn(host)
                }
            }
        } catch (e: SecurityException) {
            ToggleResult.PermissionMissing
        }
    }
}
