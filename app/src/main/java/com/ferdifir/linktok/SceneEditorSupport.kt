package com.ferdifir.linktok

import android.content.Context
import io.github.dingyi222666.monarch.languages.CssLanguage
import io.github.dingyi222666.monarch.languages.HtmlLanguage
import io.github.dingyi222666.monarch.languages.JavascriptLanguage
import io.github.dingyi222666.monarch.languages.MarkdownLanguage
import io.github.dingyi222666.monarch.languages.ScssLanguage
import io.github.dingyi222666.monarch.languages.TypescriptLanguage
import io.github.dingyi222666.monarch.languages.XmlLanguage
import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.langs.monarch.MonarchColorScheme
import io.github.rosemoe.sora.langs.monarch.MonarchLanguage
import io.github.rosemoe.sora.langs.monarch.registry.FileProviderRegistry
import io.github.rosemoe.sora.langs.monarch.registry.MonarchGrammarRegistry
import io.github.rosemoe.sora.langs.monarch.registry.ThemeRegistry
import io.github.rosemoe.sora.langs.monarch.registry.dsl.monarchLanguages
import io.github.rosemoe.sora.langs.monarch.registry.model.ThemeModel
import io.github.rosemoe.sora.langs.monarch.registry.model.ThemeSource
import io.github.rosemoe.sora.langs.monarch.registry.provider.AssetsFileResolver
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/**
 * Inisialisasi Sora Editor + Monarch untuk [SceneEditorActivity].
 *
 * Tema diambil dari `assets/textmate/ayu-dark.json`; warna token memakai
 * `MonarchColorScheme` supaya HTML/CSS/JS benar-benar berwarna.
 */
object SceneEditorSupport {
    private const val THEME_NAME = "linktok-dark"
    private const val THEME_PATH = "textmate/ayu-dark.json"

    @Volatile
    private var ready = false

    @Synchronized
    fun ensure(context: Context) {
        if (ready) return
        val app = context.applicationContext
        FileProviderRegistry.addProvider(AssetsFileResolver(app.assets))
        ThemeRegistry.loadTheme(
            ThemeModel(ThemeSource(THEME_PATH, THEME_NAME)).apply { isDark = true },
            false,
        )
        ThemeRegistry.setTheme(THEME_NAME)
        // Grammar Monarch memakai pola gaya Oniguruma (mis. `[^[...]` di CSS);
        // regex JVM standar menolaknya, jadi pakai regex-lib-oniguruma.
        runCatching {
            io.github.dingyi222666.regex.oniguruma.applyOnigRegexLibToGlobal()
        }
        MonarchGrammarRegistry.INSTANCE.loadGrammars(
            monarchLanguages {
                language("html") {
                    monarchLanguage = HtmlLanguage
                    scopeName = "source.html"
                    embeddedLanguage("text/javascript", "source.javascript")
                    embeddedLanguage("text/css", "source.css")
                }
                language("css") {
                    monarchLanguage = CssLanguage
                    scopeName = "source.css"
                }
                language("javascript") {
                    monarchLanguage = JavascriptLanguage
                    scopeName = "source.javascript"
                }
                language("typescript") {
                    monarchLanguage = TypescriptLanguage
                    scopeName = "source.typescript"
                }
                language("xml") {
                    monarchLanguage = XmlLanguage
                    scopeName = "source.xml"
                }
                language("markdown") {
                    monarchLanguage = MarkdownLanguage
                    scopeName = "source.markdown"
                }
                language("scss") {
                    monarchLanguage = ScssLanguage
                    scopeName = "source.scss"
                }
            },
        )
        ready = true
    }

    fun scheme(): EditorColorScheme = MonarchColorScheme.create(ThemeRegistry.currentTheme)

    fun scopeForFile(path: String): String? {
        val name = path.substringAfterLast('/').lowercase()
        val ext = name.substringAfterLast('.', "")
        return when (ext) {
            "html", "htm" -> "source.html"
            "css" -> "source.css"
            "js", "mjs", "cjs" -> "source.javascript"
            "ts" -> "source.typescript"
            "xml", "svg", "xhtml" -> "source.xml"
            "md", "markdown" -> "source.markdown"
            "scss" -> "source.scss"
            else -> null
        }
    }

    fun languageForFile(path: String): Language? {
        val scope = scopeForFile(path) ?: return null
        return runCatching { MonarchLanguage.create(scope, false) }.getOrNull()
    }
}
