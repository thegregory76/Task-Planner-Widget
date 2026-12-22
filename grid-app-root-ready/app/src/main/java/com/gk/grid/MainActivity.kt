package com.gk.grid

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {
    private var tab = "grid"
    private var mode = 7
    private var off = 0
    private var placing = 0L
    private lateinit var body: LinearLayout
    private lateinit var nav: LinearLayout

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()
    private fun lp(w: Int, h: Int, wt: Float = 0f) = LinearLayout.LayoutParams(w, h, wt)
    private fun today() = Store.ymd(Calendar.getInstance())
    private fun fmt(d: String) = SimpleDateFormat("EEE d MMM", Locale.UK).format(Store.parse(d).time)
    private fun soft(c: Int) = Color.argb(45, Color.red(c), Color.green(c), Color.blue(c))
    private fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; isAllCaps = false; setOnClickListener { f() } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F4F4F1"))
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        nav = LinearLayout(this)
        for (t in listOf("grid", "week", "shelf")) {
            nav.addView(btn(t.replaceFirstChar { it.uppercase() }) { tab = t; placing = 0L; render() }, lp(0, -2, 1f))
        }
        val sv = ScrollView(this)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sv.addView(body)
        root.addView(nav)
        root.addView(sv, lp(-1, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        Store.load(this)
        render()
        Reminder.rescheduleAll(this)
    }

    private fun render() {
        body.removeAllViews()
        val names = listOf("grid", "week", "shelf")
        for (i in 0 until nav.childCount) nav.getChildAt(i).alpha = if (names[i] == tab) 1f else 0.5f
        when (tab) {
            "grid" -> grid()
            "week" -> week()
            else -> shelf()
        }
    }

    // ---------- GRID ----------
    private fun grid() {
        for (r in 0..1) {
            val row = LinearLayout(this)
            for (c in 0..1) {
                row.addView(cell(r * 2 + c), lp(0, -2, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            }
            body.addView(row)
        }
    }

    private fun cell(q: Int): View {
        val v = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            minimumHeight = dp(240)
            setBackgroundColor(Color.WHITE)
        }
        v.addView(View(this).apply { setBackgroundColor(Store.COL[q]) }, lp(-1, dp(5)))
        val h = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        h.addView(TextView(this).apply { text = Store.NAME[q] + "\n" + Store.HINT[q]; textSize = 12f }, lp(0, -2, 1f))
        h.addView(btn("+") { addDialog(q) }, lp(dp(48), dp(48)))
        v.addView(h)
        val ts = Store.tasks.filter { it.q == q && !it.shelf && !it.done }.sortedBy { if (it.d == "") "9" else it.d }
        for (t in ts) {
            v.addView(TextView(this).apply {
                text = t.t + (if (t.d != "") "\n" + fmt(t.d) else "")
                textSize = 14f
                setPadding(dp(6), dp(8), dp(6), dp(8))
                setBackgroundColor(soft(Store.COL[q]))
                if (t.d != "" && t.d < today()) setTextColor(Color.parseColor("#C0262B"))
                setOnClickListener { taskDialog(t) }
            }, lp(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) })
        }
        return v
    }

    private fun pickDate(cb: (String) -> Unit) {
        val c = Calendar.getInstance()
        DatePickerDialog(this, { _, y, m, d -> cb(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)) },
            c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun addDialog(q0: Int) {
        var q = q0
        var date = ""
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), 0) }
        val et = EditText(this).apply { hint = "What needs doing?" }
        val db = Button(this).apply { text = "Deadline: none (tap to set)"; isAllCaps = false }
        db.setOnClickListener { pickDate { d -> date = d; db.text = "Deadline: " + fmt(d) } }
        val chips = LinearLayout(this)
        val bs = List(4) { i ->
            Button(this).apply {
                text = Store.NAME[i]; isAllCaps = false
                setTextColor(Color.WHITE); setBackgroundColor(Store.COL[i])
                alpha = if (i == q) 1f else 0.35f
            }
        }
        bs.forEachIndexed { i, bt ->
            bt.setOnClickListener { q = i; bs.forEachIndexed { j, x -> x.alpha = if (j == q) 1f else 0.35f } }
            chips.addView(bt, lp(0, -2, 1f))
        }
        l.addView(et); l.addView(db); l.addView(chips)
        AlertDialog.Builder(this).setTitle("New task").setView(l)
            .setPositiveButton("Add") { _, _ ->
                val t = et.text.toString().trim()
                if (t.isNotEmpty()) {
                    Store.tasks.add(Task(System.currentTimeMillis(), t, q, date, false, false))
                    Store.save(this); render()
                }
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun taskDialog(t: Task) {
        val items = arrayOf("Plan it in the week", "Set deadline", "Done ✓", "Shelve it", "Delete")
        AlertDialog.Builder(this).setTitle(t.t).setItems(items) { _, i ->
            when (i) {
                0 -> { placing = t.id; tab = "week"; Store.save(this); render() }
                1 -> pickDate { d -> t.d = d; Store.save(this); render() }
                2 -> { t.done = true; Store.save(this); render() }
                3 -> { t.shelf = true; Store.save(this); render() }
                else -> { Store.tasks.remove(t); Store.save(this); render() }
            }
        }.show()
    }

    // ---------- WEEK ----------
    private fun week() {
        if (placing != 0L) {
            val t = Store.tasks.find { it.id == placing }
            val bar = LinearLayout(this).apply { setBackgroundColor(Color.parseColor("#1B1D21")); gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), 0, dp(4), 0) }
            bar.addView(TextView(this).apply { text = "Tap a block for: " + (t?.t ?: ""); setTextColor(Color.WHITE) }, lp(0, -2, 1f))
            bar.addView(btn("Cancel") { placing = 0L; render() })
            body.addView(bar, lp(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) })
        }
        val modes = LinearLayout(this)
        for ((n, label) in listOf(3 to "3 days", 7 to "Week", 14 to "14 days", 30 to "Month")) {
            modes.addView(btn(label) { mode = n; off = 0; render() }.apply { alpha = if (mode == n) 1f else 0.5f }, lp(0, -2, 1f))
        }
        body.addView(modes)
        val start = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, off * mode) }
        val nv = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        nv.addView(btn("‹") { off--; render() })
        nv.addView(TextView(this).apply { text = "From " + SimpleDateFormat("EEE d MMM", Locale.UK).format(start.time); gravity = Gravity.CENTER }, lp(0, -2, 1f))
        nv.addView(btn("›") { off++; render() })
        body.addView(nv)
        val days = (0 until mode).map { n -> (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, n) } }
        for (chunk in days.chunked(7)) body.addView(table(chunk), lp(-1, -2).apply { setMargins(0, dp(6), 0, dp(10)) })
    }

    private fun table(chunk: List<Calendar>): View {
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val hdr = LinearLayout(this)
        hdr.addView(TextView(this), lp(dp(34), -2))
        for (d in chunk) {
            hdr.addView(TextView(this).apply {
                text = SimpleDateFormat("EEE\nd", Locale.UK).format(d.time); gravity = Gravity.CENTER; textSize = 11f
                if (Store.ymd(d) == today()) setTextColor(Color.parseColor("#E5484D"))
            }, lp(0, -2, 1f))
        }
        t.addView(hdr)
        for (s in 0..3) {
            val row = LinearLayout(this)
            row.addView(TextView(this).apply { text = "${Store.BLOCKS[s].first}-${Store.BLOCKS[s].second}"; textSize = 9f; gravity = Gravity.CENTER }, lp(dp(34), -1))
            for (d in chunk) {
                val key = Store.ymd(d) + "|" + s
                val info = Store.info(key)
                row.addView(TextView(this).apply {
                    gravity = Gravity.CENTER
                    textSize = if (chunk.size > 4) 9f else 13f
                    maxLines = 3
                    ellipsize = TextUtils.TruncateAt.END
                    minHeight = dp(58)
                    setPadding(dp(2), dp(2), dp(2), dp(2))
                    if (info != null) { text = info.first; setTextColor(Color.WHITE); setBackgroundColor(info.second) }
                    else setBackgroundColor(Color.parseColor("#14000000"))
                    setOnClickListener { slotClick(key) }
                }, lp(0, -2, 1f).apply { setMargins(dp(1), dp(1), dp(1), dp(1)) })
            }
            t.addView(row)
        }
        return t
    }

    private fun slotClick(key: String) {
        if (placing != 0L) {
            Store.plan[key] = "t:$placing"; placing = 0L
            Store.save(this); render(); return
        }
        val p = key.split("|")
        val title = fmt(p[0]) + " · " + Store.BLOCKS[p[1].toInt()].first + "-" + Store.BLOCKS[p[1].toInt()].second
        val open = Store.tasks.filter { !it.done && !it.shelf }
        val items = (listOf("✎ Type a block…", "✕ Clear") + open.map { it.t }).toTypedArray()
        AlertDialog.Builder(this).setTitle(title).setItems(items) { _, i ->
            when (i) {
                0 -> textDialog(key)
                1 -> { Store.plan.remove(key); Store.save(this); render() }
                else -> { Store.plan[key] = "t:" + open[i - 2].id; Store.save(this); render() }
            }
        }.show()
    }

    private fun textDialog(key: String) {
        val et = EditText(this).apply { hint = "e.g. Lunch, Walk, Admin" }
        AlertDialog.Builder(this).setTitle("Block").setView(et)
            .setPositiveButton("Set") { _, _ ->
                val s = et.text.toString().trim()
                if (s.isNotEmpty()) { Store.plan[key] = "x:$s"; Store.save(this); render() }
            }.setNegativeButton("Cancel", null).show()
    }

    // ---------- SHELF ----------
    private fun shelf() {
        body.addView(TextView(this).apply {
            text = "Shelf: not lost, just not today. Things you accept you may never do."
            setPadding(dp(4), dp(10), dp(4), dp(10))
        })
        for (t in Store.tasks.filter { it.shelf }) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(soft(Store.COL[t.q])); setPadding(dp(8), dp(4), dp(4), dp(4)) }
            row.addView(TextView(this).apply { text = t.t; textSize = 15f }, lp(0, -2, 1f))
            row.addView(btn("Restore") { t.shelf = false; Store.save(this); render() })
            row.addView(btn("✕") { Store.tasks.remove(t); Store.save(this); render() })
            body.addView(row, lp(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) })
        }
    }
}
