package com.ferdifir.linktok

import android.content.Intent
import android.content.res.Resources
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import java.util.concurrent.Executors

/**
 * Editor kode untuk halaman scene: mengedit HTML utama (yang tampil dengan
 * nama aslinya), menambah file pendamping (CSS/JS/…), dan mengelola file di
 * folder scene. Memakai Sora Editor + Monarch untuk pewarnaan sintaks.
 *
 * Semua perubahan ditulis ke [SceneStore] secara atomik; simpan otomatis
 * berjalan saat pindah file atau saat activity berhenti.
 */
class SceneEditorActivity : AppCompatActivity() {

    private lateinit var editor: CodeEditor
    private lateinit var fileName: TextView
    private lateinit var fileStatus: TextView
    private lateinit var btnSave: MaterialButton
    private lateinit var btnMore: MaterialButton
    private lateinit var fileScroll: HorizontalScrollView
    private lateinit var fileTabs: LinearLayout
    private lateinit var emptyState: LinearLayout

    private val io = Executors.newSingleThreadExecutor { r ->
        Thread(r, "linktok-scene-editor").apply { isDaemon = true }
    }

    private var files: List<String> = emptyList()
    private var currentRel: String? = null
    private var dirty = false
    private var statusNote: String? = null
    private var loadToken = 0

    private val importPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) importFile(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scene_editor)

        editor = findViewById(R.id.code_editor)
        fileName = findViewById(R.id.editor_file_name)
        fileStatus = findViewById(R.id.editor_status)
        btnSave = findViewById(R.id.btn_save)
        btnMore = findViewById(R.id.btn_more)
        fileScroll = findViewById(R.id.file_scroll)
        fileTabs = findViewById(R.id.file_tabs)
        emptyState = findViewById(R.id.editor_empty)

        setupEditor()

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        btnSave.setOnClickListener { saveCurrent() }
        btnMore.setOnClickListener { showMoreMenu() }
        findViewById<View>(R.id.btn_empty_new).setOnClickListener { promptNewFile() }
        findViewById<View>(R.id.btn_empty_import).setOnClickListener { launchImport() }

        renderHeader()
        loadInitialFiles()
    }

    private fun setupEditor() {
        val init = runCatching { SceneEditorSupport.ensure(applicationContext) }
        if (init.isSuccess) {
            runCatching { editor.colorScheme = SceneEditorSupport.scheme() }
        } else {
            Log.w("SceneEditor", "Gaya bahasa editor gagal dimuat", init.exceptionOrNull())
        }
        editor.setTextSize(14f)
        editor.setTypefaceText(Typeface.MONOSPACE)
        editor.setWordwrap(true)
        editor.setTabWidth(4)
        editor.setLineNumberEnabled(true)
        editor.setHighlightCurrentLine(true)
        editor.setHighlightBracketPair(true)
        editor.setLigatureEnabled(false)
        editor.setLineSpacing(2f, 1.08f)
        editor.setUndoEnabled(true)
        editor.setEditorLanguage(null)

        editor.subscribeEvent(ContentChangeEvent::class.java) { event, _ ->
            if (event.action != ContentChangeEvent.ACTION_SET_NEW_TEXT) markDirty()
        }
    }

    // -- pemuatan awal & daftar file ---------------------------------------

    private fun loadInitialFiles() {
        io.execute {
            val list = SceneStore.listFiles(applicationContext)
            runOnUiThread {
                if (gone()) return@runOnUiThread
                files = list
                if (list.isEmpty()) {
                    showEmpty()
                } else {
                    renderTabs()
                    val preferred = list.firstOrNull { it == SceneStore.MAIN_FILE } ?: list.first()
                    loadFile(preferred)
                }
            }
        }
    }

    private fun refreshFiles(selectRel: String? = null) {
        io.execute {
            val list = SceneStore.listFiles(applicationContext)
            runOnUiThread {
                if (gone()) return@runOnUiThread
                files = list
                if (list.isEmpty()) {
                    loadToken++
                    showEmpty()
                    return@runOnUiThread
                }
                val target = when {
                    selectRel != null && selectRel in list -> selectRel
                    currentRel != null && currentRel in list -> currentRel!!
                    SceneStore.MAIN_FILE in list -> SceneStore.MAIN_FILE
                    else -> list.first()
                }
                renderTabs()
                if (target != currentRel) {
                    if (dirty) saveCurrent()
                    loadFile(target)
                } else {
                    renderHeader()
                }
            }
        }
    }

    private fun loadFile(rel: String) {
        val token = ++loadToken
        statusNote = getString(R.string.editor_status_loading, labelFor(rel))
        renderHeader()
        io.execute {
            val res = SceneStore.readText(applicationContext, rel)
            runOnUiThread {
                if (gone() || token != loadToken) return@runOnUiThread
                res.onSuccess { text -> showFile(rel, text) }
                    .onFailure { err ->
                        val msg = getString(
                            R.string.editor_open_failed,
                            labelFor(rel),
                            err.message ?: "?",
                        )
                        val loading = getString(R.string.editor_status_loading, labelFor(rel))
                        if (currentRel == null) {
                            statusNote = msg
                        } else if (statusNote == loading) {
                            statusNote = null
                        }
                        renderHeader()
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    private fun showFile(rel: String, text: String) {
        val language = runCatching { SceneEditorSupport.languageForFile(rel) }.getOrNull()
        editor.setEditorLanguage(language)
        editor.setText(text)
        editor.setSelection(0, 0, false)
        editor.visibility = View.VISIBLE
        emptyState.visibility = View.GONE
        currentRel = rel
        dirty = false
        statusNote = null
        renderTabs()
        renderHeader()
    }

    private fun showEmpty() {
        currentRel = null
        dirty = false
        statusNote = null
        runCatching { editor.setEditorLanguage(null) }
        editor.setText("")
        editor.visibility = View.GONE
        emptyState.visibility = View.VISIBLE
        fileTabs.removeAllViews()
        fileScroll.visibility = View.GONE
        renderHeader()
    }

    private fun selectFile(rel: String) {
        if (rel == currentRel) return
        if (dirty) saveCurrent()
        loadFile(rel)
    }

    // -- simpan -------------------------------------------------------------

    private fun markDirty() {
        if (!dirty || statusNote != null) {
            dirty = true
            statusNote = null
            renderHeader()
        }
    }

    private fun saveCurrent(onDone: ((Boolean) -> Unit)? = null) {
        val rel = currentRel
        if (rel == null || !dirty) {
            onDone?.invoke(true)
            return
        }
        val text = editor.text.toString()
        dirty = false
        statusNote = getString(R.string.editor_status_saving)
        renderHeader()
        io.execute {
            val res = SceneStore.writeText(applicationContext, rel, text)
            runOnUiThread {
                if (!gone()) {
                    res.onSuccess {
                        if (currentRel == rel &&
                            statusNote == getString(R.string.editor_status_saving)
                        ) {
                            statusNote = null
                            renderHeader()
                        }
                    }.onFailure { err ->
                        val msg = getString(R.string.editor_save_failed, err.message ?: "?")
                        if (currentRel == rel) {
                            dirty = true
                            statusNote = msg
                            renderHeader()
                        }
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
                }
                onDone?.invoke(res.isSuccess)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (dirty) saveCurrent()
    }

    override fun onDestroy() {
        loadToken++
        io.shutdown()
        if (::editor.isInitialized) {
            runCatching { editor.release() }
        }
        super.onDestroy()
    }

    // -- aksi file ----------------------------------------------------------

    private fun promptNewFile() {
        promptFileName(
            titleRes = R.string.editor_new_file,
            initial = "",
            hintRes = R.string.editor_new_name_hint,
            positiveRes = R.string.editor_new_action,
        ) { name ->
            if (dirty) saveCurrent()
            io.execute {
                val res = SceneStore.createFile(applicationContext, name)
                runOnUiThread {
                    if (gone()) return@runOnUiThread
                    res.onSuccess {
                        refreshFiles(selectRel = name)
                    }.onFailure { err ->
                        Toast.makeText(
                            this,
                            getString(R.string.editor_create_failed, err.message ?: "?"),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            }
        }
    }

    private fun launchImport() {
        runCatching { importPicker.launch(arrayOf("*/*")) }
            .onFailure { Toast.makeText(this, it.message ?: "Tidak bisa membuka pemilih file", Toast.LENGTH_LONG).show() }
    }

    private fun importFile(uri: Uri) {
        if (dirty) saveCurrent()
        io.execute {
            val res = SceneStore.saveAsset(applicationContext, uri)
            runOnUiThread {
                if (gone()) return@runOnUiThread
                res.onSuccess { rel ->
                    Toast.makeText(
                        this,
                        getString(R.string.editor_imported, labelFor(rel)),
                        Toast.LENGTH_SHORT,
                    ).show()
                    refreshFiles(selectRel = rel)
                }.onFailure { err ->
                    Toast.makeText(
                        this,
                        getString(R.string.editor_import_failed, err.message ?: "?"),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    private fun promptRename() {
        val old = currentRel ?: return
        val initial = if (old == SceneStore.MAIN_FILE) SceneStore.displayName(this) else old
        promptFileName(
            titleRes = R.string.editor_rename,
            initial = initial,
            hintRes = R.string.editor_rename_hint,
            positiveRes = R.string.editor_rename_action,
        ) { newName ->
            val unchangedMain = old == SceneStore.MAIN_FILE && newName == initial
            val unchangedAsset = old != SceneStore.MAIN_FILE && (newName == old || newName == initial)
            if (unchangedMain || unchangedAsset) return@promptFileName
            if (dirty) saveCurrent()
            io.execute {
                val res = SceneStore.renameFile(applicationContext, old, newName)
                runOnUiThread {
                    if (gone()) return@runOnUiThread
                    res.onSuccess { rel ->
                        Toast.makeText(
                            this,
                            getString(R.string.editor_renamed, labelFor(rel)),
                            Toast.LENGTH_SHORT,
                        ).show()
                        refreshFiles(selectRel = rel)
                    }.onFailure { err ->
                        Toast.makeText(
                            this,
                            getString(R.string.editor_rename_failed, err.message ?: "?"),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            }
        }
    }

    private fun confirmSetMain() {
        val rel = currentRel ?: return
        if (rel == SceneStore.MAIN_FILE || !SceneStore.isHtmlFile(rel)) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.editor_set_main_confirm_title)
            .setMessage(getString(R.string.editor_set_main_confirm_body, labelFor(rel)))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.editor_set_main) { _, _ -> setMain(rel) }
            .show()
    }

    private fun setMain(rel: String) {
        if (dirty) saveCurrent()
        io.execute {
            val res = SceneStore.setMain(applicationContext, rel)
            runOnUiThread {
                if (gone()) return@runOnUiThread
                res.onSuccess { name ->
                    Toast.makeText(
                        this,
                        getString(R.string.editor_set_main_done, name),
                        Toast.LENGTH_SHORT,
                    ).show()
                    refreshFiles(selectRel = SceneStore.MAIN_FILE)
                }.onFailure { err ->
                    Toast.makeText(
                        this,
                        getString(R.string.editor_set_main_failed, err.message ?: "?"),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    private fun confirmDelete() {
        val rel = currentRel ?: return
        if (rel == SceneStore.MAIN_FILE) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.editor_delete_confirm_title)
            .setMessage(getString(R.string.editor_delete_confirm_body, labelFor(rel)))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ -> removeFile(rel) }
            .show()
    }

    private fun removeFile(rel: String) {
        dirty = false
        statusNote = null
        renderHeader()
        io.execute {
            val res = SceneStore.deleteFile(applicationContext, rel)
            runOnUiThread {
                if (gone()) return@runOnUiThread
                res.onSuccess {
                    Toast.makeText(this, R.string.editor_deleted, Toast.LENGTH_SHORT).show()
                    refreshFiles()
                }.onFailure { err ->
                    if (currentRel == rel) {
                        dirty = true
                        renderHeader()
                    }
                    Toast.makeText(
                        this,
                        getString(R.string.editor_delete_failed, err.message ?: "?"),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    // -- aksi lain ----------------------------------------------------------

    private fun openScenePage() {
        openScenePage(inAppWebView = false)
    }

    private fun openScenePage(inAppWebView: Boolean) {
        if (!EventServer.running) {
            Toast.makeText(this, R.string.editor_open_requires_server, Toast.LENGTH_SHORT).show()
            return
        }
        if (!SceneStore.exists(this)) {
            Toast.makeText(this, R.string.editor_open_requires_scene, Toast.LENGTH_SHORT).show()
            return
        }
        if (dirty) {
            saveCurrent { ok -> if (ok) launchScenePage(inAppWebView) }
        } else {
            launchScenePage(inAppWebView)
        }
    }

    private fun launchScenePage(inAppWebView: Boolean) {
        if (gone()) return
        val port = EventServer.wsUrl.substringAfterLast(':').substringBefore("/")
        val page = SceneWebViewActivity.sceneUrl(port)
        if (inAppWebView) {
            startActivity(SceneWebViewActivity.intentFor(this, page))
            return
        }
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)))
        }.onFailure {
            Toast.makeText(
                this,
                getString(R.string.editor_open_unavailable, page),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun showLicense() {
        val notice = getString(R.string.editor_license_body)
        val full = runCatching {
            val lgpl = assets.open("licenses/LGPL-2.1.txt").bufferedReader().use { it.readText() }
            val apache = assets.open("licenses/Apache-2.0.txt").bufferedReader().use { it.readText() }
            "\n\n——— GNU LGPL v2.1 (Sora Editor & language-monarch) ———\n\n" +
                lgpl + "\n\n——— Apache License 2.0 (Monarch & language pack) ———\n\n" + apache
        }.getOrElse { "" }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.editor_license_title)
            .setMessage(notice + full)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun showMoreMenu() {
        val popup = PopupMenu(this, btnMore)
        val rel = currentRel
        popup.menu.add(0, MENU_NEW, 0, R.string.editor_new_file)
        popup.menu.add(0, MENU_IMPORT, 1, R.string.editor_import)
        popup.menu.add(0, MENU_RENAME, 2, R.string.editor_rename).isEnabled = rel != null
        popup.menu.add(0, MENU_SET_MAIN, 3, R.string.editor_set_main).isEnabled =
            rel != null && rel != SceneStore.MAIN_FILE && SceneStore.isHtmlFile(rel)
        popup.menu.add(0, MENU_DELETE, 4, R.string.editor_delete).isEnabled =
            rel != null && rel != SceneStore.MAIN_FILE
        popup.menu.add(0, MENU_OPEN, 5, R.string.editor_open_page)
        popup.menu.add(0, MENU_OPEN_WEBVIEW, 6, R.string.editor_open_page_webview)
        popup.menu.add(0, MENU_LICENSE, 7, R.string.editor_license)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_NEW -> promptNewFile()
                MENU_IMPORT -> launchImport()
                MENU_RENAME -> promptRename()
                MENU_SET_MAIN -> confirmSetMain()
                MENU_DELETE -> confirmDelete()
                MENU_OPEN -> openScenePage()
                MENU_OPEN_WEBVIEW -> openScenePage(inAppWebView = true)
                MENU_LICENSE -> showLicense()
            }
            true
        }
        popup.show()
    }

    private fun promptFileName(
        titleRes: Int,
        initial: String,
        hintRes: Int,
        positiveRes: Int,
        onOk: (String) -> Unit,
    ) {
        val padH = (20 * Resources.getSystem().displayMetrics.density).toInt()
        val padV = (8 * Resources.getSystem().displayMetrics.density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padV, padH, 0)
        }
        val til = TextInputLayout(this).apply {
            hint = getString(hintRes)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val input = TextInputEditText(til.context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine(true)
            setText(initial)
            setSelection(text?.length ?: 0)
        }
        til.addView(input)
        container.addView(til)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(titleRes)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(positiveRes, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
                .setOnClickListener {
                    val value = input.text?.toString().orEmpty().trim()
                    val clean = SceneStore.normalizeRelative(value)
                    if (clean == null) {
                        til.error = getString(R.string.editor_name_invalid)
                        return@setOnClickListener
                    }
                    til.error = null
                    dialog.dismiss()
                    onOk(clean)
                }
            input.requestFocus()
        }
        dialog.show()
    }

    // -- render -------------------------------------------------------------

    private fun labelFor(rel: String): String =
        if (rel == SceneStore.MAIN_FILE) SceneStore.displayName(this) else rel

    private fun renderTabs() {
        fileTabs.removeAllViews()
        fileScroll.visibility = if (files.isEmpty()) View.GONE else View.VISIBLE
        val inflater = layoutInflater
        for (rel in files) {
            val chip = inflater.inflate(R.layout.item_scene_file_chip, fileTabs, false) as MaterialButton
            chip.text = labelFor(rel)
            chip.isChecked = rel == currentRel
            chip.setOnClickListener { selectFile(rel) }
            fileTabs.addView(chip)
            if (rel == currentRel) {
                fileScroll.post {
                    val rect = Rect(0, 0, chip.width, chip.height)
                    chip.requestRectangleOnScreen(rect, false)
                }
            }
        }
    }

    private fun renderHeader() {
        val rel = currentRel
        if (rel == null) {
            fileName.setText(R.string.editor_title)
            fileStatus.text = statusNote ?: getString(R.string.editor_status_no_file)
        } else {
            fileName.text = labelFor(rel)
            val status = statusNote
                ?: getString(if (dirty) R.string.editor_status_unsaved else R.string.editor_status_saved)
            fileStatus.text = if (rel == SceneStore.MAIN_FILE) {
                "$status • ${getString(R.string.editor_status_main)}"
            } else {
                status
            }
        }
        val canSave = rel != null && dirty
        btnSave.isEnabled = canSave
        btnSave.alpha = if (canSave) 1f else 0.4f
    }

    private fun gone(): Boolean = isFinishing || isDestroyed

    private companion object {
        const val MENU_NEW = 1
        const val MENU_IMPORT = 2
        const val MENU_RENAME = 3
        const val MENU_SET_MAIN = 4
        const val MENU_DELETE = 5
        const val MENU_OPEN = 6
        const val MENU_LICENSE = 7
        const val MENU_OPEN_WEBVIEW = 8
    }
}
