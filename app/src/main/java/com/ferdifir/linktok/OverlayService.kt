package com.ferdifir.linktok

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Service foreground yang:
 *   1. menggambar window overlay di atas app/game lain (TYPE_APPLICATION_OVERLAY), dan
 *   2. menjalankan "otak" Go (GoEngine) yang mengirim event TikTok.
 *
 * Overlay ini otomatis ikut ter-capture saat host memakai screen share TikTok.
 */
class OverlayService : Service() {

    companion object {
        const val ACTION_START = "com.ferdifir.linktok.action.START"
        const val ACTION_STOP = "com.ferdifir.linktok.action.STOP"
        const val ACTION_TEST = "com.ferdifir.linktok.action.TEST"
        const val ACTION_RELOAD = "com.ferdifir.linktok.action.RELOAD"
        const val EXTRA_USERNAME = "username"
        const val EXTRA_APIKEY = "apikey"
        const val EXTRA_SIMULATE = "simulate"
        const val EXTRA_MODE = "mode"
        const val EXTRA_SOURCE = "source"
        const val EXTRA_SOCIABUZZ = "sociabuzz"

        const val SOURCE_TIKTOK = "tiktok"
        const val SOURCE_SOCIABUZZ = "sociabuzz"

        const val MODE_OVERLAY = "overlay"
        const val MODE_SERVER = "server"
        const val MODE_BOTH = "both"

        fun includesOverlay(mode: String): Boolean = mode != MODE_SERVER
        fun includesServer(mode: String): Boolean = mode != MODE_OVERLAY

        private const val CHANNEL_ID = "live_overlay"
        private const val NOTIF_ID = 1

        /**
         * Apakah window overlay sedang hidup. Dipakai layar pengaturan untuk
         * memutuskan menampilkan tombol Hentikan (service bisa mati sendiri
         * kapan saja, jadi status ini sumber kebenarannya).
         */
        @Volatile
        var running: Boolean = false
            private set

        fun start(
            context: Context,
            username: String,
            apiKey: String,
            simulate: Boolean,
            mode: String = MODE_BOTH,
            source: String = SOURCE_TIKTOK,
            sociabuzzUrl: String = "",
        ) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_USERNAME, username)
                putExtra(EXTRA_APIKEY, apiKey)
                putExtra(EXTRA_SIMULATE, simulate)
                putExtra(EXTRA_MODE, mode)
                putExtra(EXTRA_SOURCE, source)
                putExtra(EXTRA_SOCIABUZZ, sociabuzzUrl)
            }
            startCompat(context, intent)
        }

        fun stop(context: Context) {
            startCompat(context, Intent(context, OverlayService::class.java).apply { action = ACTION_STOP })
        }

        fun test(context: Context, mode: String = MODE_BOTH) {
            startCompat(context, Intent(context, OverlayService::class.java).apply {
                action = ACTION_TEST
                putExtra(EXTRA_MODE, mode)
            })
        }

        /** Setelan berubah saat service masih jalan: gambar ulang overlay. */
        fun reload(context: Context) {
            startCompat(context, Intent(context, OverlayService::class.java).apply { action = ACTION_RELOAD })
        }

        private fun startCompat(context: Context, intent: Intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private lateinit var windowManager: WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var container: FrameLayout? = null
    private var currentView: View? = null
    private var queue: AlertQueue? = null
    private var pack: AlertPack? = null
    private var engine: GoEngine? = null
    private var sociabuzz: SociabuzzClient? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var tone: ToneGenerator? = null
    private var server: EventServer? = null
    private var overlayEnabled = false
    private var serverEnabled = false
    private var socialConfig: SociabuzzAlertConfig = SociabuzzAlertConfig.default()
    private var audioPlayer: AlertAudioPlayer? = null
    private var alertHidden = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createChannel()
        setupTts()
        tone = try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 90)
        } catch (_: Exception) {
            null
        }
        pack = AlertPack.from(this)
        audioPlayer = AlertAudioPlayer(this)
        queue = AlertQueue(show = ::showAlert, hide = ::hideAlert)
        engine = GoEngine().also { it.setListener { json -> handler.post { handleEvent(json) } } }
    }

    /**
     * Nyalakan/matikan overlay dan server event sesuai mode. Idempoten:
     * komponen yang sudah hidup tidak dibuat ulang.
     */
    private fun applyMode(mode: String) {
        overlayEnabled = includesOverlay(mode)
        serverEnabled = includesServer(mode)
        if (overlayEnabled) {
            if (container == null) addOverlay()
        } else {
            if (container != null) removeOverlay()
            queue?.clear()
        }
        if (serverEnabled) {
            if (server == null) {
                // Server event lokal untuk aplikasi web lain + halaman tes.
                server = EventServer(
                    applicationContext,
                    onFake = { type, message -> handler.post { injectFake(type, message) } },
                    onState = { handler.post { postServerState() } },
                ).also {
                    it.start()
                    postServerState()
                }
            }
        } else {
            server?.stop()
            server = null
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val mode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_BOTH
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TEST -> {
                applyMode(mode)
                ensureForeground("Uji alert")
                if (overlayEnabled) {
                    queue?.enqueue(
                        if (SociabuzzAlertConfigStore.hasRemote(this)) demoSociabuzzAlert()
                        else demoAlert()
                    )
                }
            }
            ACTION_RELOAD -> {
                // Pengaturan (posisi/ukuran/pack) berubah saat service masih
                // jalan: baca ulang lalu gambar ulang window. Intent dikirim
                // lewat startForegroundService, jadi startForeground wajib
                // dipanggil — kalau tidak, Android membunuh service setelah
                // ~5 detik (ForegroundServiceDidNotStartInTimeException).
                ensureForeground(if (overlayEnabled) "Menunggu interaksi" else "Server event aktif")
                reloadConfig()
            }
            else -> {
                applyMode(mode)
                val notif = if (overlayEnabled) "Menunggu interaksi" else "Server event aktif"
                ensureForeground(notif)
                reloadConfig()
                val username = intent?.getStringExtra(EXTRA_USERNAME).orEmpty()
                val apiKey = intent?.getStringExtra(EXTRA_APIKEY).orEmpty()
                val simulate = intent?.getBooleanExtra(EXTRA_SIMULATE, false) == true
                val source = intent?.getStringExtra(EXTRA_SOURCE) ?: SOURCE_TIKTOK
                simulation = source == SOURCE_TIKTOK && simulate
                val sociabuzzUrl = intent?.getStringExtra(EXTRA_SOCIABUZZ).orEmpty()
                engine?.disconnect()
                sociabuzz?.stop()
                sociabuzz = null
                if (source == SOURCE_SOCIABUZZ) {
                    startSociabuzz(sociabuzzUrl)
                } else {
                    engine?.connect(username, apiKey, simulate)
                }
            }
        }
        return START_STICKY
    }

    /** Baca ulang setelan + pasang ulang window dengan posisi/ukuran baru. */
    private fun reloadConfig() {
        pack = AlertPack.from(this)
        socialConfig = SociabuzzAlertConfigStore.loadEffective(this)
        if (!overlayEnabled) return
        removeOverlay()
        addOverlay()
    }

    /** Status server ke layar utama + event palsu dari halaman tes. */
    private fun postServerState() {
        LiveBus.post(
            LiveEvent(
                type = "server",
                state = if (EventServer.running) "ready" else "stopped",
                message = if (EventServer.running) EventServer.wsUrl else EventServer.lastError,
            )
        )
    }

    private fun injectFake(type: String, message: String = "") {
        val ts = System.currentTimeMillis()
        val user = listOf("@tester", "@budi", "@sari", "@andi", "@dewi").random()
        // URL foto palsu yang stabil per user, supaya jalur tampilan avatar
        // ikut teruji (sama bentuknya dengan yang dikirim engine).
        val photo = "https://p16-sign.tiktokcdn-us.com/avatar/" + user.removePrefix("@") + ".jpeg"
        val o = JSONObject().put("type", type).put("ts", ts)
        when (type) {
            LiveEvent.TYPE_FOLLOW, LiveEvent.TYPE_SHARE, LiveEvent.TYPE_JOIN ->
                o.put("username", user).put("avatar", photo)
            LiveEvent.TYPE_GIFT -> o.put("username", user).put("avatar", photo)
                .put("giftName", "Rose").put("count", 1).put("coins", 1)
            LiveEvent.TYPE_DONATION -> o.put("username", "Budi Santoso")
                .put("avatar", photo)
                .put("message", "Sukses selalu ya!")
                .put("amount", 10000L).put("currency", "IDR")
            LiveEvent.TYPE_LIKE -> o.put("username", user).put("avatar", photo).put("count", 5)
            LiveEvent.TYPE_COMMENT -> o.put("username", user).put("avatar", photo)
                .put("message", message.ifBlank { "keren banget!" })
            LiveEvent.TYPE_ROOM -> o.put("count", 42 + Random.nextInt(60))
            else -> return
        }
        handleEvent(o.toString(), test = true)
    }

    private fun startSociabuzz(overlayUrl: String) {
        val client = try {
            SociabuzzClient(
                overlayUrl = overlayUrl,
                onEvent = { json -> handler.post { handleEvent(json) } },
                onStatus = { state, message ->
                    handler.post {
                        LiveBus.post(
                            LiveEvent(
                                type = LiveEvent.TYPE_STATUS,
                                state = state,
                                message = message,
                            )
                        )
                    }
                },
                onHide = { handler.post { toggleAlertHidden() } },
            )
        } catch (e: Exception) {
            LiveBus.post(
                LiveEvent(
                    type = LiveEvent.TYPE_STATUS,
                    state = "error",
                    message = e.message ?: "Link overlay Sociabuzz tidak valid",
                )
            )
            return
        }
        sociabuzz = client
        client.start()
    }

    /**
     * Pesan `alert.hide` dari dashboard Sociabuzz: toggle sembunyikan alert
     * yang sedang tampil (view + suara dimatikan), tekan lagi → muncul lagi.
     */
    private fun toggleAlertHidden() {
        alertHidden = !alertHidden
        val view = currentView ?: return
        view.visibility = if (alertHidden) View.GONE else View.VISIBLE
        if (alertHidden) audioPlayer?.stop() else view.alpha = 1f
    }

    override fun onDestroy() {
        engine?.disconnect()
        engine = null
        sociabuzz?.stop()
        sociabuzz = null
        queue?.clear()
        queue = null
        removeOverlay()
        tts?.stop()
        tts?.shutdown()
        tts = null
        audioPlayer?.stop()
        audioPlayer = null
        tone?.release()
        tone = null
        handler.removeCallbacksAndMessages(null)
        server?.stop()
        server = null
        LiveBus.post(LiveEvent(type = LiveEvent.TYPE_STATUS, state = "stopped", message = "Overlay dihentikan"))
        running = false
        super.onDestroy()
    }

    // -- event dari Go -----------------------------------------------------

    private var simulation = false

    private fun handleEvent(json: String, test: Boolean = false) {
        val event = LiveEvent.parse(json) ?: return
        // Semua event mentah diteruskan ke aplikasi web lain (termasuk room
        // dan komentar yang tidak selalu jadi popup overlay).
        if (!simulation && !test) LiveStats.record(this, event)
        server?.broadcast(json)
        // Event "room" (jumlah penonton) datang tiap beberapa detik — kalau
        // ikut di-post, status di layar pengaturan tidak pernah sampai ke
        // kejadian nyata. Kirim hanya kalau memang ditampilkan.
        val showRoom = pack?.allows(event) == true && event.type == LiveEvent.TYPE_ROOM
        if (event.type != LiveEvent.TYPE_ROOM || showRoom) LiveBus.post(event)

        // Semua pemetaan event → popup ada di AlertPack (bisa diubah user di
        // layar pengaturan). Service hanya menggambar.
        if (!overlayEnabled) return

        // Donasi Sociabuzz: dirender dengan gaya overlay TRIBE (Style 1/2)
        // memakai setelan dashboard — bukan template popup LinkTok.
        if (event.source == LiveEvent.SOURCE_SOCIABUZZ && event.type == LiveEvent.TYPE_DONATION) {
            val sb = SociabuzzAlertBuilder.build(event, socialConfig) ?: return
            queue?.enqueue(sb.copy(historyCategory = if (test || simulation) null else "Donasi"))
            return
        }
        val p = pack ?: return
        if (!p.allows(event)) return
        val alert = p.alertFor(event) ?: return
        queue?.enqueue(alert.copy(historyCategory = if (test || simulation) null else event.type))
    }

    private fun demoAlert(): Alert = Alert(
        icon = "✅",
        title = "Overlay jalan!",
        subtitle = "Kalau ini kelihatan di atas game, berarti berhasil",
        tone = 2,
        speak = "Overlay berhasil dijalankan",
        durationMs = 4000L,
    )

    /**
     * Contoh alert bergaya Sociabuzz (Style 1/2 dari konfigurasi tersimpan)
     * untuk pratinjau: nominal 10.000 dari Budi Santoso + catatan.
     */
    private fun demoSociabuzzAlert(): Alert {
        val cfg = socialConfig
        val demo = LiveEvent(
            type = LiveEvent.TYPE_DONATION,
            username = "Budi Santoso",
            message = "Sukses selalu ya!",
            amount = 10000L,
            currency = "IDR",
            displayAmount = "IDR10.000",
            fromLabel = cfg.fromText,
            source = LiveEvent.SOURCE_SOCIABUZZ,
            kind = "test",
        )
        return SociabuzzAlertBuilder.build(demo, cfg)
            ?: SociabuzzAlertBuilder.build(demo.copy(kind = "notif"), cfg)!!
    }

    // -- overlay window ----------------------------------------------------

    private fun addOverlay() {
        if (container != null) return
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        // Window harus punya ukuran pasti: kalau WRAP_CONTENT, WindowManager
        // tidak mengukur ulang saat child ditambahkan dan frame-nya jadi 0x0
        // (overlay tak pernah kelihatan). Jadi pakai ukuran layar penuh dan
        // FLAG_LAYOUT_NO_LIMITS supaya tetap penuh di layar ber-notch.
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        // Container = FrameLayout penuh layar; posisi popup dihitung dari
        // persentase (posX/posY) terhadap ukuran container saat ini, jadi
        // otomatis ikut menyesuaikan saat layar diputar.
        val view = FrameLayout(this)
        view.addOnLayoutChangeListener { v, l, t, r, b, ol, ot, or, ob ->
            if (r - l != or - ol || b - t != ob - ot) {
                currentView?.let { positionAlert(it, v) }
            }
        }
        windowManager.addView(view, params)
        container = view
    }

    /** Letakkan popup di titik (posX, posY) persen layar, dijepit agar tetap di dalam layar. */
    private fun positionAlert(child: View, parent: View) {
        val pw = parent.width
        val ph = parent.height
        val w = child.width
        val h = child.height
        if (pw <= 0 || ph <= 0 || w <= 0 || h <= 0) return
        val cfg = pack?.cfg ?: OverlayConfig.default()
        val landscape = pw > ph
        val px = if (landscape) cfg.posXLandscape else cfg.posX
        val py = if (landscape) cfg.posYLandscape else cfg.posY
        val cx = px.coerceIn(0f, 1f) * pw
        val cy = py.coerceIn(0f, 1f) * ph
        val left = (cx - w / 2f).coerceIn(0f, (pw - w).coerceAtLeast(0).toFloat())
        val top = (cy - h / 2f).coerceIn(0f, (ph - h).coerceAtLeast(0).toFloat())
        val lp = child.layoutParams as? FrameLayout.LayoutParams ?: return
        val nl = left.roundToInt()
        val nt = top.roundToInt()
        if (lp.leftMargin != nl || lp.topMargin != nt) {
            lp.gravity = Gravity.TOP or Gravity.START
            lp.leftMargin = nl
            lp.topMargin = nt
            child.layoutParams = lp
        }
    }

    private fun removeOverlay() {
        currentView = null
        container?.let {
            runCatching { windowManager.removeView(it) }
        }
        container = null
    }

    private fun showAlert(alert: Alert) {
        val parent = container ?: return
        alert.historyCategory?.let { AlertHistory.add(this, it) }
        val cfg = pack?.cfg ?: OverlayConfig.default()
        alertHidden = false
        audioPlayer?.stop()

        val sb = alert.sociabuzz
        val view: View = if (sb != null) {
            // Gaya overlay Sociabuzz (Style 1/2) dari setelan dashboard.
            SociabuzzAlertView(this, socialConfig, sb.content, cfg.scale)
        } else {
            val v = LayoutInflater.from(this).inflate(R.layout.overlay_alert, parent, false)
            val icon = v.findViewById<TextView>(R.id.alert_icon)
            val title = v.findViewById<TextView>(R.id.alert_title)
            val subtitle = v.findViewById<TextView>(R.id.alert_subtitle)
            icon.text = alert.icon
            title.text = alert.title
            if (alert.subtitle.isBlank()) {
                subtitle.visibility = View.GONE
            } else {
                subtitle.text = alert.subtitle
            }
            // Ukuran: semua sp & padding dikali scale; lebar maksimum dari setelan.
            val density = resources.displayMetrics.density
            styleAlertView(v, cfg.scale, density, cfg.glow)
            v
        }

        // Batas lebar: dari setelan, tapi tidak pernah lebih dari 85% lebar
        // layar saat ini — 360dp di layar 320dpi = 720px = penuh, itulah yang
        // bikin popup terlihat memenuhi layar.
        val screenW = if (parent.width > 0) parent.width else resources.displayMetrics.widthPixels
        val density = resources.displayMetrics.density
        val maxW = minOf(
            ((if (cfg.maxWidthDp > 0) cfg.maxWidthDp else 280) * density).toInt(),
            (screenW * 0.85f).toInt(),
        )
        (view as? MaxWidthLinearLayout)?.maxWidthPx = maxW
        (view as? SociabuzzAlertView)?.maxWidthPx = maxW
        // View Sociabuzz dibuat manual (bukan dari XML): view tidak punya
        // layoutParams sampai ditambahkan, jadi beri dulu. Batas lebar diatur
        // lewat lp.width = maxW (AT_MOST lewat measure langsung).
        if (view.layoutParams == null) {
            view.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START,
            )
        }
        val lp = view.layoutParams as? FrameLayout.LayoutParams
        if (lp != null) {
            lp.width = FrameLayout.LayoutParams.WRAP_CONTENT
            lp.height = FrameLayout.LayoutParams.WRAP_CONTENT
            lp.gravity = Gravity.TOP or Gravity.START
            view.layoutParams = lp
        }

        view.alpha = 0f
        view.translationY = -70f
        parent.addView(view)
        currentView = view
        view.post { if (currentView === view) positionAlert(view, parent) }
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(220L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        playFeedback(alert)
    }

    private fun hideAlert() {
        val view = currentView ?: return
        val parent = container
        currentView = null
        audioPlayer?.stop()
        view.animate()
            .alpha(0f)
            .translationY(-40f)
            .setDuration(200L)
            .withEndAction { parent?.removeView(view) }
            .start()
    }

    private fun playFeedback(alert: Alert) {
        val sb = alert.sociabuzz
        if (sb != null) {
            // Suara alert Sociabuzz: URL mp3 berurutan (sound → tts → voice
            // note). Tanpa URL tapi ada tts_text custom alert → TTS Android.
            audioPlayer?.play(sb.sounds, sb.ttsFallback) { text ->
                if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "alert")
            }
            return
        }
        when (alert.tone) {
            1 -> tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 180)
            2 -> tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 300)
            3 -> tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        }
        if (alert.speak.isNotBlank() && ttsReady) {
            tts?.speak(alert.speak, TextToSpeech.QUEUE_ADD, null, "alert")
        }
    }

    // -- TTS ----------------------------------------------------------------

    private fun setupTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                runCatching { tts?.language = Locale.forLanguageTag("id-ID") }
                ttsReady = true
            }
        }
    }

    // -- notification foreground -------------------------------------------

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "linktok", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun ensureForeground(text: String) {
        startForeground(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_overlay)
            .setContentTitle("linktok aktif")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }
}
