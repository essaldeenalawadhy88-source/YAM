package com.yami.netguard

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.text.Editable
import android.text.TextWatcher

class MainActivity : Activity() {
    private val vpnRequest = 701
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private lateinit var status: TextView
    private val selected = linkedSetOf<String>()
    private var apps: List<AppEntry> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8,13,24)
        window.navigationBarColor = Color.rgb(8,13,24)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 702)
        }
        buildUi()
        loadApps()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun buildUi() {
        val bg = Color.rgb(8,13,24)
        val cyan = Color.rgb(92,225,232)
        val white = Color.rgb(239,245,255)
        val muted = Color.rgb(145,164,191)
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(16), dp(18), dp(16), dp(12))
        }
        outer.addView(label("𝐘𝐀𝐌𝐈", 27f, cyan, true))
        outer.addView(label("إدارة اتصال التطبيقات • جدار حماية محلي", 13f, muted))
        status = label("الحماية متوقفة", 13f, muted, true).apply { setPadding(0, dp(16), 0, dp(10)) }
        outer.addView(status)
        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val start = Button(this).apply {
            text = "تشغيل الحجب"
            setOnClickListener { requestVpn() }
        }
        val stop = Button(this).apply {
            text = "إيقاف"
            setOnClickListener {
                stopService(Intent(this@MainActivity, BlockVpnService::class.java))
                status.text = "تم طلب إيقاف الحماية"
            }
        }
        actionRow.addView(start, LinearLayout.LayoutParams(0, dp(50), 1f))
        actionRow.addView(stop, LinearLayout.LayoutParams(0, dp(50), 1f))
        outer.addView(actionRow)
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(8))
        }
        search = EditText(this).apply {
            hint = "ابحث عن تطبيق"
            textSize = 14f
            setTextColor(white)
            setHintTextColor(muted)
            setSingleLine(true)
        }
        controls.addView(search, LinearLayout.LayoutParams(0, dp(48), 1f))
        val all = Button(this).apply {
            text = "تحديد الكل"
            setOnClickListener {
                selected.clear()
                selected.addAll(apps.map { it.packageName })
                renderApps()
            }
        }
        val clear = Button(this).apply {
            text = "إلغاء"
            setOnClickListener {
                selected.clear()
                renderApps()
            }
        }
        controls.addView(all)
        controls.addView(clear)
        outer.addView(controls)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        outer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        outer.addView(label("حدد التطبيقات التي تريد حجب اتصالها. يتطلب التشغيل موافقتك على اتصال VPN محلي.", 11f, muted))
        outer.addView(label("𝒀𝒂𝒎𝒊  •  © 2026 All Rights Reserved", 10f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        })
        setContentView(outer)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderApps() }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(intent, 0)
            .mapNotNull { ri ->
                val ai = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
                if (ai.packageName == packageName) return@mapNotNull null
                AppEntry(ai.packageName, ri.loadLabel(packageManager).toString(), runCatching { ri.loadIcon(packageManager) }.getOrNull())
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
        renderApps()
    }

    private fun renderApps() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        val q = if (::search.isInitialized) search.text.toString().trim() else ""
        val visible = apps.filter { it.label.contains(q, true) || it.packageName.contains(q, true) }
        visible.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(7), dp(8), dp(7))
                setBackgroundColor(Color.rgb(17,28,45))
            }
            val icon = ImageView(this).apply {
                setImageDrawable(app.icon)
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            }
            row.addView(icon)
            val name = TextView(this).apply {
                text = app.label
                textSize = 13f
                setTextColor(Color.WHITE)
                setPadding(dp(10), 0, dp(8), 0)
            }
            row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            val check = CheckBox(this).apply {
                buttonTintList = android.content.res.ColorStateList.valueOf(Color.rgb(92,225,232))
                isChecked = selected.contains(app.packageName)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(app.packageName) else selected.remove(app.packageName)
                }
            }
            row.addView(check)
            val lp = LinearLayout.LayoutParams(-1, dp(58))
            lp.bottomMargin = dp(6)
            list.addView(row, lp)
        }
        status.text = "تم تحديد ${selected.size} تطبيقاً • ${apps.size} تطبيق ظاهر"
    }

    private fun requestVpn() {
        if (selected.isEmpty()) {
            Toast.makeText(this, "حدد تطبيقاً واحداً على الأقل أولاً", Toast.LENGTH_SHORT).show()
            return
        }
        val prepare = VpnService.prepare(this)
        if (prepare != null) startActivityForResult(prepare, vpnRequest)
        else onActivityResult(vpnRequest, RESULT_OK, null)
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == vpnRequest && resultCode == RESULT_OK) {
            val i = Intent(this, BlockVpnService::class.java)
            i.action = BlockVpnService.ACTION_START
            i.putStringArrayListExtra(BlockVpnService.EXTRA_PACKAGES, ArrayList(selected))
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            status.text = "جاري تشغيل الحجب للتطبيقات المحددة"
        } else if (requestCode == vpnRequest) {
            status.text = "لم تتم الموافقة على VPN"
        }
    }
}

data class AppEntry(
    val packageName: String,
    val label: String,
    val icon: android.graphics.drawable.Drawable?
)
