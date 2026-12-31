package com.ferdifir.linktok

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputLayout
import kotlin.concurrent.thread

/**
 * Layar utama: satu pekerjaan, menyalakan overlay untuk sesi live.
 *
 * Susunan: status di atas, satu tombol aksi utama menempel di bawah, sumber
 * live dan izin di tengah, sisanya (server, halaman scene) dilipat supaya
 * layar tidak penuh tombol.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var statusDot: View
    private lateinit var statusLabel: TextView
    private lateinit var statusPill: TextView
    private lateinit var statusText: TextView
    private lateinit var btnPrimary: MaterialButton
    private lateinit var scroll: ScrollView
    private lateinit var sourceCard: View
    private lateinit var groupSource: MaterialButtonToggleGroup
    private lateinit var tiktokSection: View
    private lateinit var sociabuzzSection: View
    private lateinit var sociabuzzInput: EditText
    private lateinit var btnSociabuzzTest: MaterialButton
    private lateinit var sociabuzzStatus: TextView
    private lateinit var btnSociabuzzStyle: MaterialButton
    private lateinit var sociabuzzStyleStatus: TextView
    private lateinit var groupSociabuzzStyle: MaterialButtonToggleGroup
    private lateinit var groupMode: MaterialButtonToggleGroup
    private lateinit var modeHint: TextView
    private lateinit var usernameInput: EditText
    private lateinit var apiKeyInput: EditText
    private lateinit var simulateSwitch: MaterialSwitch
    private lateinit var rowSimulate: View
    private lateinit var permOverlaySub: TextView
    private lateinit var permOverlayState: TextView
    private lateinit var permNotifSub: TextView
    private lateinit var permNotifState: TextView
    private lateinit var permBatterySub: TextView
    private lateinit var permBatteryState: TextView
    private lateinit var permCameraSub: TextView
    private lateinit var permCameraState: TextView
    private lateinit var permMicSub: TextView
    private lateinit var permMicState: TextView
    private lateinit var permFilesSub: TextView
    private lateinit var permFilesState: TextView
    private lateinit var rowAdvanced: View
    private lateinit var advancedBody: LinearLayout
    private lateinit var advancedSub: TextView
    private lateinit var advancedChevron: ImageView
    private lateinit var serverStatus: TextView
    private lateinit var serverUrl: TextView
    private lateinit var serverClients: TextView
    private lateinit var btnServerCopy: MaterialButton
    private lateinit var btnServerOpen: MaterialButton
    private lateinit var sceneStatus: TextView
    private lateinit var sceneAssets: TextView
    private lateinit var btnScenePick: MaterialButton
    private lateinit var btnSceneOpen: MaterialButton
    private lateinit var btnSceneEditor: MaterialButton
    private lateinit var btnSceneManage: MaterialButton
    private lateinit var sceneAssetPanel: LinearLayout
    private lateinit var btnSceneAddAsset: MaterialButton
    private lateinit var btnSceneImportFolder: MaterialButton
    private lateinit var btnSceneClearAssets: MaterialButton
    private lateinit var btnSceneRemove: MaterialButton
    private lateinit var cameraSub: TextView
    private lateinit var btnCameraToggle: MaterialButton
    private lateinit var btnCameraSettings: MaterialButton

    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("live_overlay", MODE_PRIVATE) }
    private var mode: String = OverlayService.MODE_BOTH
    private var source: String = OverlayService.SOURCE_TIKTOK
    private var assetsExpanded = false
    private var quotaChecking = false
    private var sociabuzzProbing = false
    private var sociabuzzStyleProbing = false

    private val busListener = LiveBus.Listener { event -> runOnUiThread { onBusEvent(event) } }
    private val scenePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onScenePicked(uri)
    }
    private val assetPicker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        onAssetsPicked(uris)
    }
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        onFolderPicked(uri)
    }
    private val paymentLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) startOverlay()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusDot = findViewById(R.id.status_dot)
        statusLabel = findViewById(R.id.status_label)
        statusPill = findViewById(R.id.status_pill)
        statusText = findViewById(R.id.status_text)
        btnPrimary = findViewById(R.id.btn_primary)
        scroll = findViewById(R.id.scroll)
        sourceCard = findViewById(R.id.source_card)
        groupSource = findViewById(R.id.group_source)
        tiktokSection = findViewById(R.id.tiktok_section)
        sociabuzzSection = findViewById(R.id.sociabuzz_section)
        sociabuzzInput = findViewById(R.id.input_sociabuzz)
        btnSociabuzzTest = findViewById(R.id.btn_sociabuzz_test)
        sociabuzzStatus = findViewById(R.id.sociabuzz_status)
        btnSociabuzzStyle = findViewById(R.id.btn_sociabuzz_style)
        sociabuzzStyleStatus = findViewById(R.id.sociabuzz_style_status)
        groupSociabuzzStyle = findViewById(R.id.group_sociabuzz_style)
        groupMode = findViewById(R.id.group_mode)
        modeHint = findViewById(R.id.mode_hint)
        usernameInput = findViewById(R.id.input_username)
        apiKeyInput = findViewById(R.id.input_apikey)
        simulateSwitch = findViewById(R.id.switch_simulate)
        rowSimulate = findViewById(R.id.row_simulate)
        permOverlaySub = findViewById(R.id.perm_overlay_sub)
        permOverlayState = findViewById(R.id.perm_overlay_state)
        permNotifSub = findViewById(R.id.perm_notif_sub)
        permNotifState = findViewById(R.id.perm_notif_state)
        permBatterySub = findViewById(R.id.perm_battery_sub)
        permBatteryState = findViewById(R.id.perm_battery_state)
        permCameraSub = findViewById(R.id.perm_camera_sub)
        permCameraState = findViewById(R.id.perm_camera_state)
        permMicSub = findViewById(R.id.perm_mic_sub)
        permMicState = findViewById(R.id.perm_mic_state)
        permFilesSub = findViewById(R.id.perm_files_sub)
        permFilesState = findViewById(R.id.perm_files_state)
        rowAdvanced = findViewById(R.id.row_advanced)
        advancedBody = findViewById(R.id.advanced_body)
        advancedSub = findViewById(R.id.advanced_sub)
        advancedChevron = findViewById(R.id.advanced_chevron)
        serverStatus = findViewById(R.id.server_status)
        serverUrl = findViewById(R.id.server_url)
        serverClients = findViewById(R.id.server_clients)
        btnServerCopy = findViewById(R.id.btn_server_copy)
        btnServerOpen = findViewById(R.id.btn_server_open)
        sceneStatus = findViewById(R.id.scene_status)
        sceneAssets = findViewById(R.id.scene_assets)
        btnScenePick = findViewById(R.id.btn_scene_pick)
        btnSceneOpen = findViewById(R.id.btn_scene_open)
        btnSceneEditor = findViewById(R.id.btn_scene_editor)
        btnSceneManage = findViewById(R.id.btn_scene_manage)
        sceneAssetPanel = findViewById(R.id.scene_asset_panel)
        btnSceneAddAsset = findViewById(R.id.btn_scene_add_asset)
        btnSceneImportFolder = findViewById(R.id.btn_scene_import_folder)
        btnSceneClearAssets = findViewById(R.id.btn_scene_clear_assets)
        btnSceneRemove = findViewById(R.id.btn_scene_remove)
        cameraSub = findViewById(R.id.camera_sub)
        btnCameraToggle = findViewById(R.id.btn_camera_toggle)
        btnCameraSettings = findViewById(R.id.btn_camera_settings)

        // Username & API key disimpan supaya tidak perlu diketik tiap live.
        usernameInput.setText(prefs.getString(KEY_USERNAME, ""))
        apiKeyInput.setText(prefs.getString(KEY_APIKEY, ""))
        sociabuzzInput.setText(prefs.getString(KEY_SOCIABUZZ, ""))
        source = prefs.getString(KEY_SOURCE, OverlayService.SOURCE_TIKTOK) ?: OverlayService.SOURCE_TIKTOK
        groupSource.check(sourceButtonId(source))
        groupSource.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            source = when (checkedId) {
                R.id.btn_source_sociabuzz -> OverlayService.SOURCE_SOCIABUZZ
                else -> OverlayService.SOURCE_TIKTOK
            }
            prefs.edit().putString(KEY_SOURCE, source).apply()
            renderSource()
        }
        btnSociabuzzTest.setOnClickListener { testSociabuzz() }
        btnSociabuzzStyle.setOnClickListener { syncSociabuzzStyle() }
        val styleChoice = SociabuzzAlertConfigStore.styleChoice(this).let {
            if (it in 1..2) it else SociabuzzAlertConfigStore.load(this).style
        }
        groupSociabuzzStyle.check(if (styleChoice == 2) R.id.btn_sb_style_2 else R.id.btn_sb_style_1)
        groupSociabuzzStyle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val style = if (checkedId == R.id.btn_sb_style_2) 2 else 1
            SociabuzzAlertConfigStore.setStyleChoice(this, style)
            renderSociabuzzStyle()
            runCatching { OverlayService.reload(this) }
        }
        mode = prefs.getString(KEY_MODE, OverlayService.MODE_BOTH) ?: OverlayService.MODE_BOTH
        groupMode.check(modeButtonId(mode))
        groupMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            mode = when (checkedId) {
                R.id.btn_mode_overlay -> OverlayService.MODE_OVERLAY
                R.id.btn_mode_server -> OverlayService.MODE_SERVER
                else -> OverlayService.MODE_BOTH
            }
            prefs.edit().putString(KEY_MODE, mode).apply()
            renderMode()
        }

        findViewById<View>(R.id.row_perm_overlay).setOnClickListener { requestOverlay() }
        findViewById<View>(R.id.row_perm_notif).setOnClickListener { requestNotifications() }
        findViewById<View>(R.id.row_perm_battery).setOnClickListener { requestBattery() }
        findViewById<View>(R.id.row_perm_camera).setOnClickListener { requestCamera() }
        findViewById<View>(R.id.row_perm_mic).setOnClickListener { requestMicrophone() }
        findViewById<View>(R.id.row_perm_files).setOnClickListener { requestFiles() }
        rowSimulate.setOnClickListener {
            if (!simulateSwitch.isEnabled) return@setOnClickListener
            simulateSwitch.toggle()
            if (simulateSwitch.isChecked) {
                findViewById<TextInputLayout>(R.id.til_username).error = null
            }
        }
        btnPrimary.setOnClickListener {
            if (OverlayService.running) stopOverlay() else startOverlay()
        }
        findViewById<View>(R.id.row_pack).setOnClickListener {
            startActivity(Intent(this, AlertPackActivity::class.java))
        }
        btnCameraToggle.setOnClickListener {
            if (CameraOverlayService.running) stopCameraOverlay() else startCameraOverlay()
        }
        btnCameraSettings.setOnClickListener {
            startActivity(Intent(this, CameraSettingsActivity::class.java))
        }
        rowAdvanced.setOnClickListener { setAdvancedExpanded(advancedBody.visibility != View.VISIBLE) }
        if (intent.getBooleanExtra("scenes", false)) {
            setAdvancedExpanded(true)
            val scroll = findViewById<android.widget.ScrollView>(R.id.scroll)
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }

        btnServerCopy.setOnClickListener { copyServerUrl() }
        btnServerOpen.setOnClickListener { openTestPage() }
        findViewById<View>(R.id.choose_project).setOnClickListener {
            val projects = SceneStore.projects(this)
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Pilih scene")
                .setItems(projects.values.toTypedArray()) { _, i ->
                    if (!OverlayService.running) {
                        SceneStore.select(this, projects.keys.elementAt(i))
                        renderScene()
                    }
                }.show()
        }
        btnScenePick.setOnClickListener { scenePicker.launch(arrayOf("*/*")) }
        btnSceneOpen.setOnClickListener { openScenePage() }
        btnSceneEditor.setOnClickListener {
            startActivity(Intent(this, SceneEditorActivity::class.java))
        }
        btnSceneManage.setOnClickListener { setAssetsExpanded(!assetsExpanded) }
        btnSceneAddAsset.setOnClickListener { assetPicker.launch(arrayOf("*/*")) }
        btnSceneImportFolder.setOnClickListener { folderPicker.launch(null) }
        btnSceneClearAssets.setOnClickListener { confirmClearSceneAssets() }
        btnSceneRemove.setOnClickListener { confirmRemoveScene() }

        renderMode()
        renderRunning()
        renderCamera()
        requestNotificationsIfNeeded()
    }

    private fun modeButtonId(value: String): Int = when (value) {
        OverlayService.MODE_OVERLAY -> R.id.btn_mode_overlay
        OverlayService.MODE_SERVER -> R.id.btn_mode_server
        else -> R.id.btn_mode_both
    }

    private fun sourceButtonId(value: String): Int = when (value) {
        OverlayService.SOURCE_SOCIABUZZ -> R.id.btn_source_sociabuzz
        else -> R.id.btn_source_tiktok
    }

    override fun onStart() {
        super.onStart()
        LiveBus.register(busListener)
    }

    override fun onStop() {
        super.onStop()
        LiveBus.unregister(busListener)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionLabels()
        renderRunning()
        renderCamera()
        renderSociabuzzStyle()
    }

    // -- UI state ----------------------------------------------------------

    /** Satu tombol utama: "Mulai ..." saat diam, "Hentikan" saat service jalan. */
    private fun updatePrimaryButton() {
        val running = OverlayService.running
        if (running) {
            btnPrimary.setText(R.string.stop_service)
            btnPrimary.setIconResource(R.drawable.ic_stop)
        } else {
            btnPrimary.setText(
                when (mode) {
                    OverlayService.MODE_OVERLAY -> R.string.start_overlay
                    OverlayService.MODE_SERVER -> R.string.start_server
                    else -> R.string.start_both
                }
            )
            btnPrimary.setIconResource(R.drawable.ic_play)
        }
    }

    /** Saat service jalan, sumber live dan mode dikunci supaya tidak ambigu. */
    private fun renderRunning() {
        val running = OverlayService.running
        updatePrimaryButton()
        btnPrimary.isEnabled = !quotaChecking
        groupSource.isEnabled = !running
        for (i in 0 until groupSource.childCount) {
            groupSource.getChildAt(i).isEnabled = !running
        }
        sociabuzzInput.isEnabled = !running
        btnSociabuzzTest.isEnabled = !running && !sociabuzzProbing
        btnSociabuzzStyle.isEnabled = !running && !sociabuzzStyleProbing
        groupSociabuzzStyle.isEnabled = !running
        for (i in 0 until groupSociabuzzStyle.childCount) {
            groupSociabuzzStyle.getChildAt(i).isEnabled = !running
        }
        groupMode.isEnabled = !running
        for (i in 0 until groupMode.childCount) {
            groupMode.getChildAt(i).isEnabled = !running
        }
        usernameInput.isEnabled = !running
        apiKeyInput.isEnabled = !running
        simulateSwitch.isEnabled = !running
        rowSimulate.isEnabled = !running
        rowSimulate.isClickable = !running
        sourceCard.alpha = if (running) 0.55f else 1f
        renderServer()
    }

    /** Tampilkan kolom sesuai sumber event terpilih. */
    private fun renderSource() {
        val tiktok = source == OverlayService.SOURCE_TIKTOK
        tiktokSection.visibility = if (tiktok) View.VISIBLE else View.GONE
        sociabuzzSection.visibility = if (tiktok) View.GONE else View.VISIBLE
        if (tiktok) {
            findViewById<TextInputLayout>(R.id.til_sociabuzz).error = null
        } else {
            findViewById<TextInputLayout>(R.id.til_username).error = null
        }
        renderRunning()
    }

    /** Sesuaikan kontrol dengan mode terpilih (Overlay/WebSocket/Keduanya). */
    private fun renderMode() {
        modeHint.setText(
            when (mode) {
                OverlayService.MODE_OVERLAY -> R.string.mode_hint_overlay
                OverlayService.MODE_SERVER -> R.string.mode_hint_server
                else -> R.string.mode_hint_both
            }
        )
        renderSource()
        updatePrimaryButton()
        renderServer()
        refreshPermissionLabels()
    }

    private fun setAdvancedExpanded(expanded: Boolean) {
        advancedBody.visibility = if (expanded) View.VISIBLE else View.GONE
        advancedChevron.rotation = if (expanded) 90f else 0f
    }
    private fun renderServer() {
        val on = EventServer.running
        serverStatus.setText(
            when {
                on -> R.string.server_on
                mode == OverlayService.MODE_OVERLAY -> R.string.server_off_overlay_mode
                else -> R.string.server_off
            }
        )
        serverUrl.text = when {
            on -> EventServer.wsUrl
            EventServer.lastError.isNotBlank() -> EventServer.lastError
            else -> getString(R.string.server_url_inactive)
        }
        serverClients.text = when {
            !on -> ""
            EventServer.clients == 0 -> getString(R.string.server_clients_none)
            else -> "${EventServer.clients} aplikasi terhubung"
        }
        advancedSub.text = when {
            on -> getString(R.string.advanced_sub_on, EventServer.wsUrl)
            mode == OverlayService.MODE_OVERLAY -> getString(R.string.advanced_sub_off_overlay)
            else -> getString(R.string.advanced_sub_off)
        }
        btnServerCopy.isEnabled = on
        btnServerOpen.isEnabled = on
        renderScene()
    }

    private fun setAssetsExpanded(expanded: Boolean) {
        assetsExpanded = expanded
        sceneAssetPanel.visibility = if (expanded) View.VISIBLE else View.GONE
        btnSceneManage.setText(if (expanded) R.string.scene_manage_done else R.string.scene_manage)
    }

    private fun renderScene() {
        val hasFile = SceneStore.exists(this)
        val assets = SceneStore.assetCount(this)
        SceneCover.bind(findViewById(R.id.project_cover), SceneStore.active(this))
        findViewById<android.widget.Button>(R.id.choose_project).apply {
            isEnabled = !OverlayService.running
            text = "Scene: " + SceneStore.projects(context)[SceneStore.active(context)] + "   ▾"
        }
        sceneStatus.text = if (hasFile) {
            getString(R.string.scene_ready, SceneStore.displayName(this))
        } else {
            getString(R.string.scene_empty)
        }
        sceneAssets.text = if (assets == 0) {
            getString(R.string.scene_assets_none)
        } else {
            getString(R.string.scene_assets_ready, assets)
        }
        btnScenePick.setText(if (hasFile) R.string.scene_replace else R.string.scene_pick)
        btnSceneOpen.visibility = if (hasFile) View.VISIBLE else View.GONE
        btnSceneOpen.isEnabled = EventServer.running && hasFile
        btnSceneManage.visibility = if (hasFile) View.VISIBLE else View.GONE
        btnSceneRemove.visibility = if (hasFile) View.VISIBLE else View.GONE
        btnSceneClearAssets.visibility = if (assets > 0) View.VISIBLE else View.GONE
        btnSceneAddAsset.isEnabled = hasFile
        btnSceneImportFolder.isEnabled = hasFile
        if (!hasFile) {
            assetsExpanded = false
            sceneAssetPanel.visibility = View.GONE
            btnSceneManage.setText(R.string.scene_manage)
        } else {
            sceneAssetPanel.visibility = if (assetsExpanded) View.VISIBLE else View.GONE
        }
    }

    private fun onScenePicked(uri: Uri?) {
        if (uri == null) return
        thread(name = "linktok-scene") {
            val result = SceneStore.saveHtml(applicationContext, uri)
            runOnUiThread {
                result.onSuccess { name ->
                    Toast.makeText(this, "Halaman scene disimpan: $name", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(this, err.message ?: "Gagal menyimpan file", Toast.LENGTH_LONG).show()
                }
                renderScene()
            }
        }
    }

    private fun onAssetsPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        thread(name = "linktok-scene") {
            var ok = 0
            var fail = ""
            for (uri in uris) {
                SceneStore.saveAsset(applicationContext, uri)
                    .onSuccess { ok++ }
                    .onFailure { fail = it.message ?: "gagal" }
            }
            runOnUiThread {
                val msg = when {
                    ok > 0 && fail.isEmpty() -> "$ok aset ditambahkan"
                    ok > 0 -> "$ok aset ditambahkan, sebagian gagal: $fail"
                    else -> "Gagal menambah aset: $fail"
                }
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                renderScene()
            }
        }
    }

    private fun onFolderPicked(uri: Uri?) {
        if (uri == null) return
        thread(name = "linktok-scene") {
            val result = SceneStore.importTree(applicationContext, uri)
            runOnUiThread {
                result.onSuccess { count ->
                    Toast.makeText(this, "$count aset diimpor dari folder", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(this, err.message ?: "Gagal mengimpor folder", Toast.LENGTH_LONG).show()
                }
                renderScene()
            }
        }
    }

    private fun confirmClearSceneAssets() {
        showDeleteConfirm(
            R.string.scene_clear_assets_confirm_title,
            R.string.scene_clear_assets_confirm_body,
        ) { clearSceneAssets() }
    }

    private fun clearSceneAssets() {
        SceneStore.clearAssets(this)
        renderScene()
        Toast.makeText(this, "Aset pendamping dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun confirmRemoveScene() {
        showDeleteConfirm(
            R.string.scene_remove_confirm_title,
            R.string.scene_remove_confirm_body,
        ) { removeScene() }
    }

    private fun showDeleteConfirm(title: Int, body: Int, onConfirm: () -> Unit) {
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ -> onConfirm() }
            .create()
        dialog.show()
        dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            ?.setTextColor(ContextCompat.getColor(this, R.color.accent_soft))
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE)
            ?.setTextColor(ContextCompat.getColor(this, R.color.text_dim))
    }

    private fun removeScene() {
        SceneStore.clear(this)
        renderScene()
        Toast.makeText(this, "Halaman scene dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun openScenePage() {
        if (!EventServer.running) {
            Toast.makeText(this, "Tekan Mulai dulu", Toast.LENGTH_SHORT).show()
            return
        }
        if (!SceneStore.exists(this)) {
            Toast.makeText(this, "Pilih file HTML dulu", Toast.LENGTH_SHORT).show()
            return
        }
        val port = EventServer.wsUrl.substringAfterLast(':').substringBefore("/")
        startActivity(
            SceneWebViewActivity.intentFor(this, SceneWebViewActivity.sceneUrl(port))
        )
    }

    private fun copyServerUrl() {
        if (!EventServer.running) return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("linktok", EventServer.wsUrl))
        Toast.makeText(this, "Alamat WebSocket disalin", Toast.LENGTH_SHORT).show()
    }

    private fun openTestPage() {
        if (!EventServer.running) {
            Toast.makeText(this, "Tekan Mulai dulu", Toast.LENGTH_SHORT).show()
            return
        }
        val port = EventServer.wsUrl.substringAfterLast(':').substringBefore("/")
        startActivity(
            SceneWebViewActivity.intentFor(this, "http://127.0.0.1:$port/")
        )
    }

    private fun refreshPermissionLabels() {
        val serverOnly = mode == OverlayService.MODE_SERVER
        setPermState(
            permOverlayState,
            permOverlaySub,
            canOverlay(),
            optional = serverOnly,
            okText = getString(R.string.perm_overlay_ok),
            needText = getString(if (serverOnly) R.string.perm_overlay_optional else R.string.perm_overlay_need),
        )
        setPermState(
            permNotifState,
            permNotifSub,
            notificationsGranted(),
            optional = false,
            okText = getString(R.string.perm_notif_ok),
            needText = getString(R.string.perm_notif_need),
        )
        setPermState(
            permBatteryState,
            permBatterySub,
            isIgnoringBattery(),
            optional = false,
            okText = getString(R.string.perm_battery_ok),
            needText = getString(R.string.perm_battery_need),
        )
        setPermState(
            permCameraState,
            permCameraSub,
            cameraGranted(),
            optional = false,
            okText = getString(R.string.perm_camera_ok),
            needText = getString(R.string.perm_camera_need),
        )
        setPermState(
            permMicState,
            permMicSub,
            microphoneGranted(),
            optional = false,
            okText = getString(R.string.perm_mic_ok),
            needText = getString(R.string.perm_mic_need),
        )
        setPermState(
            permFilesState,
            permFilesSub,
            filesGranted(),
            optional = false,
            okText = getString(R.string.perm_files_ok),
            needText = getString(R.string.perm_files_need),
        )
    }

    private fun setPermState(
        state: TextView,
        sub: TextView,
        granted: Boolean,
        optional: Boolean,
        okText: String,
        needText: String,
    ) {
        sub.text = if (granted) okText else needText
        when {
            granted -> {
                state.setText(R.string.perm_state_ok)
                state.setTextColor(ContextCompat.getColor(this, R.color.ok))
            }
            optional -> {
                state.setText(R.string.perm_state_optional)
                state.setTextColor(ContextCompat.getColor(this, R.color.text_dim))
            }
            else -> {
                state.setText(R.string.perm_state_need)
                state.setTextColor(ContextCompat.getColor(this, R.color.accent_soft))
            }
        }
    }

    private fun renderStatus(label: String, text: String, pill: String, dot: Int, pillBg: Int, pillFg: Int) {
        statusLabel.text = label
        statusText.text = text
        statusPill.text = pill
        statusDot.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, dot))
        statusPill.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, pillBg))
        statusPill.setTextColor(ContextCompat.getColor(this, pillFg))
    }

    private fun showIdle(text: String = getString(R.string.status_idle)) =
        renderStatus("Belum berjalan", text, "SIAP", R.color.dot_idle_on_dark, R.color.surface_2, R.color.text_dim)

    private fun showLive(text: String) =
        renderStatus("Tersambung", text, "LIVE", R.color.ok_on_dark, R.color.ok_container, R.color.ok)

    private fun showWaiting(text: String) =
        renderStatus("Menunggu", text, "MENUNGGU", R.color.warn_on_dark, R.color.warn_container, R.color.warn)

    private fun showError(text: String) =
        renderStatus("Gagal menyambung", text, "GAGAL", R.color.accent_on_dark, R.color.accent_container, R.color.accent_soft)

    private fun onBusEvent(event: LiveEvent) {
        if (event.type == "server") {
            renderServer()
            return
        }
        if (event.type == LiveEvent.TYPE_STATUS) {
            val message = event.message.ifBlank { event.state }
            when (event.state) {
                "connected" -> showLive(message)
                "connecting", "waiting" -> showWaiting(message)
                "error" -> showError(message)
                else -> showIdle(message.ifBlank { getString(R.string.status_idle) })
            }
            renderRunning()
            return
        }
        val who = if (event.username.isBlank()) "" else " ${event.username}"
        showLive("Terakhir: ${typeLabel(event.type)}$who".trim())
        renderRunning()
    }

    private fun typeLabel(type: String): String = when (type) {
        LiveEvent.TYPE_FOLLOW -> "Follow"
        LiveEvent.TYPE_GIFT -> "Gift"
        LiveEvent.TYPE_DONATION -> "Donasi"
        LiveEvent.TYPE_LIKE -> "Like"
        LiveEvent.TYPE_COMMENT -> "Komentar"
        LiveEvent.TYPE_JOIN -> "Join"
        LiveEvent.TYPE_SHARE -> "Share"
        LiveEvent.TYPE_ROOM -> "Penonton"
        else -> type
    }

    // -- izin --------------------------------------------------------------

    private fun canOverlay(): Boolean = Settings.canDrawOverlays(this)

    private fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun cameraGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun microphoneGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun filesGranted(): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
            granted(Manifest.permission.READ_MEDIA_IMAGES) &&
                granted(Manifest.permission.READ_MEDIA_VIDEO) ||
                granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
            granted(Manifest.permission.READ_MEDIA_IMAGES) &&
                granted(Manifest.permission.READ_MEDIA_VIDEO)
        else -> granted(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun filePermissionsForDevice(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun requestFiles() {
        if (filesGranted()) {
            Toast.makeText(this, "Izin file/galeri sudah aktif", Toast.LENGTH_SHORT).show()
            refreshPermissionLabels()
            return
        }
        ActivityCompat.requestPermissions(
            this,
            filePermissionsForDevice(),
            REQUEST_FILES,
        )
    }

    private fun requestOverlay() {
        if (canOverlay()) {
            Toast.makeText(this, "Izin overlay sudah aktif", Toast.LENGTH_SHORT).show()
            refreshPermissionLabels()
            return
        }
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName"),
                )
            )
        }.onFailure {
            Toast.makeText(this, "Buka Pengaturan > Aplikasi > Tampil di atas aplikasi lain", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                100,
            )
        } else {
            Toast.makeText(this, "Notifikasi tidak perlu izin di Android versi ini", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestNotificationsIfNeeded() {
        if (!notificationsGranted()) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                100,
            )
        }
    }

    private fun requestCamera() {
        if (cameraGranted()) {
            Toast.makeText(this, "Izin kamera sudah aktif", Toast.LENGTH_SHORT).show()
            refreshPermissionLabels()
            return
        }
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.CAMERA),
            REQUEST_CAMERA,
        )
    }

    private fun requestMicrophone() {
        if (microphoneGranted()) {
            Toast.makeText(this, "Izin mikrofon sudah aktif", Toast.LENGTH_SHORT).show()
            refreshPermissionLabels()
            return
        }
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.RECORD_AUDIO),
            REQUEST_MIC,
        )
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val denied = grantResults.isNotEmpty() &&
            grantResults.any { it != PackageManager.PERMISSION_GRANTED }
        if (requestCode == REQUEST_CAMERA_OVERLAY) {
            val allGranted = grantResults.isNotEmpty() &&
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            if (allGranted) {
                startCameraOverlay()
            } else {
                Toast.makeText(this, R.string.camera_perm_denied, Toast.LENGTH_SHORT).show()
            }
            refreshPermissionLabels()
            return
        }
        if (denied && requestCode == REQUEST_CAMERA) {
            Toast.makeText(this, R.string.perm_camera_denied, Toast.LENGTH_SHORT).show()
        } else if (denied && requestCode == REQUEST_MIC) {
            Toast.makeText(this, R.string.perm_mic_denied, Toast.LENGTH_SHORT).show()
        } else if (denied && requestCode == REQUEST_FILES) {
            Toast.makeText(this, R.string.perm_files_denied, Toast.LENGTH_SHORT).show()
        }
        refreshPermissionLabels()
    }

    private fun isIgnoringBattery(): Boolean {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun requestBattery() {
        if (isIgnoringBattery()) {
            Toast.makeText(this, "Aplikasi sudah bebas dari pembatasan baterai", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName"),
                )
            )
        }.onFailure {
            Toast.makeText(this, "Buka Pengaturan > Baterai > Jangan batasi aplikasi ini", Toast.LENGTH_LONG).show()
        }
    }

    // -- start / stop ------------------------------------------------------

    private fun testSociabuzz() {
        if (sociabuzzProbing) return
        val link = sociabuzzInput.text.toString().trim()
        if (SociabuzzClient.parseChannelId(link) == null) {
            findViewById<TextInputLayout>(R.id.til_sociabuzz).error = getString(R.string.sociabuzz_invalid)
            return
        }
        findViewById<TextInputLayout>(R.id.til_sociabuzz).error = null
        prefs.edit().putString(KEY_SOCIABUZZ, link).apply()
        sociabuzzProbing = true
        btnSociabuzzTest.isEnabled = false
        btnSociabuzzTest.setText(R.string.sociabuzz_testing)
        sociabuzzStatus.setText(R.string.sociabuzz_testing)
        thread(name = "linktok-sociabuzz-test") {
            val result = runCatching { SociabuzzClient.probe(link) }
            runOnUiThread {
                sociabuzzProbing = false
                btnSociabuzzTest.isEnabled = !OverlayService.running
                btnSociabuzzTest.setText(R.string.sociabuzz_test)
                result.onSuccess { msg ->
                    sociabuzzStatus.text = msg
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    val msg = "Gagal: ${err.message ?: "tidak tersambung"}"
                    sociabuzzStatus.text = msg
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    /**
     * Ambil gambar/style alert dari halaman overlay Sociabuzz (warna, GIF,
     * suara) lalu simpan — dipakai renderer native Style 1/2.
     */
    private fun syncSociabuzzStyle() {
        if (sociabuzzStyleProbing) return
        val link = sociabuzzInput.text.toString().trim()
        val id = SociabuzzClient.parseChannelId(link)
        if (id == null) {
            findViewById<TextInputLayout>(R.id.til_sociabuzz).error = getString(R.string.sociabuzz_invalid)
            return
        }
        findViewById<TextInputLayout>(R.id.til_sociabuzz).error = null
        prefs.edit().putString(KEY_SOCIABUZZ, link).apply()
        sociabuzzStyleProbing = true
        btnSociabuzzStyle.isEnabled = false
        btnSociabuzzStyle.setText(R.string.sociabuzz_style_syncing)
        thread(name = "linktok-sociabuzz-style") {
            val result = runCatching { SociabuzzAlertConfigFetcher.fetch(id) }
            runOnUiThread {
                sociabuzzStyleProbing = false
                btnSociabuzzStyle.isEnabled = !OverlayService.running
                btnSociabuzzStyle.setText(R.string.sociabuzz_style_sync)
                result.onSuccess { res ->
                    SociabuzzAlertConfigStore.save(this, res.config)
                    renderSociabuzzStyle()
                    runCatching { OverlayService.reload(this) }
                    Toast.makeText(this, "Gaya alert diambil dari dashboard", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    val msg = getString(
                        R.string.sociabuzz_style_fail,
                        err.message ?: "tidak tersambung",
                    )
                    sociabuzzStyleStatus.text = msg
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    /** Tampilkan status gaya alert Sociabuzz yang tersimpan. */
    private fun renderSociabuzzStyle() {
        val cfg = SociabuzzAlertConfigStore.loadEffective(this)
        val styleBtn = if (cfg.style == 2) R.id.btn_sb_style_2 else R.id.btn_sb_style_1
        if (groupSociabuzzStyle.checkedButtonId != styleBtn) groupSociabuzzStyle.check(styleBtn)
        sociabuzzStyleStatus.text = if (cfg.fromRemote) {
            getString(
                R.string.sociabuzz_style_ok,
                cfg.style,
                if (cfg.style == 2) "kartu" else "teks",
            ) + buildString {
                if (cfg.minAmountToShow > 0) append(", min Rp${fmt(cfg.minAmountToShow)}")
                if (!cfg.gifActive) append(", GIF mati")
                if (cfg.fromText.isNotBlank()) append(", \"${cfg.fromText}\"")
            }
        } else {
            getString(R.string.sociabuzz_style_missing)
        }
        btnSociabuzzStyle.isEnabled = !OverlayService.running && !sociabuzzStyleProbing
    }

    private fun fmt(n: Long): String =
        java.text.NumberFormat.getIntegerInstance(java.util.Locale("id", "ID")).format(n)

    /**
     * Sinkron gaya alert diam-diam saat mulai (di latar). Gagal → pakai
     * konfigurasi tersimpan / default, tidak mengganggu start.
     */
    private fun refreshSociabuzzStyle(link: String) {
        val id = SociabuzzClient.parseChannelId(link) ?: return
        thread(name = "linktok-sociabuzz-style") {
            runCatching { SociabuzzAlertConfigFetcher.fetch(id) }
                .onSuccess { res ->
                    SociabuzzAlertConfigStore.save(applicationContext, res.config)
                    runCatching { OverlayService.reload(applicationContext) }
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) renderSociabuzzStyle()
                    }
                }
        }
    }

    private fun startOverlay() {
        if (OverlayService.includesOverlay(mode) && !canOverlay()) {
            Toast.makeText(this, "Beri izin overlay dulu", Toast.LENGTH_LONG).show()
            requestOverlay()
            return
        }
        if (source == OverlayService.SOURCE_SOCIABUZZ) {
            val link = sociabuzzInput.text.toString().trim()
            if (SociabuzzClient.parseChannelId(link) == null) {
                findViewById<TextInputLayout>(R.id.til_sociabuzz).error =
                    getString(R.string.sociabuzz_invalid)
                scroll.smoothScrollTo(0, 0)
                return
            }
            findViewById<TextInputLayout>(R.id.til_sociabuzz).error = null
            prefs.edit().putString(KEY_SOCIABUZZ, link).apply()
            beginStart("", "", simulate = false, source = OverlayService.SOURCE_SOCIABUZZ, sociabuzzUrl = link)
            // Gaya alert ikut dashboard: ambil di latar saat mulai (tidak
            // menahan start kalau jaringan lambat).
            refreshSociabuzzStyle(link)
            return
        }
        val username = usernameInput.text.toString().trim()
        val apiKey = apiKeyInput.text.toString().trim()
        val simulate = simulateSwitch.isChecked
        if (!simulate && username.isEmpty()) {
            findViewById<TextInputLayout>(R.id.til_username).error =
                "Isi username, atau nyalakan mode simulasi"
            scroll.smoothScrollTo(0, 0)
            return
        }
        findViewById<TextInputLayout>(R.id.til_username).error = null
        if (simulate) {
            beginStart(username, apiKey, simulate = true)
            return
        }
        if (LiveQuota.isDebugBuild(this)) {
            beginStart(username, apiKey, simulate = false)
            return
        }
        if (quotaChecking) return
        quotaChecking = true
        btnPrimary.isEnabled = false
        showWaiting("Memeriksa kuota live…")
        LiveQuota.checkCanStart(this) { result ->
            quotaChecking = false
            btnPrimary.isEnabled = true
            if (isFinishing || isDestroyed) return@checkCanStart
            when (result) {
                is LiveQuota.CheckResult.Allowed -> {
                    beginStart(username, apiKey, simulate = false)
                }
                is LiveQuota.CheckResult.Blocked -> {
                    showIdle("Akses live belum aktif.")
                    val priceLabel = if (result.price > 0L) {
                        "Rp" + java.text.NumberFormat.getIntegerInstance(java.util.Locale("id", "ID"))
                            .format(result.price) + " / 30 hari"
                    } else {
                        "30 hari"
                    }
                    MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.quota_blocked_title)
                        .setMessage(getString(R.string.quota_blocked_body) + "\n\nHarga: " + priceLabel)
                        .setPositiveButton(R.string.quota_pay_qris) { _, _ ->
                            paymentLauncher.launch(Intent(this, PaymentActivity::class.java))
                        }
                        .setNegativeButton(R.string.quota_pay_later, null)
                        .show()
                }
                is LiveQuota.CheckResult.Error -> {
                    showIdle("Akses belum bisa diperiksa.")
                    MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.quota_error_title)
                        .setMessage(R.string.quota_error_body)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                }
            }
        }
    }

    private fun beginStart(
        username: String,
        apiKey: String,
        simulate: Boolean,
        source: String = OverlayService.SOURCE_TIKTOK,
        sociabuzzUrl: String = "",
    ) {
        prefs.edit().putString(KEY_USERNAME, username).putString(KEY_APIKEY, apiKey).apply()
        OverlayService.start(this, username, apiKey, simulate, mode, source, sociabuzzUrl)
        showWaiting("Menyambung… buka game/aplikasi lain.")
        handler.postDelayed({ renderRunning() }, 600)
    }

    private fun stopOverlay() {
        OverlayService.stop(this)
        showIdle("Overlay dihentikan.")
        handler.postDelayed({ renderRunning() }, 400)
    }

    // -- kamera overlay lokal (mandiri, tanpa server) ----------------------

    private fun startCameraOverlay() {
        if (!cameraGranted()) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                REQUEST_CAMERA_OVERLAY,
            )
            return
        }
        if (!canOverlay()) {
            Toast.makeText(this, R.string.camera_msg_overlay_needed, Toast.LENGTH_LONG).show()
            requestOverlay()
            return
        }
        CameraOverlayService.start(this)
        handler.postDelayed({ renderCamera() }, 500)
    }

    private fun stopCameraOverlay() {
        CameraOverlayService.stop(this)
        handler.postDelayed({ renderCamera() }, 250)
    }

    private fun renderCamera() {
        val running = CameraOverlayService.running
        cameraSub.setText(
            if (running) R.string.camera_main_sub_on else R.string.camera_main_sub_off
        )
        btnCameraToggle.setText(
            if (running) R.string.camera_stop else R.string.camera_start
        )
    }

    private companion object {
        const val KEY_USERNAME = "username"
        const val KEY_APIKEY = "apikey"
        const val KEY_MODE = "mode"
        const val KEY_SOURCE = "source"
        const val KEY_SOCIABUZZ = "sociabuzz"
        const val REQUEST_CAMERA = 101
        const val REQUEST_MIC = 102
        const val REQUEST_FILES = 103
        const val REQUEST_CAMERA_OVERLAY = 104
    }
}
