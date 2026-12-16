package ro.blematrix.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@SuppressLint("MissingPermission", "SetTextI18n")
class MainActivity : Activity() {

    companion object {
        const val GREEN = 0xFF00FF66.toInt()
        const val BLUE = 0xFF00B4FF.toInt()
        const val RED = 0xFFFF3366.toInt()
        const val DIM = 0xFF8FB8A0.toInt()
        const val CARD = 0xD9030D08.toInt()
        const val SCAN_MS = 30_000L
        const val CONNECT_MS = 15_000L
        const val REQ_PERMS = 1
        const val REQ_ENABLE = 2

        private fun u(short: String) = UUID.fromString("0000$short-0000-1000-8000-00805f9b34fb")
        val BATTERY: UUID = u("2a19")
        val READS = mapOf(
            u("2a00") to "Nume", u("2a29") to "Producător", u("2a24") to "Model",
            u("2a26") to "Firmware", u("2a19") to "Baterie",
        )
        val SERVICES = mapOf(
            "1800" to "Generic Access", "1801" to "Generic Attribute", "180a" to "Device Information",
            "180f" to "Battery", "180d" to "Heart Rate", "1812" to "HID (tastatură/mouse)",
            "1810" to "Blood Pressure", "1809" to "Health Thermometer", "1816" to "Cycling Speed",
            "1818" to "Cycling Power", "181c" to "User Data", "1805" to "Current Time",
            "fe2c" to "Google Fast Pair", "fd6f" to "Exposure Notification", "fe9f" to "Google",
            "fee0" to "Xiaomi Mi Band", "fe95" to "Xiaomi", "febe" to "Bose", "fe03" to "Amazon",
        )
        val COMPANIES = mapOf(
            0x004C to "Apple", 0x0075 to "Samsung", 0x0006 to "Microsoft", 0x00E0 to "Google",
            0x038F to "Xiaomi", 0x027D to "Huawei", 0x0157 to "Huami", 0x0059 to "Nordic",
            0x000F to "Broadcom", 0x0087 to "Garmin", 0x0171 to "Amazon", 0x009E to "Bose",
            0x012D to "Sony", 0x0310 to "JBL/Harman", 0x02E5 to "Espressif", 0x0499 to "Ruuvi",
            0x0822 to "OnePlus", 0x079A to "OPPO", 0x0B05 to "Realme",
        )
    }

    private class Card(
        val root: LinearLayout, val name: TextView, val meta: TextView,
        val tag: TextView, val bar: View, val rest: View,
    )

    private val main = Handler(Looper.getMainLooper())
    private val adapter: BluetoothAdapter? by lazy { (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter }

    private lateinit var rain: MatrixRainView
    private lateinit var btn: BluetoothButtonView
    private lateinit var statusText: TextView
    private lateinit var hintText: TextView
    private lateinit var countText: TextView
    private lateinit var deviceList: LinearLayout
    private lateinit var infoPanel: TextView
    private lateinit var miniLog: TextView
    private lateinit var logView: TextView
    private lateinit var logScroll: ScrollView
    private lateinit var title: TextView
    private lateinit var phoneText: TextView
    private lateinit var modelsTitle: TextView
    private lateinit var modelsList: LinearLayout
    private val pages = ArrayList<View>()
    private val tabs = ArrayList<TextView>()

    private val logLines = ArrayDeque<String>()
    private val found = LinkedHashMap<String, ScanResult>()
    private val cards = HashMap<String, Card>()
    private var active = false
    private var scanning = false
    private var gatt: BluetoothGatt? = null
    private var selected: String? = null
    private var selectedName = ""
    private var connState = 0 // 0 nimic, 1 se conectează, 2 conectat
    private val readQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private val infoLines = ArrayList<String>()
    private var renderPending = false
    private val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun dpf(v: Float) = v * resources.displayMetrics.density

    // ---------------------------------------------------------------- UI

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this)
        rain = MatrixRainView(this)
        root.addView(rain, FrameLayout.LayoutParams(-1, -1))
        root.addView(View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xCC000000.toInt(), 0x55000000, 0x33000000, 0xCC000000.toInt())
            )
        }, FrameLayout.LayoutParams(-1, -1))

        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(column, FrameLayout.LayoutParams(-1, -1))
        column.addView(buildHeader())
        column.addView(buildTabs())
        val content = FrameLayout(this)
        column.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        pages += buildScanPage(); pages += buildBrandsPage(); pages += buildLogPage()
        pages.forEach { content.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        showPage(0, animate = false)

        val splash = buildSplash()
        root.addView(splash, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        playIntro(splash)

        val f = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(btState, f, Context.RECEIVER_EXPORTED) else registerReceiver(btState, f)

        val saved = getSharedPreferences("ble", MODE_PRIVATE).getString("phone", null)
        if (saved != null) phoneText.text = "▸ Telefonul tău: $saved"
        log("BLE MATRIX v1.0 pornit · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
        when {
            adapter == null -> log("EROARE: acest telefon nu are Bluetooth.")
            !packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) -> log("EROARE: acest telefon nu suportă Bluetooth LE.")
            else -> log("Adaptor Bluetooth găsit · ${if (adapter!!.isEnabled) "pornit" else "oprit"}")
        }
    }

    private fun neon(tv: TextView, color: Int, radius: Float = 14f) {
        tv.setTextColor(color); tv.setShadowLayer(dpf(radius / 2), 0f, 0f, color)
    }

    private fun mono(size: Float, color: Int = DIM, bold: Boolean = false) = TextView(this).apply {
        textSize = size
        setTextColor(color)
        typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun cardBg(stroke: Int = 0x6600FF66, fill: Int = CARD) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dpf(14f); setStroke(dp(1), stroke)
    }

    private fun lp(w: Int = -1, h: Int = -2, top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply { topMargin = dp(top); bottomMargin = dp(bottom) }

    private fun buildHeader(): View {
        val h = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(8))
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
            }
            clipToOutline = true
            elevation = dpf(8f)
        }
        h.addView(logo, LinearLayout.LayoutParams(dp(58), dp(58)))
        logo.animate().rotationBy(0f)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
        title = mono(26f, GREEN, true).apply { letterSpacing = 0.12f }
        neon(title, GREEN, 22f)
        val sub = mono(11f, BLUE).apply { text = "BLUETOOTH LE · REAL · NO SPAM"; letterSpacing = 0.15f }
        neon(sub, BLUE, 8f)
        phoneText = mono(11f, 0xFFB8FFD0.toInt()).apply { text = "▸ Alege-ți telefonul în BRANDURI" }
        col.addView(title); col.addView(sub); col.addView(phoneText, lp(top = 2))
        h.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        return h
    }

    private fun buildTabs(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), dp(4), dp(12), dp(8)) }
        listOf("◉ SCAN", "▦ BRANDURI", "≡ JURNAL").forEachIndexed { i, label ->
            val t = mono(13f, DIM, true).apply {
                text = label; gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10))
                setOnClickListener { showPage(i) }
            }
            tabs += t
            row.addView(t, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        }
        return row
    }

    private fun showPage(i: Int, animate: Boolean = true) {
        tabs.forEachIndexed { j, t ->
            if (j == i) {
                neon(t, if (i == 1) BLUE else GREEN, 10f)
                t.background = cardBg(if (i == 1) BLUE else GREEN, 0xB3001A0C.toInt())
            } else {
                t.setTextColor(DIM); t.setShadowLayer(0f, 0f, 0f, 0); t.background = cardBg(0x3300FF66, 0x99000000.toInt())
            }
        }
        pages.forEachIndexed { j, p ->
            if (j == i) {
                p.visibility = View.VISIBLE
                if (animate) { p.alpha = 0f; p.translationY = dpf(16f); p.animate().alpha(1f).translationY(0f).setDuration(260).setInterpolator(DecelerateInterpolator()).start() }
            } else p.visibility = View.GONE
        }
        if (i == 2) scrollLogDown()
    }

    private fun page(): Pair<ScrollView, LinearLayout> {
        val s = ScrollView(this).apply { isVerticalScrollBarEnabled = false; isFillViewport = true }
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(4), dp(16), dp(28))
        }
        s.addView(l)
        return s to l
    }

    private fun section(parent: LinearLayout, text: String, color: Int = GREEN): TextView {
        val t = mono(12f, color, true).apply { this.text = text; letterSpacing = 0.18f }
        neon(t, color, 8f)
        parent.addView(t, lp(top = 18, bottom = 8))
        return t
    }

    private fun buildScanPage(): View {
        val (s, l) = page()
        btn = BluetoothButtonView(this)
        btn.setOnClickListener { onBigButton() }
        l.addView(btn, LinearLayout.LayoutParams(dp(250), dp(250)).apply { topMargin = dp(4) })

        statusText = mono(30f, RED, true).apply { gravity = Gravity.CENTER; letterSpacing = 0.1f; text = "DISCONNECTED" }
        neon(statusText, RED, 20f)
        l.addView(statusText, lp(top = 6))
        hintText = mono(12f, DIM).apply {
            gravity = Gravity.CENTER
            text = "Apasă o dată ca să pornești scanarea BLE.\nApasă din nou ca să oprești scanarea și conexiunea."
        }
        l.addView(hintText, lp(top = 6))

        infoPanel = mono(12f, 0xFFCFFFE0.toInt()).apply {
            background = cardBg(GREEN); setPadding(dp(14), dp(12), dp(14), dp(12)); visibility = View.GONE
        }
        l.addView(infoPanel, lp(top = 14))

        section(l, "▸ JURNAL LIVE", BLUE)
        miniLog = mono(11f, 0xFF9CFFC4.toInt()).apply {
            background = cardBg(0x5500B4FF); setPadding(dp(12), dp(10), dp(12), dp(10)); maxLines = 6
            setOnClickListener { showPage(2) }
        }
        l.addView(miniLog, lp())

        countText = section(l, "▸ DISPOZITIVE ÎN APROPIERE · 0")
        deviceList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        l.addView(deviceList, lp())
        l.addView(mono(11f, 0xFF6F8F7C.toInt()).apply {
            gravity = Gravity.CENTER
            text = "Scanarea se oprește singură după 30 s. Te conectezi doar la dispozitivul pe care îl atingi, o singură dată, fără reîncercări automate."
        }, lp(top = 16))
        return s
    }

    private fun buildBrandsPage(): View {
        val (s, l) = page()
        val all = mono(15f, Color.BLACK, true).apply {
            text = "▶ TOATE MODELELE (${Phones.all.size})"; gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(14))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GREEN, BLUE)).apply { cornerRadius = dpf(14f) }
            elevation = dpf(6f)
            setOnClickListener { showModels("TOATE MODELELE", Phones.all.map { it.first }, numbered = true) }
        }
        l.addView(all, lp(top = 6))
        section(l, "▸ BRANDURI PRINCIPALE")
        l.addView(brandGrid(Phones.mainBrands, GREEN), lp())
        section(l, "▸ ALTE BRANDURI", BLUE)
        l.addView(brandGrid(Phones.otherBrands, BLUE), lp())
        modelsTitle = section(l, "▸ ALEGE UN BRAND")
        modelsList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        l.addView(modelsList, lp())
        return s
    }

    private fun brandGrid(brands: List<String>, color: Int): View {
        val g = GridLayout(this).apply { columnCount = 3 }
        brands.forEach { b ->
            val count = Phones.models(b).size
            val t = mono(12f, color, true).apply {
                text = "$b\n${count} ${if (count == 1) "model" else "modele"}"; gravity = Gravity.CENTER
                setPadding(dp(4), dp(10), dp(4), dp(10))
                background = cardBg(and55(color))
                setOnClickListener {
                    it.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).withEndAction {
                        it.animate().scaleX(1f).scaleY(1f).setInterpolator(OvershootInterpolator()).setDuration(220).start()
                    }.start()
                    showModels(b, Phones.models(b), numbered = false)
                }
            }
            g.addView(t, GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)).apply {
                width = 0; setMargins(dp(3), dp(3), dp(3), dp(3))
            })
        }
        return g
    }

    private fun and55(c: Int) = (c and 0x00FFFFFF) or 0x77000000

    private fun showModels(label: String, models: List<String>, numbered: Boolean) {
        modelsTitle.text = "▸ ${label.uppercase()} · ${models.size}"
        modelsList.removeAllViews()
        models.forEachIndexed { i, m ->
            val row = mono(14f, 0xFFDFFFEA.toInt()).apply {
                text = (if (numbered) String.format(Locale.US, "%03d  ", i + 1) else "›  ") + m
                setPadding(dp(14), dp(11), dp(14), dp(11))
                background = cardBg(0x4400FF66)
                setOnClickListener { pickPhone(m) }
                alpha = 0f; translationX = dpf(-24f)
                animate().alpha(1f).translationX(0f).setStartDelay(minOf(i, 25) * 22L).setDuration(240).start()
            }
            modelsList.addView(row, lp(bottom = 5))
        }
        log("Afișez ${models.size} modele pentru $label")
    }

    private fun pickPhone(m: String) {
        getSharedPreferences("ble", MODE_PRIVATE).edit().putString("phone", m).apply()
        phoneText.text = "▸ Telefonul tău: $m"
        phoneText.alpha = 0f; phoneText.animate().alpha(1f).setDuration(400).start()
        log("Telefon ales: $m")
        Toast.makeText(this, "Ai ales $m", Toast.LENGTH_SHORT).show()
    }

    private fun buildLogPage(): View {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(4), dp(16), dp(16)) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val h = mono(13f, GREEN, true).apply { text = "▸ JURNAL TEHNIC · LIVE"; letterSpacing = 0.15f }
        neon(h, GREEN, 8f)
        top.addView(h, LinearLayout.LayoutParams(0, -2, 1f))
        fun small(t: String, c: Int, action: () -> Unit) = mono(12f, c, true).apply {
            text = t; setPadding(dp(12), dp(8), dp(12), dp(8)); background = cardBg(c); setOnClickListener { action() }
        }
        top.addView(small("COPIAZĂ", BLUE) {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("BLE MATRIX", logLines.joinToString("\n")))
            Toast.makeText(this, "Jurnal copiat", Toast.LENGTH_SHORT).show()
        })
        top.addView(small("GOLEȘTE", RED) { logLines.clear(); log("Jurnal golit.") }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        l.addView(top)
        logScroll = ScrollView(this).apply { background = cardBg(0x5500FF66, 0xE6000000.toInt()) }
        logView = mono(11f, 0xFF7CFFB0.toInt()).apply { setPadding(dp(12), dp(12), dp(12), dp(12)); setTextIsSelectable(true) }
        logScroll.addView(logView)
        l.addView(logScroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(10) })
        return l
    }

    private fun buildSplash(): FrameLayout {
        val f = FrameLayout(this).apply { setBackgroundColor(0xF2000000.toInt()); isClickable = true }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val img = ImageView(this).apply {
            tag = "img"; setImageResource(R.drawable.logo)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
            }
            clipToOutline = true
        }
        col.addView(img, LinearLayout.LayoutParams(dp(210), dp(210)))
        val boot = mono(13f, GREEN, true).apply { tag = "boot"; gravity = Gravity.CENTER; letterSpacing = 0.2f }
        neon(boot, GREEN, 10f)
        col.addView(boot, lp(top = 22))
        f.addView(col, FrameLayout.LayoutParams(-1, -1))
        return f
    }

    private fun playIntro(splash: FrameLayout) {
        val img = splash.findViewWithTag<View>("img")
        val boot = splash.findViewWithTag<TextView>("boot")
        img.scaleX = 0.4f; img.scaleY = 0.4f; img.alpha = 0f; img.rotation = -25f
        img.animate().scaleX(1f).scaleY(1f).alpha(1f).rotation(0f).setDuration(900).setInterpolator(OvershootInterpolator(1.4f)).start()
        val msg = "INITIALIZARE BLE…"
        msg.indices.forEach { i -> main.postDelayed({ boot.text = msg.take(i + 1) + "█" }, 500L + i * 45L) }
        main.postDelayed({
            splash.animate().alpha(0f).scaleX(1.08f).scaleY(1.08f).setDuration(450).withEndAction {
                (splash.parent as? ViewGroup)?.removeView(splash)
            }.start()
            typeTitle()
        }, 1900)
    }

    private fun typeTitle() {
        val full = "BLE MATRIX"
        full.indices.forEach { i -> main.postDelayed({ title.text = full.take(i + 1) + if (i < full.length - 1) "_" else "" }, i * 70L) }
    }

    // ------------------------------------------------------------- JURNAL

    private fun log(msg: String) {
        val line = "[${time.format(Date())}] $msg"
        logLines.addLast(line)
        while (logLines.size > 400) logLines.removeFirst()
        if (!::logView.isInitialized) return
        logView.text = logLines.joinToString("\n")
        miniLog.text = logLines.toList().takeLast(6).joinToString("\n")
        scrollLogDown()
    }

    private fun scrollLogDown() { if (::logScroll.isInitialized) logScroll.post { logScroll.scrollTo(0, logView.height) } }

    // --------------------------------------------------------- BLUETOOTH

    private val perms: Array<String>
        get() = if (Build.VERSION.SDK_INT >= 31)
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun hasPerms() = perms.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun onBigButton() {
        btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        btn.animate().scaleX(0.9f).scaleY(0.9f).setDuration(90).withEndAction {
            btn.animate().scaleX(1f).scaleY(1f).setInterpolator(OvershootInterpolator(3f)).setDuration(320).start()
        }.start()
        if (active) stopAll("Ai apăsat butonul a doua oară.") else startSession()
    }

    private fun startSession() {
        val a = adapter ?: run { log("Nu există Bluetooth pe acest telefon."); toast("Telefonul nu are Bluetooth"); return }
        if (!hasPerms()) { log("Cer permisiunile Bluetooth…"); requestPermissions(perms, REQ_PERMS); return }
        if (!a.isEnabled) {
            log("Bluetooth este oprit. Cer pornirea lui.")
            startActivityForResult(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQ_ENABLE)
            return
        }
        if (Build.VERSION.SDK_INT in 28..30) {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            if (!lm.isLocationEnabled) log("ATENȚIE: Localizarea e oprită. Pe Android 9–11 scanarea BLE nu găsește nimic fără ea.")
        }
        val scanner = a.bluetoothLeScanner ?: run { log("Scannerul BLE nu e disponibil."); return }
        found.clear(); cards.clear(); deviceList.removeAllViews(); updateCount()
        try {
            scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCb)
        } catch (e: Exception) { log("Scanarea nu a pornit: ${e.message}"); return }
        active = true; scanning = true
        main.removeCallbacks(scanTimeout); main.postDelayed(scanTimeout, SCAN_MS)
        btn.mode = BluetoothButtonView.Mode.SCANNING
        rain.intensity = 2.6f; rain.tint = 2
        setStatus("SCANNING…", BLUE)
        hintText.text = "Caut dispozitive BLE în apropiere (30 s).\nAtinge un dispozitiv CONECTABIL ca să te conectezi."
        log("SCANARE BLE PORNITĂ · mod LOW_LATENCY · oprire automată în 30 s")
    }

    private val scanTimeout = Runnable {
        if (scanning) {
            stopScan()
            log("Scanarea s-a oprit automat după 30 s.")
            if (connState == 0) {
                active = false
                btn.mode = BluetoothButtonView.Mode.IDLE; rain.intensity = 1f; rain.tint = 0
                setStatus("DISCONNECTED", RED)
                hintText.text = "Scanare terminată · ${found.size} dispozitive.\nAtinge unul conectabil sau apasă butonul ca să scanezi din nou."
            }
        }
    }

    private fun stopScan() {
        if (!scanning) return
        try { adapter?.bluetoothLeScanner?.stopScan(scanCb) } catch (_: Exception) {}
        scanning = false
        main.removeCallbacks(scanTimeout)
        renderDevices()
        log("Scanare oprită · ${found.size} dispozitive găsite")
    }

    private val scanCb = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            main.post {
                if (!scanning) return@post
                val addr = result.device.address
                if (!found.containsKey(addr)) {
                    log("+ ${nameOf(result)} · $addr · ${result.rssi} dBm${if (result.isConnectable) " · conectabil" else ""}")
                }
                found[addr] = result
                if (!renderPending) { renderPending = true; main.postDelayed({ renderPending = false; renderDevices() }, 400) }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            main.post {
                val why = when (errorCode) {
                    SCAN_FAILED_ALREADY_STARTED -> "scanarea rulează deja"
                    SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "sistemul a refuzat înregistrarea (prea multe scanări într-un timp scurt; așteaptă 30 s)"
                    SCAN_FAILED_FEATURE_UNSUPPORTED -> "funcție nesuportată de telefon"
                    SCAN_FAILED_INTERNAL_ERROR -> "eroare internă Bluetooth"
                    else -> "cod $errorCode"
                }
                log("EROARE SCANARE: $why")
                scanning = false
                if (connState == 0) stopAll("Scanarea a eșuat.")
            }
        }
    }

    private fun nameOf(r: ScanResult): String =
        r.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
            ?: (try { r.device.name } catch (_: SecurityException) { null })?.takeIf { it.isNotBlank() }
            ?: "Dispozitiv necunoscut"

    private fun companyOf(r: ScanResult): String? {
        val m = r.scanRecord?.manufacturerSpecificData ?: return null
        if (m.size() == 0) return null
        val id = m.keyAt(0)
        return COMPANIES[id] ?: String.format(Locale.US, "ID 0x%04X", id)
    }

    private fun updateCount() { countText.text = "▸ DISPOZITIVE ÎN APROPIERE · ${found.size}" }

    private fun renderDevices() {
        updateCount()
        for ((addr, r) in found) {
            val c = cards.getOrPut(addr) { newCard(addr).also { deviceList.addView(it.root, lp(bottom = 8)) } }
            val conn = r.isConnectable
            c.name.text = nameOf(r)
            val company = companyOf(r)
            c.meta.text = "$addr · ${r.rssi} dBm" + (if (company != null) " · $company" else "")
            c.tag.text = when {
                addr == selected && connState == 2 -> "● CONNECTED"
                addr == selected && connState == 1 -> "◌ SE CONECTEAZĂ"
                conn -> "CONECTABIL"
                else -> "DOAR SEMNAL"
            }
            val tagColor = when {
                addr == selected && connState == 2 -> GREEN
                addr == selected && connState == 1 -> BLUE
                conn -> GREEN
                else -> 0xFF6F8F7C.toInt()
            }
            c.tag.setTextColor(tagColor)
            val strength = ((r.rssi + 100) / 65f).coerceIn(0.05f, 1f)
            (c.bar.layoutParams as LinearLayout.LayoutParams).weight = strength
            (c.rest.layoutParams as LinearLayout.LayoutParams).weight = 1f - strength
            c.bar.requestLayout()
            c.root.background = if (addr == selected) cardBg(if (connState == 2) GREEN else BLUE, 0xE6021A10.toInt()) else cardBg(0x4400FF66)
            c.root.alpha = if (conn || addr == selected) 1f else 0.6f
        }
    }

    private fun newCard(addr: String): Card {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12)) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val name = mono(15f, 0xFFE6FFEF.toInt(), true).apply { maxLines = 1 }
        val tag = mono(10f, GREEN, true)
        top.addView(name, LinearLayout.LayoutParams(0, -2, 1f)); top.addView(tag)
        val meta = mono(11f, DIM)
        val barRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val bar = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GREEN, BLUE)).apply { cornerRadius = dpf(3f) }
        }
        val rest = View(this)
        barRow.addView(bar, LinearLayout.LayoutParams(0, dp(4), 0.5f))
        barRow.addView(rest, LinearLayout.LayoutParams(0, dp(4), 0.5f))
        root.addView(top); root.addView(meta, lp(top = 3)); root.addView(barRow, lp(top = 8))
        root.setOnClickListener { found[addr]?.let { connect(it) } }
        root.alpha = 0f; root.translationX = dpf(40f)
        root.animate().alpha(1f).translationX(0f).setDuration(320).setInterpolator(DecelerateInterpolator()).start()
        return Card(root, name, meta, tag, bar, rest)
    }

    private fun connect(r: ScanResult) {
        val addr = r.device.address
        if (!r.isConnectable) { log("${nameOf(r)} doar transmite semnal și nu acceptă conexiuni."); toast("Dispozitivul nu acceptă conexiuni"); return }
        if (connState == 1) { log("O conexiune este deja în curs. Aștept rezultatul."); return }
        if (addr == selected && connState == 2) { log("Ești deja conectat la ${nameOf(r)}."); return }
        if (gatt != null) { log("Închid conexiunea anterioară cu $selectedName."); closeGatt() }
        if (scanning) { stopScan(); log("Opresc scanarea înainte de conectare.") }
        active = true
        selected = addr; selectedName = nameOf(r); connState = 1
        infoLines.clear(); infoPanel.visibility = View.GONE
        btn.mode = BluetoothButtonView.Mode.CONNECTING
        rain.intensity = 2f; rain.tint = 2
        setStatus("CONNECTING…", BLUE)
        hintText.text = "Mă conectez la $selectedName…\nApasă butonul ca să anulezi."
        log("Conectare GATT la $selectedName ($addr) · o singură încercare, timp maxim 15 s")
        gatt = r.device.connectGatt(this, false, gattCb, BluetoothDevice.TRANSPORT_LE)
        main.removeCallbacks(connectTimeout); main.postDelayed(connectTimeout, CONNECT_MS)
        renderDevices()
    }

    private val connectTimeout = Runnable {
        if (connState == 1) {
            log("Timp expirat (15 s): $selectedName nu a răspuns. Nu reîncerc automat.")
            closeGatt(); connState = 0
            setDisconnectedUi()
        }
    }

    private fun closeGatt() {
        main.removeCallbacks(connectTimeout)
        gatt?.let { g -> try { g.disconnect() } catch (_: Exception) {}; try { g.close() } catch (_: Exception) {} }
        gatt = null
        readQueue.clear()
    }

    private val gattCb = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            main.post {
                if (g != gatt) return@post
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    main.removeCallbacks(connectTimeout)
                    connState = 2
                    log("CONNECTED · $selectedName · descopăr serviciile…")
                    setConnectedUi()
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                    log("DISCONNECTED · $selectedName · ${gattStatus(status)}")
                    closeGatt(); connState = 0
                    setDisconnectedUi()
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            main.post {
                if (g != gatt) return@post
                if (status != BluetoothGatt.GATT_SUCCESS) { log("Descoperirea serviciilor a eșuat · ${gattStatus(status)}"); return@post }
                val services = g.services
                log("Servicii găsite: ${services.size}")
                infoLines.add("SERVICII GATT (${services.size}):")
                services.forEach { s ->
                    val short = s.uuid.toString().substring(4, 8)
                    val label = SERVICES[short] ?: if (s.uuid.toString().endsWith("-0000-1000-8000-00805f9b34fb")) "Standard" else "Personalizat"
                    infoLines.add(" • 0x${short.uppercase()}  $label  (${s.characteristics.size} caract.)")
                    log("  serviciu ${s.uuid} · $label")
                    s.characteristics.forEach { c ->
                        if (READS.containsKey(c.uuid) && c.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) readQueue.addLast(c)
                    }
                }
                renderInfo()
                readNext()
            }
        }

        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
            main.post { handleRead(g, c.uuid, value, status) }
        }

        @Deprecated("Android 12 și mai vechi")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (Build.VERSION.SDK_INT >= 33) return
            @Suppress("DEPRECATION") val v = c.value ?: ByteArray(0)
            main.post { handleRead(g, c.uuid, v, status) }
        }
    }

    private fun readNext() {
        val g = gatt ?: return
        val c = readQueue.removeFirstOrNull() ?: return
        val ok = try { g.readCharacteristic(c) } catch (_: Exception) { false }
        if (!ok) readNext()
    }

    private fun handleRead(g: BluetoothGatt, uuid: UUID, value: ByteArray, status: Int) {
        if (g != gatt) return
        val label = READS[uuid] ?: uuid.toString()
        if (status == BluetoothGatt.GATT_SUCCESS && value.isNotEmpty()) {
            val text = if (uuid == BATTERY) "${value[0].toInt() and 0xFF}%" else String(value, Charsets.UTF_8).trim { it <= ' ' }
            infoLines.add(0, "$label: $text")
            log("Citit $label: $text")
            renderInfo()
        } else log("Nu am putut citi $label · ${gattStatus(status)}")
        readNext()
    }

    private fun renderInfo() {
        infoPanel.visibility = View.VISIBLE
        infoPanel.text = "◆ $selectedName\n◆ ${selected ?: ""}\n\n" + infoLines.joinToString("\n")
    }

    private fun gattStatus(s: Int) = when (s) {
        0 -> "OK"
        8 -> "dispozitivul nu mai răspunde (timeout)"
        19 -> "dispozitivul a închis conexiunea"
        22 -> "conexiune închisă de telefon"
        62 -> "conexiunea nu s-a putut stabili"
        133 -> "eroare GATT 133 (dispozitivul e ocupat, prea departe sau refuză)"
        147 -> "timeout la conectare"
        else -> "cod $s"
    }

    private fun stopAll(reason: String) {
        main.removeCallbacks(scanTimeout)
        if (scanning) stopScan()
        if (gatt != null) { log("Deconectez de la $selectedName."); closeGatt() }
        connState = 0; active = false
        log("$reason Totul este oprit.")
        setDisconnectedUi()
    }

    // ----------------------------------------------------------- STARE UI

    private fun setStatus(text: String, color: Int) {
        statusText.text = text
        neon(statusText, color, 20f)
        statusText.scaleX = 0.8f; statusText.scaleY = 0.8f; statusText.alpha = 0.3f
        statusText.animate().scaleX(1f).scaleY(1f).alpha(1f).setInterpolator(OvershootInterpolator(2.5f)).setDuration(380).start()
    }

    private fun setConnectedUi() {
        btn.mode = BluetoothButtonView.Mode.CONNECTED
        rain.intensity = 1.5f; rain.tint = 1
        setStatus("CONNECTED", GREEN)
        hintText.text = "Conectat la $selectedName.\nApasă butonul ca să deconectezi."
        infoLines.clear(); renderInfo()
        btn.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        renderDevices()
    }

    private fun setDisconnectedUi() {
        if (scanning) {
            btn.mode = BluetoothButtonView.Mode.SCANNING; setStatus("SCANNING…", BLUE)
        } else {
            active = false
            btn.mode = BluetoothButtonView.Mode.IDLE
            rain.intensity = 1f; rain.tint = 0
            setStatus("DISCONNECTED", RED)
            hintText.text = "Apasă o dată ca să pornești scanarea BLE.\nApasă din nou ca să oprești scanarea și conexiunea."
        }
        selected = null
        renderDevices()
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    // ----------------------------------------------------- SISTEM ANDROID

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_PERMS) return
        if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            log("Permisiuni acordate."); startSession()
        } else {
            log("Permisiunile Bluetooth au fost refuzate. Le poți activa din Setări › Aplicații › BLE MATRIX.")
            toast("Fără permisiune nu pot scana")
        }
    }

    @Deprecated("API vechi, suficient aici")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_ENABLE) {
            if (resultCode == RESULT_OK) { log("Bluetooth pornit."); startSession() } else log("Bluetooth a rămas oprit.")
        }
    }

    private val btState = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                BluetoothAdapter.STATE_OFF -> {
                    log("Bluetooth a fost oprit din sistem.")
                    if (active || gatt != null) { scanning = false; stopAll("Bluetooth oprit.") }
                }
                BluetoothAdapter.STATE_ON -> log("Bluetooth a fost pornit din sistem.")
            }
        }
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        if (scanning) try { adapter?.bluetoothLeScanner?.stopScan(scanCb) } catch (_: Exception) {}
        closeGatt()
        try { unregisterReceiver(btState) } catch (_: Exception) {}
        super.onDestroy()
    }
}
