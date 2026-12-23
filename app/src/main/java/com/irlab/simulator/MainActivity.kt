package com.irlab.simulator

import android.content.ContentValues
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.*
import android.provider.MediaStore
import android.text.*
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.drawToBitmap
import androidx.core.widget.doAfterTextChanged
import com.irlab.simulator.data.*
import java.io.File
import java.io.OutputStream
import java.util.Date
import kotlin.math.*

private const val UNKNOWN = "Unknown Sample"
private const val OTHER = "مادة أخرى (إدخال يدوي)…"

class MainActivity : AppCompatActivity() {
    private var power = false
    private var warm = false
    private var background = false
    private var inserted = false
    private var scanned = false
    private var peakSeen = false
    private var submitted = false
    private var busy = false
    private var mode = "free"
    private var level = "beg"
    private var current: String? = null     // training sample
    private var hidden: String? = null      // real identity of Unknown Sample
    private var lastSample = ""
    private var learnIndex = 0
    private var score = 0
    private var result = ""
    private var scanRes = 4
    private var scanCount = 16
    private var scanNoise = 3
    private val checked = mutableSetOf<String>()
    private var guess = 0

    private val handler = Handler(Looper.getMainLooper())
    private val view by lazy { findViewById<SpectrumView>(R.id.spectrum) }
    private val samples = DATA.keys.toList() + UNKNOWN + OTHER
    private val names = listOf("—") + DATA.keys

    private fun tv(id: Int) = findViewById<TextView>(id)
    private fun sp(id: Int) = findViewById<Spinner>(id)
    private fun btn(id: Int, f: () -> Unit) = findViewById<Button>(id).setOnClickListener { f() }
    private fun say(s: String) { tv(R.id.msg).text = s }
    private fun screen(s: String) { tv(R.id.screen).text = s }
    private fun choice(id: Int) = sp(id).selectedItem.toString()
    private fun adapter(items: List<String>) = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
    private fun fill(id: Int, items: List<String>, sel: Int = 0) { sp(id).adapter = adapter(items); sp(id).setSelection(sel) }
    private fun onSelect(s: Spinner, f: (Int) -> Unit) {
        s.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = f(pos)
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }
    private fun sampleKey(): String? = when {
        mode == "train" -> current
        lastSample == UNKNOWN -> hidden
        else -> lastSample
    }
    private fun peaksOf() = DATA[sampleKey()].orEmpty().sortedByDescending { it.wavenumber }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(R.layout.activity_main)
        fill(R.id.smp, samples)
        fill(R.id.meth, listOf("ATR", "KBr Pellet", "Liquid Film", "Gas Cell"))
        fill(R.id.scans, listOf("4", "16", "32", "64"), 1)
        fill(R.id.res, listOf("2", "4", "8", "16"), 1)
        fill(R.id.yax, listOf("Transmittance %", "Absorbance"))
        fill(R.id.cmp, names)
        lastSample = samples[0]
        state?.let { restore(it) }

        btn(R.id.bPower) { if (power) say("الجهاز يعمل بالفعل.") else { power = true; warmUp() } }
        btn(R.id.bBg) { backgroundScan() }
        btn(R.id.bIns) { insert() }
        btn(R.id.bScan) { startScan() }
        btn(R.id.mFree) { setMode("free") }
        btn(R.id.mLearn) { setMode("learn") }
        btn(R.id.mTrain) { setMode("train") }
        btn(R.id.bPk) { view.showPeaks = !view.showPeaks; view.invalidate() }
        btn(R.id.bPng) { savePng() }
        btn(R.id.bCsv) { exportCsv() }
        btn(R.id.bRep) { generateReport() }
        btn(R.id.bNext) { nextPeak() }
        onSelect(sp(R.id.smp)) { sampleChanged(samples[it]) }
        onSelect(sp(R.id.yax)) { redraw() }
        onSelect(sp(R.id.cmp)) { redraw() }
        listOf(R.id.wmax, R.id.wmin).forEach { findViewById<EditText>(it).doAfterTextChanged { redraw() } }
        view.onPeak = { select(it) }

        if (mode == "train") buildTraining()
        if (scanned) { view.spec = generateSpectrum(); table(); screen("Spectrum ready") }
        else if (inserted) screen("Sample loaded")
        else if (background) screen("Background OK")
        else if (warm) screen("READY\nBackground required")
        else if (power) warmUp()
        showBay(); renderSteps(); redraw()
        findViewById<View>(R.id.bNext).visibility = if (mode == "learn" && scanned) View.VISIBLE else View.GONE
        if (submitted) showResult()
    }

    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBooleanArray("flags", booleanArrayOf(power, warm, background, inserted, scanned, peakSeen, submitted))
        out.putStringArray("text", arrayOf(mode, level, current, hidden, lastSample, result))
        out.putIntArray("nums", intArrayOf(score, scanRes, scanCount, scanNoise, guess, learnIndex))
        out.putStringArray("checked", checked.toTypedArray())
    }

    private fun restore(b: Bundle) {
        val f = b.getBooleanArray("flags")!!
        power = f[0]; warm = f[1]; background = f[2]; inserted = f[3]; scanned = f[4]; peakSeen = f[5]; submitted = f[6]
        val t = b.getStringArray("text")!!
        mode = t[0]!!; level = t[1]!!; current = t[2]; hidden = t[3]; lastSample = t[4]!!; result = t[5]!!
        val n = b.getIntArray("nums")!!
        score = n[0]; scanRes = n[1]; scanCount = n[2]; scanNoise = n[3]; guess = n[4]; learnIndex = n[5]
        checked.addAll(b.getStringArray("checked")!!)
        sp(R.id.smp).setSelection(samples.indexOf(lastSample).coerceAtLeast(0))
    }

    // ---- device steps
    private fun renderSteps() {
        val n = when {
            !power -> 0; !warm -> 1; !background -> 2; !inserted -> 4; !scanned -> 7
            !peakSeen -> 12; !submitted -> 13; else -> 14
        }
        tv(R.id.steps).text = STEPS.mapIndexed { i, s -> (if (i < n) "✔" else if (i == n) "▶" else "○") + " ${i + 1}.$s" }.joinToString("  ")
    }

    private fun warmUp() {
        screen("Initializing...\nLaser He-Ne: warming")
        say("Step 2: انتظر تهيئة الجهاز (Warm-up).")
        renderSteps()
        animate(2000, { screen("Initializing... ${(it * 100).toInt()}%\nLaser He-Ne: stable") }) {
            warm = true
            screen("READY\nBackground required")
            say("الجهاز جاهز. Step 3: نفّذ Background Scan بدون عينة.")
            renderSteps()
        }
    }

    private fun animate(ms: Long, frame: (Float) -> Unit, end: () -> Unit) {
        val start = SystemClock.uptimeMillis()
        handler.post(object : Runnable {
            override fun run() {
                val f = ((SystemClock.uptimeMillis() - start).toFloat() / ms).coerceAtMost(1f)
                frame(f)
                if (f < 1f) handler.postDelayed(this, 30) else end()
            }
        })
    }

    private fun backgroundScan() {
        if (!warm) return say("شغّل الجهاز وانتظر التهيئة أولاً.")
        if (inserted) return say("أخرج العينة قبل Background (غيّر العينة).")
        if (busy) return
        lock(true)
        animate(900, { screen("Scanning background... ${(it * 100).toInt()}%") }) {
            lock(false)
            background = true
            screen("Background OK\nSelect and insert sample")
            say("تم قياس الخلفية. Step 4–5: اختر العينة ثم Insert Sample.")
            renderSteps()
        }
    }

    private fun insert() {
        if (!background) return say("لا يمكن إدخال العينة قبل Background Scan، لأنه يزيل أثر CO₂ والرطوبة.")
        inserted = true
        showBay()
        screen("Sample loaded")
        say("Step 6–7: اضبط Scans وResolution ثم Start Scan.")
        renderSteps()
    }

    private fun showBay() {
        tv(R.id.bay).text = if (!inserted) getString(R.string.bay_empty)
        else "Sample Compartment: ${if (mode == "train") UNKNOWN else lastSample} (${choice(R.id.meth)})"
    }

    private fun lock(v: Boolean) {
        busy = v
        listOf(R.id.bScan, R.id.bBg, R.id.bIns, R.id.smp, R.id.mFree, R.id.mLearn, R.id.mTrain)
            .forEach { findViewById<View>(it).isEnabled = !v }
    }

    private fun startScan() {
        if (!warm) return say("شغّل الجهاز أولاً.")
        if (!background) return say("نفّذ Background Scan أولاً.")
        if (!inserted) return say("أدخل العينة أولاً (Insert Sample).")
        if (busy) return
        lock(true)
        scanRes = choice(R.id.res).toInt()
        scanCount = choice(R.id.scans).toInt()
        scanNoise = findViewById<SeekBar>(R.id.noise).progress
        scanned = false
        view.spec = null
        say("Step 9: جاري المسح...")
        animate(1500, { screen("Scan ${(it * scanCount).toInt()}/$scanCount  Res $scanRes cm-1") }) { drawInterferogram() }
    }

    private fun drawInterferogram() {
        say("Step 10: Interferogram (مجال المسافة).")
        view.peaks = peaksOf()
        animate(1800, { view.interferogram = it; view.invalidate() }) { handler.postDelayed({ applyFFT() }, 600) }
    }

    // تمثيل تعليمي لتحويل فورييه: الطيف مولّد من جدول القمم
    private fun applyFFT() {
        say("Step 11: Fourier Transform: تحويل Interferogram إلى Spectrum.")
        screen("Applying FFT...")
        view.interferogram = -1f
        view.progress = 0f
        view.spec = generateSpectrum()
        redraw()
        animate(1000, { view.progress = it; view.invalidate() }) {
            lock(false)
            scanned = true
            screen("Spectrum ready")
            say("Step 12: الطيف جاهز. اضغط على القمم لتفسيرها (Step 13–14).")
            table(); renderSteps(); redraw()
            if (mode == "learn") { learnIndex = 0; findViewById<View>(R.id.bNext).visibility = View.VISIBLE }
        }
    }

    private fun generateSpectrum(): FloatArray {
        var seed = 7L
        val noise = scanNoise / 100f / sqrt(scanCount / 4f)
        val widen = 0.6f + 0.4f * max(1f, scanRes / 4f)
        val peaks = peaksOf()
        return FloatArray(1801) { i ->
            val w = 4000 - 2 * i
            var a = .01f
            peaks.forEach { a += it.intensity * exp(-((w - it.wavenumber) / (it.width * widen)).pow(2)) }
            seed = seed * 16807 % 2147483647
            max(0f, a + (seed / 2147483647f - .5f) * noise)
        }
    }

    private fun redraw() {
        val a = tv(R.id.wmax).text.toString().toIntOrNull()
        val b = tv(R.id.wmin).text.toString().toIntOrNull()
        if (a != null && b != null && a <= 4000 && b >= 400 && a - b >= 100) { view.wmax = a; view.wmin = b }
        else { view.wmax = 4000; view.wmin = 400 }
        view.transmittance = sp(R.id.yax).selectedItemPosition == 0
        view.peaks = peaksOf()
        val other = DATA[choice(R.id.cmp)]
        view.compare = if (other == null || !scanned || choice(R.id.cmp) == sampleKey()) null
        else FloatArray(1801) { i ->
            var v = .01f
            other.forEach { v += it.intensity * exp(-((4000 - 2 * i - it.wavenumber) / it.width).pow(2)) }
            v
        }
        view.invalidate()
    }

    private fun sampleChanged(name: String) {
        if (name == OTHER) return askName()
        if (name == UNKNOWN && hidden == null) hidden = LV.getValue("adv").random()
        if (name == lastSample) return
        lastSample = name
        if (name == UNKNOWN) hidden = LV.getValue("adv").random()
        reset()
    }

    private fun askName() {
        val input = EditText(this)
        AlertDialog.Builder(this).setTitle("اسم المادة").setView(input)
            .setPositiveButton("موافق") { _, _ ->
                val found = DATA.keys.indexOfFirst { it.equals(input.text.toString().trim(), true) }
                if (found < 0) say("لا تتوفر بيانات محاكاة لهذه المادة.")
                sp(R.id.smp).setSelection(if (found >= 0) found else samples.indexOf(lastSample))
            }
            .setOnCancelListener { sp(R.id.smp).setSelection(samples.indexOf(lastSample)) }
            .show()
    }

    private fun reset() {
        inserted = false; scanned = false; peakSeen = false; submitted = false
        view.spec = null; view.selected = null; view.interferogram = -1f; view.progress = 1f
        tv(R.id.info).setText(R.string.tap)
        findViewById<TableLayout>(R.id.ptab).removeAllViews()
        findViewById<View>(R.id.bNext).visibility = View.GONE
        showBay(); renderSteps(); redraw()
    }

    private fun setMode(m: String) {
        mode = m
        current = null
        findViewById<View>(R.id.train).visibility = View.GONE
        reset()
        if (m == "train") startTraining()
    }

    // ---- peaks
    private fun select(p: Peak?) {
        if (!scanned) return
        if (p == null) { tv(R.id.info).text = "لا توجد قمة قريبة. المس قرب الرقم المعروض."; return }
        view.selected = p
        view.invalidate()
        peakSeen = true
        tv(R.id.info).text = if (mode == "train" && !submitted) "${p.wavenumber} cm⁻¹ — التفسير يظهر بعد التقديم."
        else "${p.wavenumber} cm⁻¹ — ${p.description}\nالمجموعة المحتملة: ${p.group}\nنموذج تعليمي: لا يُعتمد على قمة واحدة."
        renderSteps()
    }

    private fun nextPeak() {
        val p = peaksOf()
        if (p.isEmpty()) { tv(R.id.info).text = EXTRA[sampleKey()] ?: "لا قمم." ; return }
        select(p[learnIndex++ % p.size])
    }

    private fun table() {
        val table = findViewById<TableLayout>(R.id.ptab)
        table.removeAllViews()
        fun row(vararg cells: String) = table.addView(TableRow(this).apply {
            cells.forEach { s -> addView(TextView(context).apply { text = s; setPadding(8, 8, 8, 8) }) }
        })
        if (mode == "train" && !submitted) return row("", "يُخفى الجدول حتى تقدم إجابتك.")
        row("cm⁻¹", "المجموعة", "التفسير")
        peaksOf().forEach { row(it.wavenumber.toString(), it.group, it.description) }
        if (peaksOf().isEmpty()) row("—", "—", EXTRA[sampleKey()] ?: "لا قمم")
    }

    // ---- training
    private fun startTraining() {
        current = LV.getValue(level).random()
        checked.clear(); guess = 0; result = ""
        reset()
        buildTraining()
        say("عينة مجهولة جاهزة. ابدأ.")
    }

    private fun buildTraining() {
        val box = findViewById<LinearLayout>(R.id.train)
        box.removeAllViews()
        box.visibility = View.VISIBLE
        val levels = listOf("beg", "int", "adv")
        val lv = Spinner(this)
        lv.adapter = adapter(levels.map { "$it (${LV.getValue(it).size} عينات)" })
        lv.setSelection(levels.indexOf(level))
        onSelect(lv) { level = levels[it] }
        box.addView(lv)
        box.addView(Button(this).apply { text = "عينة مجهولة جديدة"; setOnClickListener { if (!busy) startTraining() } })
        GROUPS.forEach { g ->
            box.addView(CheckBox(this).apply {
                text = g; isChecked = g in checked
                setOnCheckedChangeListener { _, on -> if (on) checked.add(g) else checked.remove(g) }
            })
        }
        val gn = Spinner(this)
        gn.adapter = adapter(names)
        gn.setSelection(guess)
        onSelect(gn) { guess = it }
        box.addView(gn)
        box.addView(Button(this).apply { text = "تقديم التحليل"; setOnClickListener { submitTraining() } })
        box.addView(TextView(this).apply { tag = "result" })
    }

    private fun submitTraining() {
        if (!scanned) return say("أنهِ المسح أولاً.")
        val truth = peaksOf().map { it.group }.distinct()
        val ok = checked.count { it in truth }
        val bad = checked.size - ok
        val right = names[guess] == current
        score = (100 * (ok - bad * .5 + if (right) 1 else 0) / (truth.size + 1)).roundToInt().coerceAtLeast(0)
        result = "المادة: $current ${if (right) "✔ اسمك صحيح" else "✘ اسمك غير صحيح"}\n" +
            "مجموعات صحيحة: $ok / ${truth.size}، خاطئة: $bad\n" +
            "المجموعات الصحيحة: ${truth.joinToString("، ").ifEmpty { "لا يوجد" }}\nالدرجة: $score%"
        submitted = true
        peakSeen = true
        showResult(); table(); renderSteps()
    }

    private fun showResult() {
        findViewById<LinearLayout>(R.id.train).findViewWithTag<TextView>("result")?.text = result
    }

    // ---- export
    private fun save(name: String, mime: String, write: (OutputStream) -> Unit) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val image = mime.startsWith("image")
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, if (image) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS)
                }
                val base = if (image) MediaStore.Images.Media.EXTERNAL_CONTENT_URI else MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val uri = contentResolver.insert(base, values) ?: error("insert failed")
                contentResolver.openOutputStream(uri)!!.use(write)
                say("تم الحفظ في ${if (image) "Pictures" else "Downloads"}: $name")
            } else {
                val file = File(getExternalFilesDir(null), name)
                file.outputStream().use(write)
                say("تم الحفظ: ${file.absolutePath}")
            }
        } catch (e: Exception) {
            say("تعذر الحفظ: ${e.message}")
        }
    }

    private fun savePng() {
        if (!scanned) return say("لا يوجد طيف بعد.")
        val bitmap = view.drawToBitmap()
        save("IR_${System.currentTimeMillis()}.png", "image/png") { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun exportCsv() {
        val data = view.spec
        if (!scanned || data == null) return say("لا توجد بيانات.")
        val t = view.transmittance
        val csv = buildString {
            appendLine("Wavenumber_cm-1," + if (t) "Transmittance_pct" else "Absorbance")
            data.forEachIndexed { i, a -> appendLine("${4000 - 2 * i},${if (t) 100f * 10f.pow(-a) else a}") }
        }
        save("IR_${System.currentTimeMillis()}.csv", "text/csv") { it.write(csv.toByteArray()) }
    }

    private fun generateReport() {
        if (!scanned) return say("أنهِ المسح أولاً لإنشاء التقرير.")
        if (mode == "train" && !submitted) return say("قدّم تحليلك أولاً.")
        val pdf = PdfDocument()
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        var number = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, number).create())
        var y = 30f
        fun room(h: Float) {
            if (y + h <= 812) return
            pdf.finishPage(page)
            page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, ++number).create())
            y = 30f
        }
        fun write(s: String) {
            val layout = StaticLayout.Builder.obtain(s, 0, s.length, paint, 535)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL).build()
            room(layout.height.toFloat())
            page.canvas.save()
            page.canvas.translate(30f, y)
            layout.draw(page.canvas)
            page.canvas.restore()
            y += layout.height + 6
        }
        val name = if (mode == "train" || lastSample == UNKNOWN) "${sampleKey()} (مجهولة)" else lastSample
        write("تقرير مختبر IR (محاكاة تعليمية)\nعمل الطالب رشاد المصعبي\nالتاريخ: ${Date()}")
        write("العينة: $name\nالطريقة: ${choice(R.id.meth)}\nScans: $scanCount | Resolution: $scanRes cm⁻¹ | Noise: $scanNoise\nالمدى: ${view.wmax}–${view.wmin} cm⁻¹")
        val bitmap = view.drawToBitmap()
        val h = min(360f, 535f * bitmap.height / bitmap.width)
        val w = h * bitmap.width / bitmap.height
        room(h)
        page.canvas.drawBitmap(bitmap, null, RectF(30f, y, 30f + w, y + h), null)
        y += h + 12
        peaksOf().forEach { write("${it.wavenumber} cm⁻¹ | ${it.group} | ${it.description}") }
        if (peaksOf().isEmpty()) write(EXTRA[sampleKey()] ?: "لا قمم")
        if (mode == "train") write("درجة التدريب: $score%")
        write("ملاحظة: بيانات محاكاة وليست قياساً حقيقياً.")
        pdf.finishPage(page)
        save("IR_Report_${System.currentTimeMillis()}.pdf", "application/pdf") { pdf.writeTo(it) }
        pdf.close()
    }
}