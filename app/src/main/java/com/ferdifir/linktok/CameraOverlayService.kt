package com.ferdifir.linktok

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Matrix
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.graphics.drawable.GradientDrawable
import android.hardware.Camera
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.google.android.material.button.MaterialButton
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Kamera pratinjau mengambang yang sepenuhnya lokal.
 *
 * Service ini sengaja berdiri sendiri dari [OverlayService], GoEngine,
 * EventServer, LiveQuota, Payment, dan Supabase. Ia hanya memakai kamera
 * perangkat + SharedPreferences lokal; tidak membuka jaringan dan bisa
 * berjalan tanpa live/server maupun redeeming akses.
 *
 * Port fitur LinkCam (FloatService.java): geser, cubit untuk ukuran, bentuk,
 * bingkai, cermin, rotasi, zoom, senter, hemat baterai, kunci, tembus
 * sentuhan, mode mini, dan kontrol notifikasi.
 */
@Suppress("DEPRECATION")
class CameraOverlayService : Service(),
    SharedPreferences.OnSharedPreferenceChangeListener,
    TextureView.SurfaceTextureListener {

    companion object {
        const val ACTION_START = "com.ferdifir.linktok.action.CAMERA_START"
        const val ACTION_STOP = "com.ferdifir.linktok.action.CAMERA_STOP"
        const val ACTION_MINI = "com.ferdifir.linktok.action.CAMERA_MINI"
        const val ACTION_PASS = "com.ferdifir.linktok.action.CAMERA_PASS"

        private const val CHANNEL_ID = "camera_overlay_controls"
        private const val NOTIF_ID = 2

        /** Apakah service kamera overlay sedang berjalan. */
        @Volatile
        var running: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, CameraOverlayService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CameraOverlayService::class.java))
        }
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var windowManager: WindowManager
    private lateinit var notificationManager: NotificationManager
    private lateinit var themed: Context
    private lateinit var box: FrameLayout
    private lateinit var video: TextureView
    private lateinit var controls: LinearLayout
    private lateinit var miniBtn: MaterialButton
    private lateinit var lp: WindowManager.LayoutParams

    private val handler = Handler(Looper.getMainLooper())
    private var cam: Camera? = null
    private var registered = false
    private var viewAdded = false
    private var mini = false
    private var front = false
    private var sw = 0
    private var sh = 0
    private var bw = 0
    private var bh = 0
    private var x = CameraOverlaySettings.DEFAULT_X
    private var y = CameraOverlaySettings.DEFAULT_Y

    private var ax = 0f
    private var ay = 0f
    private var ox = 0f
    private var oy = 0f
    private var scale = CameraOverlaySettings.DEFAULT_SIZE.toFloat()
    private var moved = false

    private val hideRunnable = Runnable { controls.visibility = View.GONE }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun yes(key: String): Boolean =
        prefs.getBoolean(key, key == CameraOverlaySettings.KEY_MIRROR)

    private fun valInt(key: String): Int = prefs.getInt(key, 0)

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, CameraOverlayService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val pass = yes(CameraOverlaySettings.KEY_PASS)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_camera)
            .setContentTitle(
                getString(
                    if (mini) R.string.camera_notif_title_paused
                    else R.string.camera_notif_title_active
                )
            )
            .setContentText(getString(R.string.camera_notif_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                0,
                getString(
                    if (mini) R.string.camera_notif_restore
                    else R.string.camera_notif_minimize
                ),
                actionPendingIntent(ACTION_MINI, 1),
            )
            .addAction(
                0,
                getString(
                    if (pass) R.string.camera_notif_touch_on
                    else R.string.camera_notif_passthrough_off
                ),
                actionPendingIntent(ACTION_PASS, 2),
            )
            .addAction(
                0,
                getString(R.string.camera_notif_stop),
                actionPendingIntent(ACTION_STOP, 3),
            )
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (notificationManager.getNotificationChannel(CHANNEL_ID) == null) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.camera_notif_channel),
                    NotificationManager.IMPORTANCE_LOW,
                )
            )
        }
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA,
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = CameraOverlaySettings.prefs(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
        startForegroundCompat()

        themed = android.view.ContextThemeWrapper(this, R.style.Theme_LiveOverlay)
        lp = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        box = FrameLayout(themed).apply { clipToOutline = true }
        video = TextureView(themed).apply {
            surfaceTextureListener = this@CameraOverlayService
        }
        box.addView(
            video,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        buildControls()
        setupGestures()
        layoutOverlay()
        try {
            running = true
            windowManager.addView(box, lp)
            viewAdded = true
            prefs.registerOnSharedPreferenceChangeListener(this)
            registered = true
            if (video.isAvailable) openCamera()
        } catch (e: Exception) {
            running = false
            fail(getString(R.string.camera_err_overlay_permission))
        }
    }

    private fun buildControls() {
        controls = LinearLayout(themed).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xCC061718.toInt())
            visibility = View.GONE
        }

        val switchCamera = iconButton(
            R.drawable.ic_camera_switch,
            R.string.camera_overlay_switch,
        ).apply {
            setOnClickListener {
                prefs.edit().putBoolean(
                    CameraOverlaySettings.KEY_BACK,
                    !yes(CameraOverlaySettings.KEY_BACK),
                ).apply()
                hideRunnable.run()
            }
        }
        controls.addView(switchCamera)

        val minimizeButton = iconButton(
            R.drawable.ic_camera_minimize,
            R.string.camera_overlay_minimize,
        ).apply {
            setOnClickListener { minimize() }
        }
        controls.addView(minimizeButton)

        val settingsButton = iconButton(
            R.drawable.ic_settings,
            R.string.camera_overlay_settings,
        ).apply {
            setOnClickListener {
                startActivity(
                    Intent(this@CameraOverlayService, CameraSettingsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                hideRunnable.run()
            }
        }
        controls.addView(settingsButton)

        val stopButton = iconButton(
            R.drawable.ic_stop,
            R.string.camera_overlay_stop,
        ).apply {
            setOnClickListener { stopSelf() }
        }
        controls.addView(stopButton)

        box.addView(
            controls,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        miniBtn = MaterialButton(
            themed,
            null,
            com.google.android.material.R.attr.materialIconButtonStyle,
        ).apply {
            setIconResource(R.drawable.ic_camera)
            contentDescription = getString(R.string.camera_notif_restore)
            setOnClickListener { minimize() }
            visibility = View.GONE
        }
        box.addView(
            miniBtn,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
    }

    private fun iconButton(iconRes: Int, descRes: Int): MaterialButton =
        MaterialButton(
            themed,
            null,
            com.google.android.material.R.attr.materialIconButtonStyle,
        ).apply {
            setIconResource(iconRes)
            contentDescription = getString(descRes)
            setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START)
            setIconPadding(0)
        }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PASS -> {
                prefs.edit().putBoolean(
                    CameraOverlaySettings.KEY_PASS,
                    !yes(CameraOverlaySettings.KEY_PASS),
                ).apply()
            }
            else -> {
                if (intent?.action == ACTION_MINI || mini) {
                    if (::box.isInitialized) minimize()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun minimize() {
        mini = !mini
        box.removeCallbacks(hideRunnable)
        hideRunnable.run()
        if (mini) releaseCamera()
        layoutOverlay()
        if (!mini) openCamera()
        notificationManager.notify(NOTIF_ID, buildNotification())
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        if (!running || !::box.isInitialized) return
        layoutOverlay()
        when (key) {
            CameraOverlaySettings.KEY_BACK,
            CameraOverlaySettings.KEY_ECO,
            CameraOverlaySettings.KEY_ROTATION -> openCamera()
            CameraOverlaySettings.KEY_ZOOM,
            CameraOverlaySettings.KEY_TORCH -> adjust()
            CameraOverlaySettings.KEY_PASS -> {
                hideRunnable.run()
                notificationManager.notify(NOTIF_ID, buildNotification())
            }
        }
    }

    private fun layoutOverlay() {
        readScreenSize()
        val shape = valInt(CameraOverlaySettings.KEY_SHAPE)
        val ratio = if (shape == 3 && !mini) {
            floatArrayOf(16f / 9, 4f / 3, 0.75f, 9f / 16, 2f)[
                valInt(CameraOverlaySettings.KEY_RATIO).coerceIn(0, 4)
            ]
        } else {
            1f
        }
        val size = min(
            min(sw, sh),
            dp(if (mini) 54f else prefs.getInt(CameraOverlaySettings.KEY_SIZE, CameraOverlaySettings.DEFAULT_SIZE).toFloat()),
        )
        lp.width = (size * min(1f, ratio)).roundToInt().coerceAtLeast(1)
        lp.height = (size / max(1f, ratio)).roundToInt().coerceAtLeast(1)
        val pass = yes(CameraOverlaySettings.KEY_PASS) && !mini
        lp.flags = WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            (if (pass) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0)
        lp.alpha = if (mini) {
            1f
        } else {
            min(
                if (pass) 0.75f else 1f,
                prefs.getInt(CameraOverlaySettings.KEY_ALPHA, CameraOverlaySettings.DEFAULT_ALPHA) / 100f,
            )
        }

        val background = GradientDrawable().apply {
            setColor(CameraOverlaySettings.BACKGROUND_COLOR)
            cornerRadius = when {
                mini || shape == 0 -> size / 2f
                shape == 2 -> size * 0.18f
                else -> 0f
            }
        }
        box.background = background
        box.clipToOutline = true
        val edge = GradientDrawable().apply {
            cornerRadius = background.cornerRadius
            setStroke(
                dp(if (mini) 2f else prefs.getInt(CameraOverlaySettings.KEY_BORDER, CameraOverlaySettings.DEFAULT_BORDER).toFloat()),
                CameraOverlaySettings.BORDER_COLORS[
                    valInt(CameraOverlaySettings.KEY_COLOR).coerceIn(
                        0,
                        CameraOverlaySettings.BORDER_COLORS.lastIndex,
                    )
                ],
            )
        }
        box.foreground = edge
        video.scaleX = if (front && !yes(CameraOverlaySettings.KEY_MIRROR)) -1f else 1f
        video.alpha = if (mini) 0f else 1f
        if (mini) {
            controls.visibility = View.GONE
            miniBtn.visibility = View.VISIBLE
        } else {
            miniBtn.visibility = View.GONE
            controls.visibility = View.GONE
        }
        x = prefs.getFloat(CameraOverlaySettings.KEY_X, CameraOverlaySettings.DEFAULT_X)
        y = prefs.getFloat(CameraOverlaySettings.KEY_Y, CameraOverlaySettings.DEFAULT_Y)
        move(x, y)
        transform()
    }

    @Suppress("DEPRECATION")
    private fun readScreenSize() {
        val metrics = DisplayMetrics()
        windowManager.defaultDisplay.getMetrics(metrics)
        sw = metrics.widthPixels
        sh = metrics.heightPixels
    }

    private fun move(nx: Float, ny: Float) {
        x = nx.coerceIn(0f, 1f)
        y = ny.coerceIn(0f, 1f)
        lp.x = (x * (sw - lp.width)).roundToInt()
        lp.y = (y * (sh - lp.height)).roundToInt()
        if (running && viewAdded && ::box.isInitialized) {
            windowManager.updateViewLayout(box, lp)
        }
    }

    private fun setupGestures() {
        val pinch = ScaleGestureDetector(
            themed,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                    scale = prefs.getInt(
                        CameraOverlaySettings.KEY_SIZE,
                        CameraOverlaySettings.DEFAULT_SIZE,
                    ).toFloat()
                    return !mini && !yes(CameraOverlaySettings.KEY_LOCK)
                }

                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    scale = (scale * detector.scaleFactor).coerceIn(
                        CameraOverlaySettings.MIN_SIZE.toFloat(),
                        CameraOverlaySettings.MAX_SIZE.toFloat(),
                    )
                    prefs.edit()
                        .putInt(CameraOverlaySettings.KEY_SIZE, scale.roundToInt())
                        .apply()
                    return true
                }
            },
        )

        box.setOnTouchListener { _, e ->
            pinch.onTouchEvent(e)
            val dx = e.rawX - ax
            val dy = e.rawY - ay
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    ax = e.rawX
                    ay = e.rawY
                    ox = x
                    oy = y
                    moved = false
                }
                MotionEvent.ACTION_POINTER_DOWN -> moved = true
                MotionEvent.ACTION_POINTER_UP -> {
                    val idx = if (e.actionIndex == 0) 1 else 0
                    if (idx < e.pointerCount) {
                        ax = e.getRawX(idx)
                        ay = e.getRawY(idx)
                        ox = x
                        oy = y
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(dx, dy) > dp(6f)) moved = true
                    if (moved && e.pointerCount == 1 &&
                        (mini || !yes(CameraOverlaySettings.KEY_LOCK))
                    ) {
                        move(
                            ox + dx / max(1, sw - lp.width),
                            oy + dy / max(1, sh - lp.height),
                        )
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        prefs.edit()
                            .putFloat(CameraOverlaySettings.KEY_X, x)
                            .putFloat(CameraOverlaySettings.KEY_Y, y)
                            .apply()
                    } else if (mini) {
                        minimize()
                    } else if (controls.visibility != View.VISIBLE) {
                        controls.visibility = View.VISIBLE
                        box.removeCallbacks(hideRunnable)
                        box.postDelayed(hideRunnable, 3500)
                    } else {
                        hideRunnable.run()
                    }
                }
            }
            true
        }
    }

    private fun openCamera() {
        releaseCamera()
        if (!running || mini || !video.isAvailable) return
        try {
            val count = Camera.getNumberOfCameras()
            if (count == 0) {
                fail(getString(R.string.camera_err_camera_missing))
                return
            }
            var id = 0
            val info = Camera.CameraInfo()
            var found = false
            val wanted = if (yes(CameraOverlaySettings.KEY_BACK)) {
                Camera.CameraInfo.CAMERA_FACING_BACK
            } else {
                Camera.CameraInfo.CAMERA_FACING_FRONT
            }
            for (i in 0 until count) {
                Camera.getCameraInfo(i, info)
                if (info.facing == wanted) {
                    id = i
                    found = true
                    break
                }
            }
            if (!found) {
                Toast.makeText(this, R.string.camera_err_camera_switch, Toast.LENGTH_SHORT).show()
                id = 0
                Camera.getCameraInfo(id, info)
            }
            front = info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT
            val camera = Camera.open(id)
            cam = camera
            val screenAngle = 90 * windowManager.defaultDisplay.rotation
            val angle = (
                (if (front) 360 - info.orientation else info.orientation) -
                    screenAngle +
                    360 +
                    90 * valInt(CameraOverlaySettings.KEY_ROTATION)
                ).let { ((it % 360) + 360) % 360 }
            camera.setDisplayOrientation(angle)
            val params = camera.parameters
            val target = if (yes(CameraOverlaySettings.KEY_ECO)) 320 * 240 else 1280 * 720
            var best: Camera.Size? = null
            for (size in params.supportedPreviewSizes) {
                if (best == null ||
                    abs(size.width * size.height - target) <
                    abs(best.width * best.height - target)
                ) {
                    best = size
                }
            }
            if (best != null) params.setPreviewSize(best.width, best.height)
            if (params.supportedFocusModes?.contains("continuous-video") == true) {
                params.setFocusMode("continuous-video")
            }
            camera.parameters = params
            val previewWidth = best?.width ?: params.previewSize?.width ?: 0
            val previewHeight = best?.height ?: params.previewSize?.height ?: 0
            bw = if (angle % 180 == 0) previewWidth else previewHeight
            bh = if (angle % 180 == 0) previewHeight else previewWidth
            adjust()
            layoutOverlay()
            camera.setPreviewTexture(video.surfaceTexture)
            camera.setErrorCallback { _, c ->
                if (c === cam) handler.post { fail(getString(R.string.camera_err_camera_lost)) }
            }
            camera.startPreview()
        } catch (e: Exception) {
            fail(getString(R.string.camera_err_camera_open))
        }
    }

    private fun adjust() {
        val camera = cam ?: return
        try {
            val params = camera.parameters
            if (params.isZoomSupported) {
                params.setZoom(
                    (params.maxZoom * valInt(CameraOverlaySettings.KEY_ZOOM) / 100f).roundToInt()
                )
            }
            val flashModes = params.supportedFlashModes
            if (!front && flashModes != null && flashModes.contains("torch")) {
                params.setFlashMode(
                    if (yes(CameraOverlaySettings.KEY_TORCH)) "torch" else "off"
                )
            }
            camera.parameters = params
        } catch (e: Exception) {
            Toast.makeText(this, R.string.camera_err_camera_settings, Toast.LENGTH_SHORT).show()
        }
    }

    private fun transform() {
        if (bh == 0) return
        val f = bw.toFloat() * lp.height / (bh * lp.width)
        val matrix = Matrix()
        matrix.setScale(max(f, 1f), max(1f / f, 1f), lp.width / 2f, lp.height / 2f)
        video.setTransform(matrix)
    }

    private fun fail(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        releaseCamera()
        stopSelf()
    }

    private fun releaseCamera() {
        val camera = cam
        cam = null
        if (camera != null) {
            runCatching { camera.release() }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::box.isInitialized) return
        layoutOverlay()
        openCamera()
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        openCamera()
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        releaseCamera()
        return true
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        transform()
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onDestroy() {
        if (registered) {
            prefs.unregisterOnSharedPreferenceChangeListener(this)
            registered = false
        }
        releaseCamera()
        if (::box.isInitialized) box.removeCallbacks(hideRunnable)
        handler.removeCallbacksAndMessages(null)
        if (viewAdded) {
            runCatching { windowManager.removeView(box) }
            viewAdded = false
        }
        running = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
