package com.ferdifir.linktok

import android.content.*
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import androidx.viewpager.widget.ViewPager
import androidx.viewpager.widget.PagerAdapter
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class HomeActivity : AppCompatActivity() {
    private lateinit var page: LinearLayout
    private lateinit var nav: LinearLayout
    private lateinit var scroll: ScrollView
    private var section = 0
    private var tab = 0
    private var metric = 0
    private val purple by lazy { getColor(R.color.accent_strong) }
    private val ink by lazy { getColor(R.color.text) }
    private val white = -1
    private val soft by lazy { getColor(R.color.surface_2) }
    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = show(0)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        demo = state?.getBoolean("preview") == true && applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        slide = state?.getInt("slide") ?: 0
        coverId = state?.getString("coverId")
        section = state?.getInt("section") ?: 0
        tab = state?.getInt("tab") ?: 0
        metric = state?.getInt("metric") ?: 0
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Padding 16dp untuk konten + 8dp ekstra di tiap sisi sebagai ruang shadow kartu.
            setPadding(dp(24), dp(16), dp(24), dp(24))
            clipToPadding = false
            clipChildren = false
        }
        scroll = ScrollView(this).apply {
            // Tinggi MATCH_PARENT supaya isFillViewport memberi page tinggi viewport
            // penuh dan layout_weight (mis. form login) bisa menengahkan konten.
            addView(page, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT))
            isVerticalScrollBarEnabled = false
            // Agar page bisa mengisi tinggi viewport dan menengahkan konten (form login).
            isFillViewport = true
            // Shadow kartu (elevation) tergambar di luar batas view; tanpa ini
            // ScrollView memotongnya sehingga tepi kartu tampak terpotong rata.
            clipToPadding = false
            clipChildren = false
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        nav = LinearLayout(this).apply { setBackgroundColor(white); elevation = dp(8).toFloat(); pad(6) }
        root.addView(nav, -1, -2)
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        onBackPressedDispatcher.addCallback(this, back)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBoolean("preview", demo)
        out.putInt("slide", slide)
        out.putString("coverId", coverId)
        out.putInt("section", section)
        out.putInt("tab", tab)
        out.putInt("metric", metric)
    }

    override fun onResume() {
        super.onResume()
        show(section)
    }

    private fun dp(n: Int) = (resources.displayMetrics.density * n).toInt()
    private fun View.pad(n: Int) = setPadding(dp(n), dp(n), dp(n), dp(n))
    private fun rounded(color: Int, gradient: Boolean = false) = GradientDrawable().apply {
        cornerRadius = dp(18).toFloat()
        if (gradient) {
            orientation = GradientDrawable.Orientation.TL_BR
            colors = intArrayOf(0xffa53af4.toInt(), 0xff5121ce.toInt(), 0xff35139a.toInt())
        } else setColor(color)
    }

    private fun LinearLayout.block(hero: Boolean = false, build: LinearLayout.() -> Unit) {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            pad(16)
            background = rounded(white, hero)
            elevation = dp(3).toFloat()
            // Anak ber-elevation (mis. choices/tombol) tidak boleh terpotong tepi kartu.
            clipChildren = false
            clipToPadding = false
        }
        addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
        card.build()
    }

    private fun LinearLayout.label(value: String, size: Int = 14, color: Int = ink, bold: Boolean = false) =
        TextView(context).also {
            it.text = value
            it.textSize = size.toFloat()
            it.setTextColor(color)
            if (bold) it.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            it.setPadding(0, dp(3), 0, dp(7))
            addView(it, -1, -2)
        }

    private fun LinearLayout.action(name: String, primary: Boolean = false, click: () -> Unit) {
        label(name, 15, if (primary) white else purple, true).apply {
            gravity = Gravity.CENTER
            background = rounded(if (primary) purple else soft, primary)
            minimumHeight = dp(48)
            pad(10)
            // Jarak antar tombol supaya background rounded tidak saling menempel.
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
            setOnClickListener { click() }
        }
    }

    private fun LinearLayout.choices(names: List<String>, selected: Int, icons: List<Int> = emptyList(),
                                     choose: (Int) -> Unit) {
        val row = LinearLayout(context)
        addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        names.forEachIndexed { i, name ->
            val iconId = icons.getOrNull(i)
            val tint = if (selected >= 0 && selected != i) ink else purple
            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(2), 0, dp(2), 0) }
                minimumHeight = if (selected == -1 && iconId != null) dp(76) else dp(48)
                pad(6)
                background = rounded(if (selected == i) soft else white)
                isSelected = selected == i
                if (selected == -1 && iconId != null) elevation = dp(2).toFloat()
                setOnClickListener { choose(i) }
            }
            if (iconId != null) {
                val icon = context.getDrawable(iconId)?.mutate()
                icon?.setTint(tint)
                cell.addView(ImageView(context).apply {
                    setImageDrawable(icon)
                    contentDescription = null
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { bottomMargin = dp(3) }
                })
            }
            cell.addView(TextView(context).apply {
                text = name
                textSize = 12f
                setTextColor(if (selected == i) purple else ink)
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(-2, -2)
            })
            row.addView(cell)
        }
    }

    private fun show(index: Int) {
        if (section != index) scroll.scrollTo(0, 0)
        if (index != 3) demo = false
        section = index
        back.isEnabled = index != 0
        appCount = null
        page.removeAllViews()
        page.gravity = Gravity.TOP or Gravity.START
        nav.removeAllViews()
        nav.choices(listOf("Beranda", "Scene", "Alert", "Profil"), index,
            listOf(R.drawable.ic_profile_home, R.drawable.ic_gallery, R.drawable.ic_bell, R.drawable.ic_profile_user), ::show)
        when (index) {
            0 -> home()
            1 -> scenes()
            2 -> alerts()
            3 -> profile()
        }
    }

    private fun live(scene: Boolean = false) {
        startActivity(Intent(this, MainActivity::class.java).putExtra("scenes", scene))
    }

    private fun open(path: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://linkgo.my.id/$path")))
        } catch (_: ActivityNotFoundException) {
            toast("Browser tidak tersedia")
        }
    }

    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_SHORT).show()

    private var slide = 0
    private var coverId: String? = null
    private val picker = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        val id = coverId
        if (uri != null && id != null) SceneCover.save(this, id, uri) { ok ->
            if (!isDestroyed && !isFinishing) {
                if (!ok) toast("Gambar tidak dapat dibaca")
                if (section == 1) show(1)
            }
        }
    }

    private fun hero(i: Int): LinearLayout {
        val titles = listOf(if (OverlayService.running) "Live sedang berjalan" else "Buat Live Interaktif\ndi TikTok & Lainnya",
            "Alert Pack\nInteraktif", "Scene HTML\nMilikmu")
        val body = listOf("Jalankan scene HTML dan atur interaksi penonton.",
            "Tampilkan notifikasi untuk like, gift, dan follow.", "Susun tampilan live dengan template dan aset sendiri.")
        val actions = listOf(if (OverlayService.running) "Kelola Live" else "Buat Live Sekarang", "Atur Alert Pack", "Pilih Scene")
        val art = listOf(R.drawable.art_live, R.drawable.art_gift, R.drawable.art_scene)
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(purple, true).apply {
                if (i == 0) colors = intArrayOf(0xff9438e3.toInt(), 0xff6834d9.toInt(), 0xffd178fb.toInt())
                if (i == 2) colors = intArrayOf(0xff234ec1.toInt(), 0xff4734c9.toInt(), 0xff7330de.toInt())
            }
            pad(14)
        }
        val copy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            label(titles[i], 19, white, true)
            label(body[i], 13, white)
            label(actions[i] + "  →", 13, purple, true).apply {
                background = rounded(white)
                gravity = Gravity.CENTER
                minimumHeight = dp(44)
                pad(6)
                setOnClickListener {
                    when (i) {
                        0 -> live()
                        1 -> startActivity(Intent(context, AlertPackActivity::class.java))
                        else -> show(1)
                    }
                }
            }
        }
        row.addView(copy, LinearLayout.LayoutParams(0, -2, 0.61f))
        row.addView(ImageView(this).apply { setImageResource(art[i]) }, LinearLayout.LayoutParams(0, dp(146), 0.39f))
        return row
    }

    private fun LinearLayout.carousel() {
        val cards = (0..2).map { hero(it) }
        val dots = LinearLayout(context).apply { gravity = Gravity.CENTER }
        val pager = object : ViewPager(context) {
            override fun onMeasure(w: Int, h: Int) {
                cards.forEach { it.measure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)) }
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(cards.maxOf { it.measuredHeight }, MeasureSpec.EXACTLY))
            }
        }
        pager.adapter = object : PagerAdapter() {
            override fun getCount() = cards.size
            override fun isViewFromObject(view: View, obj: Any) = view === obj
            override fun instantiateItem(container: ViewGroup, position: Int): Any =
                cards[position].also { container.addView(it) }
            override fun destroyItem(container: ViewGroup, position: Int, obj: Any) = container.removeView(obj as View)
        }
        cards.indices.forEach { i ->
            dots.addView(TextView(context).apply {
                text = "●"
                gravity = Gravity.CENTER
                contentDescription = "Banner ${i + 1}"
                setOnClickListener { pager.currentItem = i }
            }, dp(23), dp(30))
        }
        fun select(i: Int) {
            slide = i
            cards.indices.forEach { n ->
                (dots.getChildAt(n) as TextView).setTextColor(if (i == n) purple else 0xffc6bce0.toInt())
            }
        }
        pager.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) = select(position)
        })
        pager.pageMargin = dp(8)
        pager.setCurrentItem(slide, false)
        select(slide)
        addView(pager, -1, -2)
        addView(dots, -1, -2)
    }

    private fun LinearLayout.header() {
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(ImageView(context).apply { setImageResource(R.drawable.brand_mark) }, dp(45), dp(48))
        val title = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            label("LinkTok", 25, ink, true).setPadding(dp(6), 0, 0, 0)
            label("Live Interaktif untuk TikTok", 11).setPadding(dp(6), 0, 0, 0)
        }
        row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        addView(row, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(14) })
    }

    private fun home() = with(page) {
        header()
        carousel()
        choices(listOf("Scene Saya", "Alert Pack", "Template", "Panduan"), -1,
            listOf(R.drawable.ic_gallery, R.drawable.ic_bell, R.drawable.ic_gallery, R.drawable.ic_chat)) {
            when (it) {
                0 -> show(1)
                1 -> show(2)
                2 -> template()
                else -> AlertDialog.Builder(context).setTitle("Panduan live")
                    .setMessage("1. Pilih scene HTML dari Scene Saya.\n\n2. Buka Mulai Live lalu pilih TikTok atau SociaBuzz. Coba mode simulasi untuk menguji TikTok.\n\n3. Pilih Overlay untuk popup atau WebSocket untuk scene. Berikan izin yang diminta lalu mulai live.")
                    .setPositiveButton("Mengerti", null).show()
            }
        }
        block {
            label("Statistik Live, 7 hari", 17, ink, true)
            val week = listOf("room", "like", "gift").map { LiveStats.week(context, it) }
            choices(listOf("Puncak\n${week[0].maxOrNull()}", "Like\n${week[1].sum()}", "Gift\n${week[2].sum()}"), metric) {
                metric = it
                show(0)
            }
            label(listOf("Puncak penonton per hari", "Like per hari", "Gift per hari")[metric], 12)
            addView(WeekChart(context, week[metric]), -1, dp(96))
        }
    }

    private fun template() {
        AlertDialog.Builder(this).setTitle("Live Pulse")
            .setMessage("Kartu ungu dengan penghitung like dan interaksi terbaru. Gunakan mode WebSocket atau Keduanya.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Buat scene") { _, _ ->
                if (OverlayService.running) return@setPositiveButton toast("Hentikan live dahulu")
                val html = assets.open("templates/pulse.html").bufferedReader().use { it.readText() }
                SceneStore.create(this, "Live Pulse")
                SceneStore.writeText(this, SceneStore.MAIN_FILE, html)
                    .onFailure { toast("Gagal menyimpan template") }
                show(1)
            }.show()
    }

    private fun scenes() = with(page) {
        label("Scene Saya", 26, ink, true)
        label("Setiap scene memiliki HTML dan folder aset sendiri.")
        block {
            action("Gunakan template Live Pulse") { template() }
            action("＋  Scene baru", true) {
                if (OverlayService.running) return@action toast("Hentikan live sebelum mengganti scene")
                val input = EditText(context).apply { hint = "Nama scene"; isSingleLine = true }
                AlertDialog.Builder(context).setTitle("Buat scene").setView(input)
                    .setPositiveButton("Buat") { _, _ ->
                        val name = input.text.toString().trim()
                        if (name.isEmpty()) toast("Nama diperlukan")
                        else if (!OverlayService.running) {
                            SceneStore.create(context, name)
                            show(1)
                        }
                    }.setNegativeButton("Batal", null).show()
            }
        }
        SceneStore.projects(context).forEach { (id, name) ->
            block {
                val active = id == SceneStore.active(context)
                val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
                val image = ImageView(context).apply {
                    background = rounded(soft)
                    clipToOutline = true
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    contentDescription = "Sampul $name"
                }
                row.addView(image, dp(92), dp(78))
                val details = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    pad(10)
                    label(if (active) "✓  $name" else name, 17, if (active) purple else ink, true)
                }
                val info = details.label("", 12)
                SceneCover.bind(image, id) { info.text = it }
                row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
                addView(row, -1, -2)
                action("Pilih gambar sampul") {
                    coverId = id
                    picker.launch("image/*")
                }
                if (active) {
                    label(if (SceneStore.exists(context)) "Aktif dengan ${SceneStore.assetCount(context)} aset" else "Aktif tetapi belum ada HTML")
                    action("Impor HTML & kelola aset") { live(true) }
                    action("Buka editor") { startActivity(Intent(context, SceneEditorActivity::class.java)) }
                    action("Mulai Live", true) { live() }
                } else {
                    action("Pilih scene") {
                        if (OverlayService.running) toast("Hentikan live sebelum mengganti scene")
                        else {
                            SceneStore.select(context, id)
                            show(1)
                        }
                    }
                }
            }
        }
    }

    private fun alerts() = with(page) {
        label("Alert Pack", 26, ink, true)
        addView(hero(1), LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(14) })
        block {
            label("Daftar Alert", 18, ink, true)
            label("Follow, gift, like, komentar, share, join dan jumlah penonton.")
            action("Atur per event") {
                startActivity(Intent(context, AlertPackActivity::class.java).putExtra("events", true))
            }
        }
        block {
            label("Riwayat alert", 18, ink, true)
            val entries = AlertHistory.read(context)
            if (entries.isEmpty()) label("Belum ada popup yang ditampilkan.")
            entries.forEach { label(it) }
        }
    }

    private fun accountTask(message: String, operation: () -> Unit) {
        val progress = AlertDialog.Builder(this).setMessage("Menghubungkan ke Supabase…")
            .setCancelable(false).show()
        val number = ++requestNumber
        accountWorker.execute {
            val result = runCatching(operation)
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                progress.dismiss()
                // Hanya tanggapi bila tidak ada operasi akun lain yang lebih baru.
                if (number != requestNumber) return@runOnUiThread
                dashboard = null
                dashboardError = null
                requestedOwner = null
                loading = false
                dashboardNumber++
                val error = result.exceptionOrNull()
                toast(when (error) {
                    null -> message
                    is ProfileAuth.Failure -> error.message.orEmpty()
                    else -> "Gagal menghubungi Supabase. Periksa koneksi dan coba lagi."
                })
                show(section)
            }
        }
    }

    private var demo = false
    private val previewAccount = ProfileAuth.User("preview", "ferdi@example.com", "Ferdi Firmansyah", "23 Desember 2026")
    private val previewData by lazy {
        LinkGoProfile("preview", listOf(
            "LinkFishing" to "Pemancingan interaktif",
            "LinkChaos Drive" to "Balapan interaktif",
            "Rara Mart" to "Warung interaktif"
        ).map { (title, category) ->
            LinkGoProfile.App(title, "", category, "", false, null, null)
        }, LinkGoProfile.Affiliate(125000, 8, "FRED", emptyList(), emptyList()))
    }

    private fun LinearLayout.row(gap: Int = 0, build: LinearLayout.() -> Unit): LinearLayout {
        val line = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        addView(line, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(gap) })
        line.build()
        return line
    }

    private fun View.flex() {
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
    }

    private fun LinearLayout.stack(build: LinearLayout.() -> Unit) {
        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        addView(column)
        column.flex()
        column.build()
    }

    private fun TextView.glyph(id: Int, color: Int = purple, size: Int = 20) {
        val image = context.getDrawable(id)?.mutate()
        image?.setTint(color)
        image?.setBounds(0, 0, dp(size), dp(size))
        setCompoundDrawablesRelative(image, null, null, null)
        compoundDrawablePadding = dp(7)
    }

    private fun LinearLayout.iconButton(id: Int, title: String, color: Int = purple, click: () -> Unit) =
        ImageButton(context).apply {
            background = rounded(white).apply { cornerRadius = dp(10).toFloat() }
            setImageResource(id)
            setColorFilter(color)
            contentDescription = title
            setOnClickListener { click() }
            // Jarak kecil supaya tombol ikon berurutan tidak menempel.
            val params = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(6) }
            this@iconButton.addView(this, params)
        }

    private fun LinearLayout.field(title: String, password: Boolean = false): EditText {
        label(title, 13, ink, true)
        val edit = EditText(context).apply {
            isSingleLine = true
            isSaveEnabled = !password
            setTextColor(ink)
            textSize = 15f
            background = null
            pad(10)
            minimumHeight = dp(48)
            if (password) inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            if (demo) {
                if (password) setText("contoh123")
                isEnabled = false
                setTextColor(ink)
            }
        }
        row(12) {
            background = rounded(soft).apply {
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), 0xffc6afea.toInt())
            }
            addView(edit)
            edit.flex()
            if (password) {
                val eye = iconButton(R.drawable.ic_profile_eye, "Tampilkan kata sandi", ink) {}
                eye.background = null
                eye.setOnClickListener {
                    val reveal = edit.transformationMethod != null
                    edit.transformationMethod = if (reveal) null else android.text.method.PasswordTransformationMethod.getInstance()
                    edit.setSelection(edit.length())
                    eye.contentDescription = if (reveal) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                    eye.setImageResource(if (reveal) R.drawable.ic_profile_hide else R.drawable.ic_profile_eye)
                }
            }
        }
        return edit
    }

    private fun LinearLayout.profileTitle() {
        row(8) {
            addView(ImageView(context).apply { setImageResource(R.drawable.brand_mark) }, dp(34), dp(34))
            label(" Profil", 25, ink, true).flex()
        }
        if (demo) action("Pratinjau data contoh, kembali ke login") {
            demo = false
            show(3)
        }
    }

    private fun LinearLayout.profileTabs() {
        row(16) {
            pad(5)
            background = rounded(white)
            elevation = dp(4).toFloat()
            listOf("Aplikasi", "Affiliate", "Akun").forEachIndexed { i, title ->
                label(title, 14, if (i == tab) white else ink, true).apply {
                    flex()
                    gravity = Gravity.CENTER
                    minimumHeight = dp(48)
                    pad(4)
                    isSelected = tab == i
                    if (isSelected) background = rounded(purple, true)
                    setOnClickListener {
                        if (tab != i) {
                            tab = i
                            scroll.scrollTo(0, 0)
                            show(3)
                        }
                    }
                }
            }
        }
    }

    private fun LinearLayout.accountHeader(data: LinkGoProfile?) {
        val account = if (demo) previewAccount else ProfileAuth.user
        if (account == null) block {
            label("Masuk ke LinkTok", 19, ink, true).gravity = Gravity.CENTER
            label("Gunakan akun Supabase LinkTok. Sesi disimpan selama proses aplikasi aktif.", 13)
                .apply { gravity = Gravity.CENTER }
            val email = field("Email").apply {
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            }
            val password = field("Kata sandi", true)
            action("Masuk", true) {
                val address = email.text.toString().trim()
                val secret = password.text.toString()
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches() || secret.isEmpty())
                    return@action toast("Masukkan email dan kata sandi")
                password.text.clear()
                accountTask("Berhasil masuk") { ProfileAuth.login(address, secret) }
            }
            if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                action("Pratinjau profil tanpa login") {
                    demo = true
                    tab = 0
                    show(3)
                }
            }
        } else block {
            row(12) {
                label(account.initials, 21, white, true).apply {
                    background = rounded(purple, true).apply { cornerRadius = dp(31).toFloat() }
                    layoutParams = LinearLayout.LayoutParams(dp(62), dp(62)).apply { marginEnd = dp(14) }
                    pad(0)
                    gravity = Gravity.CENTER
                }
                stack {
                    label(account.name, 20, ink, true)
                    label(account.email, 14, getColor(R.color.text_dim))
                }
            }
            addView(View(context).apply { setBackgroundColor(getColor(R.color.outline)) }, -1, dp(1))
            row {
                stack {
                    label("Bergabung", 12, getColor(R.color.text_dim))
                    label(account.joined, 14, ink, true)
                }
                addView(View(context).apply { setBackgroundColor(getColor(R.color.outline)) }, dp(1), dp(32))
                stack {
                    setPadding(dp(16), 0, 0, 0)
                    label("Aplikasi", 12, getColor(R.color.text_dim))
                    appCount = label(data?.apps?.size?.toString() ?: "—", 14, ink, true)
                }
            }
        }
    }

    private fun LinearLayout.accountEditor() {
        val account = if (demo) previewAccount else ProfileAuth.user ?: return
        block {
            label("Nama tampilan", 18, ink, true).glyph(R.drawable.ic_profile_user)
            val name = field("Nama").apply { setText(account.name) }
            action("Simpan nama", true) {
                if (demo) return@action toast("Pratinjau saja")
                val value = name.text.toString().trim()
                if (value.length !in 1..80) return@action toast("Nama harus 1–80 karakter")
                accountTask("Nama tersimpan") { ProfileAuth.rename(value) }
            }
        }
        block {
            label("Ganti kata sandi", 18, ink, true).glyph(R.drawable.ic_profile_lock)
            val before = field("Kata sandi saat ini", true)
            val after = field("Kata sandi baru", true)
            val repeat = field("Ulangi kata sandi baru", true)
            label("Minimal 8 karakter, berisi huruf dan angka.", 12)
            action("Simpan kata sandi", true) {
                if (demo) return@action toast("Pratinjau saja")
                val old = before.text.toString()
                val new = after.text.toString()
                if (old.isEmpty() || new.length < 8 || new.none { it.isLetter() } || new.none { it.isDigit() })
                    return@action toast("Periksa persyaratan kata sandi")
                if (new != repeat.text.toString()) return@action toast("Kata sandi baru tidak sama")
                listOf(before, after, repeat).forEach { it.text.clear() }
                accountTask("Kata sandi diperbarui") { ProfileAuth.changePassword(old, new) }
            }
        }
    }

    companion object {
        private val accountWorker = java.util.concurrent.Executors.newSingleThreadExecutor()
    }

    private var appCount: TextView? = null
    private var dashboard: LinkGoProfile? = null
    private var requestedOwner: String? = null
    private var loading = false
    private var dashboardError: String? = null
    private var requestNumber = 0
    private var dashboardNumber = 0

    private fun loadDashboard(owner: String) {
        val number = ++dashboardNumber
        requestedOwner = owner
        loading = true
        dashboardError = null
        accountWorker.execute {
            val result = runCatching { ProfileAuth.dashboard(owner) }
            runOnUiThread {
                if (isDestroyed || isFinishing || dashboardNumber != number || ProfileAuth.user?.id != owner)
                    return@runOnUiThread
                dashboard = result.getOrNull()
                dashboardError = result.exceptionOrNull()
                    ?.let { (it as? ProfileAuth.Failure)?.message }
                    ?: result.exceptionOrNull()?.let { "Gagal menghubungi layanan akun." }
                loading = false
                // Sesi bisa gugur saat refresh token ditolak; tampilkan form login lagi.
                if (ProfileAuth.user == null) {
                    dashboard = null
                    requestedOwner = null
                    show(3)
                    return@runOnUiThread
                }
                if (section == 3 && tab != 2) show(3)
                else if (section == 3) appCount?.text = dashboard?.apps?.size?.toString() ?: "—"
            }
        }
    }

    private fun LinearLayout.webFallback() = block {
        label(if (tab == 0) "Aplikasi saya" else "Affiliate", 18, ink, true)
        label(when {
            ProfileAuth.user == null -> "Masuk untuk melihat data akunmu."
            loading -> "Memuat data LinkGo…"
            else -> dashboardError ?: "Data LinkGo belum tersedia di aplikasi. Buka situs untuk melihat data terbaru."
        })
        if (!loading && ProfileAuth.user != null) action("Coba lagi") {
            ProfileAuth.user?.let { loadDashboard(it.id) }
            show(3)
        }
        if (tab == 0) action("Kelola aplikasi  ↗", true) { open("profil") }
        else action("Referral, penjualan & payout  ↗", true) { open("profil#affiliate") }
    }

    private fun manageApp(app: LinkGoProfile.App, task: String) {
        if (demo) return toast("Pratinjau saja")
        AlertDialog.Builder(this).setTitle("$task: ${app.title}")
            .setMessage("Lanjutkan di profil LinkGo untuk memilih aplikasi dan mengonfirmasi tindakan.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Buka LinkGo") { _, _ -> open("profil") }.show()
    }

    private fun LinearLayout.applications(data: LinkGoProfile) {
        row(12) {
            label("Aplikasi saya", 19, ink, true).flex()
            label("Unggah", 14, white, true).apply {
                layoutParams = LinearLayout.LayoutParams(-2, -2)
                background = rounded(purple, true)
                glyph(R.drawable.ic_profile_upload, white, 17)
                pad(12)
                minimumHeight = dp(48)
                gravity = Gravity.CENTER
                setOnClickListener { if (demo) toast("Pratinjau saja") else open("profil") }
            }
        }
        if (data.apps.isEmpty()) block { label("Belum ada aplikasi yang diunggah.") }
        data.apps.forEachIndexed { i, app ->
            block {
                pad(12)
                row(8) {
                    val art = intArrayOf(R.drawable.preview_fishing, R.drawable.preview_drive, R.drawable.preview_mart)
                    addView(ImageView(context).apply {
                        background = rounded(purple, true)
                        setImageResource(if (demo) art[i % art.size] else R.drawable.art_scene)
                        clipToOutline = true
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        layoutParams = LinearLayout.LayoutParams(dp(70), dp(76)).apply { marginEnd = dp(12) }
                        ProfileThumbnail.bind(this, app.thumbnail)
                    })
                    stack {
                        row {
                            label(app.title, 16, ink, true).flex()
                            label(if (app.hidden) "Privat" else "Publik", 11,
                                if (app.hidden) purple else getColor(R.color.ok), true).apply {
                                layoutParams = LinearLayout.LayoutParams(-2, -2)
                                background = rounded(if (app.hidden) soft else getColor(R.color.ok_container))
                                pad(5)
                            }
                        }
                        label(app.category.ifBlank { app.description }, 13, getColor(R.color.text_dim)).maxLines = 2
                    }
                }
                row {
                    listOf("Buka" to app.url, "Unduh" to app.download).forEachIndexed { j, (text, url) ->
                        label(text, 13, purple, true).apply {
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) }
                            minimumHeight = dp(48)
                            gravity = Gravity.CENTER
                            pad(4)
                            background = rounded(soft).apply { cornerRadius = dp(10).toFloat() }
                            glyph(if (j == 0) R.drawable.ic_profile_external else R.drawable.ic_profile_download, purple, 16)
                            setOnClickListener {
                                if (url == null) manageApp(app, text)
                                else open(url.removePrefix("https://linkgo.my.id/"))
                            }
                        }
                    }
                    val visibility = if (app.hidden) "Tampilkan" else "Sembunyikan"
                    iconButton(if (app.hidden) R.drawable.ic_profile_eye else R.drawable.ic_profile_hide,
                        "$visibility ${app.title}", ink) { manageApp(app, visibility) }
                    iconButton(R.drawable.ic_profile_trash, "Hapus ${app.title}", 0xffcd1843.toInt()) {
                        manageApp(app, "Hapus")
                    }
                }
            }
        }
    }

    private fun rupiah(amount: Long): String =
        "Rp" + java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("id-ID")).format(amount)

    private fun LinearLayout.history(title: String, entries: List<LinkGoProfile.Entry>, icon: Int) = block {
        pad(10)
        val toggle = label(title, 16, ink, true).apply {
            glyph(icon)
            minimumHeight = dp(48)
            gravity = Gravity.CENTER_VERTICAL
        }
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            if (entries.isEmpty()) label(if (demo) "Detail tidak tersedia di pratinjau." else "Belum ada riwayat.")
            entries.forEach {
                label(rupiah(it.amount), 16, purple, true)
                label("${it.status}, ${it.date}", 13)
            }
        }
        addView(body, -1, -2)
        val arrow = context.getDrawable(R.drawable.ic_chevron)?.mutate()
        arrow?.setTint(ink)
        toggle.setCompoundDrawablesRelativeWithIntrinsicBounds(toggle.compoundDrawablesRelative[0], null, arrow, null)
        toggle.setOnClickListener {
            val expand = body.visibility == View.GONE
            body.visibility = if (expand) View.VISIBLE else View.GONE
            toggle.text = if (expand) "$title  −" else title
        }
    }

    private fun LinearLayout.affiliate(data: LinkGoProfile.Affiliate) {
        val referral = "https://linkgo.my.id/linktok.html?ref=" + Uri.encode(data.code)
        block(true) {
            row {
                stack {
                    label("Saldo tersedia", 15, white, true)
                    label(rupiah(data.balance), 27, white, true)
                    label("${data.total} penjualan", 14, white, true)
                }
                addView(ImageView(context).apply { setImageResource(R.drawable.art_wallet) }, dp(102), dp(94))
            }
        }
        block {
            label("Link referral Anda", 16, ink, true)
            row {
                background = rounded(soft)
                label(referral.removePrefix("https://"), 13, ink).apply { flex(); pad(9) }
                iconButton(R.drawable.ic_profile_copy, "Salin link referral") {
                    if (demo) return@iconButton toast("Pratinjau saja")
                    getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("Link referral", referral))
                    toast("Link referral disalin")
                }.background = null
            }.setOnClickListener {
                if (demo) return@setOnClickListener toast("Pratinjau saja")
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, referral)
                }
                startActivity(Intent.createChooser(share, "Bagikan link referral"))
            }
        }
        history("Penjualan", data.sales, R.drawable.ic_profile_chart)
        block {
            label("Request payout", 17, ink, true)
            label("Minimal Rp25.000, transfer manual", 13, getColor(R.color.text_dim))
            fun payout() {
                if (demo) toast("Pratinjau saja") else open("profil#affiliate")
            }
            label("Info rekening tujuan", 14, getColor(R.color.text_dim)).apply {
                glyph(R.drawable.ic_profile_bank)
                background = rounded(soft)
                pad(12)
                setOnClickListener { payout() }
            }
            label("Isi rekening dan konfirmasi di LinkGo.", 12, getColor(R.color.text_dim))
            action("Request payout  ↗", true) { payout() }
        }
        history("Riwayat payout", data.payouts, R.drawable.ic_profile_list)
    }

    private fun profile() = with(page) {
        val owner = ProfileAuth.user?.id
        if (owner != requestedOwner) {
            dashboard = null
            dashboardError = null
            requestedOwner = null
            loading = false
            dashboardNumber++
        }
        if (owner != null && requestedOwner == null) loadDashboard(owner)
        if (owner != null) demo = false
        val data = if (demo) previewData else dashboard?.takeIf { it.owner == owner }
        val loggedOut = !demo && ProfileAuth.user == null
        profileTitle()
        // Belum login: judul di atas, form masuk ditengahkan di sisa layar tanpa tab.
        if (loggedOut) {
            val center = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
            }
            addView(center)
            center.accountHeader(data)
            return@with
        }
        accountHeader(data)
        profileTabs()
        when (tab) {
            0 -> if (data == null) webFallback() else applications(data)
            1 -> if (data?.affiliate == null) webFallback() else affiliate(data.affiliate)
            2 -> {
                accountEditor()
                if (demo) return@with
                block {
                    label("Akun LinkGo", 18, ink, true)
                    label("Perbarui nama tampilan dan kata sandi di halaman akun.")
                    action("Pengaturan akun  ↗", true) { open("profil#akun") }
                }
                block {
                    label("Akses LinkTok", 18, ink, true)
                    action("Langganan & redeem") { startActivity(Intent(context, PaymentActivity::class.java)) }
                }
                block {
                    action("Keluar") { accountTask("Berhasil keluar", ProfileAuth::logout) }
                }
            }
        }
    }
}
