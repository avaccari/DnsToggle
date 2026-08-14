package com.avaccari.dnstoggle

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

// All Settings.Global writes are delegated to DnsController so this activity
// and DnsTileService share a single source of truth and can never disagree on state.
// WRITE_SECURE_SETTINGS cannot be granted through the normal Android UI; it requires
// a one-time ADB grant — see README.md for the exact command.
class MainActivity : AppCompatActivity() {

    private lateinit var iconButton: ImageButton
    private lateinit var dnsStatusText: TextView

    private val dnsChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshIcon()
    }

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            NotificationHelper.update(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        DnsController.ensureSeeded(this)
        NotificationHelper.createChannel(this)

        iconButton = findViewById(R.id.icon_button)
        dnsStatusText = findViewById(R.id.dns_status_text)
        iconButton.setOnClickListener { toggleDns() }
        iconButton.setOnLongClickListener {
            showManageAddressesDialog()
            true
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        ContextCompat.registerReceiver(
            this, dnsChangedReceiver,
            IntentFilter(ToggleReceiver.ACTION_DNS_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        refreshIcon()
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(dnsChangedReceiver)
    }

    private fun refreshIcon() {
        val active = DnsController.isCustomDnsActive(this)
        iconButton.setImageResource(
            if (active) R.drawable.ic_dns_active else R.drawable.ic_dns_inactive
        )
        iconButton.contentDescription = getString(
            if (active) R.string.dns_active_description else R.string.dns_inactive_description
        )

        val mode = DnsController.currentMode(this)
        val specifier = DnsController.currentSpecifier(this)
        val label = if (mode == "hostname" && !specifier.isNullOrBlank()) specifier else "Automatic"
        dnsStatusText.text = "Private DNS: $label"

        NotificationHelper.update(this)
        // Keep the Quick Settings tile in step with whatever just changed.
        DnsTileService.requestTileUpdate(this)
    }

    private fun toggleDns() {
        when (val result = DnsController.toggle(this)) {
            is DnsController.ToggleResult.TurnedOn ->
                Toast.makeText(this, "Private DNS set to ${result.host}", Toast.LENGTH_SHORT).show()

            DnsController.ToggleResult.TurnedOff ->
                Toast.makeText(this, "Private DNS set to Automatic", Toast.LENGTH_SHORT).show()

            DnsController.ToggleResult.NoHostSelected ->
                Toast.makeText(
                    this,
                    "No DNS address selected. Long-press the icon to add one.",
                    Toast.LENGTH_LONG
                ).show()

            DnsController.ToggleResult.PermissionMissing ->
                Toast.makeText(
                    this,
                    "Permission missing. Run this once from a computer:\n" +
                        "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS",
                    Toast.LENGTH_LONG
                ).show()
        }
        refreshIcon()
    }

    // ---- Long-press management dialog ---------------------------------------------

    private fun showManageAddressesDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_manage_addresses, null)
        val container = dialogView.findViewById<LinearLayout>(R.id.address_list_container)
        val addButton = dialogView.findViewById<Button>(R.id.add_address_button)

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.manage_addresses_title)
            .setView(dialogView)
            .setPositiveButton(R.string.done) { _, _ -> refreshIcon() }
            .create()

        fun rebuildList() {
            container.removeAllViews()
            val hosts = DnsController.loadHosts(this)
            val selected = DnsController.selectedHost(this)
            val inflater = LayoutInflater.from(this)
            for (host in hosts) {
                val row = inflater.inflate(R.layout.item_dns_address, container, false)
                val radio = row.findViewById<RadioButton>(R.id.address_radio)
                val text = row.findViewById<TextView>(R.id.address_text)
                val editBtn = row.findViewById<ImageButton>(R.id.edit_button)
                val deleteBtn = row.findViewById<ImageButton>(R.id.delete_button)

                text.text = host
                radio.isChecked = host == selected

                row.setOnClickListener {
                    DnsController.setSelectedHost(this, host)
                    rebuildList()
                }

                editBtn.setOnClickListener {
                    showEditAddressDialog(host) { rebuildList() }
                }

                deleteBtn.setOnClickListener {
                    AlertDialog.Builder(this)
                        .setMessage(getString(R.string.confirm_delete, host))
                        .setPositiveButton(R.string.delete) { _, _ ->
                            // Must check before saveHosts: selectedHost() auto-corrects
                            // after the list changes, so querying it afterward would always
                            // return false for the just-deleted host, leaving a stale
                            // hostname stored in SharedPreferences.
                            val wasSelected = DnsController.selectedHost(this) == host
                            val updatedHosts = DnsController.loadHosts(this).toMutableList()
                            updatedHosts.remove(host)
                            DnsController.saveHosts(this, updatedHosts)
                            if (wasSelected) {
                                DnsController.setSelectedHost(this, updatedHosts.firstOrNull() ?: "")
                            }
                            rebuildList()
                        }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                }

                container.addView(row)
            }
        }

        addButton.setOnClickListener {
            showAddAddressDialog { rebuildList() }
        }

        rebuildList()
        dialog.show()
    }

    private fun showAddAddressDialog(onDone: () -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            hint = getString(R.string.address_hint)
        }
        val padding = (16 * resources.displayMetrics.density).toInt()
        val wrapper = FrameLayout(this).apply {
            setPadding(padding, padding / 2, padding, 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.add_address_title)
            .setView(wrapper)
            .setPositiveButton(R.string.save) { _, _ ->
                val newHost = input.text.toString().trim()
                if (newHost.isNotEmpty()) {
                    val hosts = DnsController.loadHosts(this).toMutableList()
                    if (!hosts.contains(newHost)) hosts.add(newHost)
                    DnsController.saveHosts(this, hosts)
                    if (DnsController.selectedHost(this).isBlank()) {
                        DnsController.setSelectedHost(this, newHost)
                    }
                }
                onDone()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showEditAddressDialog(existing: String, onDone: () -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setText(existing)
            setSelection(text.length)
        }
        val padding = (16 * resources.displayMetrics.density).toInt()
        val wrapper = FrameLayout(this).apply {
            setPadding(padding, padding / 2, padding, 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.edit_address_title)
            .setView(wrapper)
            .setPositiveButton(R.string.save) { _, _ ->
                val newHost = input.text.toString().trim()
                if (newHost.isNotEmpty() && newHost != existing) {
                    val hosts = DnsController.loadHosts(this).toMutableList()
                    val index = hosts.indexOf(existing)
                    if (index >= 0) {
                        hosts[index] = newHost
                    }
                    DnsController.saveHosts(this, hosts.distinct())
                    if (DnsController.selectedHost(this) == existing) {
                        DnsController.setSelectedHost(this, newHost)
                    }
                }
                onDone()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
