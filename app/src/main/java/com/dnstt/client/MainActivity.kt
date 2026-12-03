package com.dnstt.client

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView

class MainActivity : Activity() {

    private class Preset(val name: String, val user: String, val pass: String, val ns: String, val key: String, val vless: String)

    private val presets = listOf(
        Preset("Manual", "", "", "", "", ""),
        Preset(
            "kozel37 (mati 11 Des)", "dns", "dns", "ns.kozel37.my.id",
            "ea695707f42724ab7a83da1daba447b0b624cefa1e107b3219a940af1b428930",
            "vless://8b92d685-2e63-48d2-ba54-04d499292d87@kozel37.my.id:80/?type=ws&encryption=none&flow=&host=kozel37.my.id&path=%2Fvless#bansos-WS-NTLS"
        ),
        Preset(
            "vpnstore28", "nadia", "lestari", "nsvip.vpnstore28.my.id",
            "d36f1f350450f540d01940310013d181157c65c663a51b9848c1cdc748296048", ""
        )
    )
    private val dnsTypes = listOf("UDP", "DoH", "DoT")
    private val recTypes = listOf("Otomatis", "TXT", "NULL", "NS", "CNAME", "MX", "SRV", "A", "AAAA", "Manual")
    private val quickNames = listOf("Manual", "Google 8.8.8.8", "Cloudflare 1.1.1.1", "Quad9 9.9.9.9", "Google 8.8.4.4")
    private val quickIps = listOf("", "8.8.8.8", "1.1.1.1", "9.9.9.9", "8.8.4.4")

    private lateinit var spMode: Spinner
    private lateinit var spPreset: Spinner
    private lateinit var spDnsType: Spinner
    private lateinit var spQuick: Spinner
    private lateinit var spRecType: Spinner
    private lateinit var etRecType: EditText
    private lateinit var etUser: EditText
    private lateinit var etPass: EditText
    private lateinit var etNs: EditText
    private lateinit var etKey: EditText
    private lateinit var etVless: EditText
    private lateinit var etResolver: EditText
    private lateinit var btn: Button
    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView

    private val prefs by lazy { getSharedPreferences("cfg", MODE_PRIVATE) }

    private fun resolverFor(type: Int, ip: String) = when (type) {
        0 -> "$ip:53"
        1 -> "https://$ip/dns-query"
        else -> "$ip:853"
    }

    private fun adapter(items: List<String>) =
        ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)

    private fun Spinner.onPick(initial: Int, f: (Int) -> Unit) {
        var last = initial
        setSelection(initial)
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (pos != last) { last = pos; f(pos) }
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        spMode = findViewById(R.id.spMode); spPreset = findViewById(R.id.spPreset)
        spDnsType = findViewById(R.id.spDnsType); spQuick = findViewById(R.id.spQuick); spRecType = findViewById(R.id.spRecType); etRecType = findViewById(R.id.etRecType)
        etUser = findViewById(R.id.etUser); etPass = findViewById(R.id.etPass)
        etNs = findViewById(R.id.etNs); etKey = findViewById(R.id.etKey)
        etVless = findViewById(R.id.etVless); etResolver = findViewById(R.id.etResolver)
        btn = findViewById(R.id.btnConnect); tvStatus = findViewById(R.id.tvStatus); tvLog = findViewById(R.id.tvLog)

        spMode.adapter = adapter(listOf("SSH (via DNSTT)", "V2Ray (VLESS)"))
        spPreset.adapter = adapter(presets.map { it.name })
        spDnsType.adapter = adapter(dnsTypes)
        spQuick.adapter = adapter(quickNames)
        spRecType.adapter = adapter(recTypes)
        etRecType.setText(prefs.getString("recType", ""))

        etUser.setText(prefs.getString("user", presets[1].user))
        etPass.setText(prefs.getString("pass", presets[1].pass))
        etNs.setText(prefs.getString("ns", presets[1].ns))
        etKey.setText(prefs.getString("key", presets[1].key))
        etVless.setText(prefs.getString("vless", presets[1].vless))
        etResolver.setText(prefs.getString("resolver", "8.8.8.8:53"))

        spMode.onPick(prefs.getInt("mode", 0)) { updateVisibility() }
        spPreset.onPick(0) { pos ->
            val p = presets[pos]
            if (pos > 0) {
                etUser.setText(p.user); etPass.setText(p.pass); etNs.setText(p.ns)
                etKey.setText(p.key); etVless.setText(p.vless)
            }
        }
        spRecType.onPick(0) { pos ->
            val t = recTypes[pos]
            if (t == "Otomatis") etRecType.setText("") else if (t != "Manual") etRecType.setText(t)
        }
        spDnsType.onPick(prefs.getInt("dnsType", 0)) { pos ->
            val q = spQuick.selectedItemPosition
            etResolver.setText(resolverFor(pos, if (q > 0) quickIps[q] else "8.8.8.8"))
        }
        spQuick.onPick(0) { pos ->
            if (pos > 0) etResolver.setText(resolverFor(spDnsType.selectedItemPosition, quickIps[pos]))
        }
        updateVisibility()

        btn.setOnClickListener {
            if (TunnelVpnService.running) {
                startService(Intent(this, TunnelVpnService::class.java).setAction("STOP"))
            } else {
                save()
                val prep = VpnService.prepare(this)
                if (prep != null) startActivityForResult(prep, 1) else startVpn()
            }
        }
    }

    private fun updateVisibility() {
        val ssh = spMode.selectedItemPosition == 0
        findViewById<View>(R.id.llSsh).visibility = if (ssh) View.VISIBLE else View.GONE
        findViewById<View>(R.id.llDns).visibility = if (ssh) View.VISIBLE else View.GONE
        findViewById<View>(R.id.llV2).visibility = if (ssh) View.GONE else View.VISIBLE
    }

    private fun save() {
        prefs.edit()
            .putInt("mode", spMode.selectedItemPosition)
            .putInt("dnsType", spDnsType.selectedItemPosition)
            .putString("recType", etRecType.text.toString())
            .putString("user", etUser.text.toString()).putString("pass", etPass.text.toString())
            .putString("ns", etNs.text.toString()).putString("key", etKey.text.toString())
            .putString("vless", etVless.text.toString()).putString("resolver", etResolver.text.toString())
            .apply()
    }

    private fun startVpn() {
        val i = Intent(this, TunnelVpnService::class.java)
            .putExtra("mode", if (spMode.selectedItemPosition == 0) "ssh" else "v2ray")
            .putExtra("user", etUser.text.toString()).putExtra("pass", etPass.text.toString())
            .putExtra("ns", etNs.text.toString()).putExtra("key", etKey.text.toString())
            .putExtra("vless", etVless.text.toString())
            .putExtra("dnsType", dnsTypes[spDnsType.selectedItemPosition])
            .putExtra("resolver", etResolver.text.toString())
            .putExtra("recType", etRecType.text.toString().trim())
        startService(i)
        refresh()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) startVpn()
    }

    private fun refresh() {
        runOnUiThread {
            btn.text = if (TunnelVpnService.running) "Putuskan" else "Sambungkan"
            tvStatus.text = when {
                TunnelVpnService.connected -> "Terhubung"
                TunnelVpnService.running -> "Menyambung..."
                else -> "Tidak terhubung"
            }
            tvLog.text = synchronized(TunnelVpnService.logBuf) { TunnelVpnService.logBuf.toString() }
        }
    }

    override fun onResume() {
        super.onResume()
        TunnelVpnService.listener = { refresh() }
        refresh()
    }

    override fun onPause() {
        TunnelVpnService.listener = null
        super.onPause()
    }
}
