package com.aibabel.voicetrans.offline

import android.content.Context
import android.content.SharedPreferences
import com.aibabel.asr.onnx.OnnxAsrConfig
import com.aibabel.voicetrans.ui.SettingsActivity

/**
 * 离线翻译的本地配置。
 *
 * 只负责「用户意愿」的持久化（是否启用、模型来源），不碰任何模型文件或引擎；
 * 真正的加载由 [OfflineTranslationManager] 完成。
 *
 * 2026-12 产品决策：**离线翻译常开、来源固定 APK 内置**。
 * 设置页已移除开关与来源切换 UI，这里的 setEnabled/setSource 保留为
 * 内部通道（测试 extra、将来的灰度开关），不再由用户直接触达。
 */
object OfflinePrefs {

    /** 是否启用离线翻译。**默认 true**（常开），无 UI 开关。 */
    const val KEY_ENABLED = "offline_enabled"

    /** 启用默认值。老设备里存过 false 的按常开处理（setOnce 强制纠正）。 */
    private const val DEFAULT_ENABLED = true

    /**
     * 模型来源：
     * - [SOURCE_BUILTIN]（**固定使用**）APK 内置（assets），首次启动拷贝，零网络依赖；
     * - [SOURCE_DOWNLOAD] 服务端下载（通道保留，UI 已移除）。
     */
    const val KEY_SOURCE = "offline_model_source"

    const val SOURCE_DOWNLOAD = 0
    const val SOURCE_BUILTIN = 1

    /** 默认来源。老用户已存过值的不受影响（SharedPreferences 里已有键）。 */
    private const val DEFAULT_SOURCE = SOURCE_BUILTIN

    /**
     * 一次性纠正遗留状态：
     * - 老版本存过 enabled=false（用户当时关过开关）→ 按产品「常开」要求强制改回 true；
     * - 老版本存过 source=DOWNLOAD → 统一切回内置。
     * 用单独的版本键保证只在升级后的第一次运行执行一次。
     */
    private const val KEY_FORCE_ON_DONE = "offline_force_on_done"

    /** 模型服务地址（SOURCE_DOWNLOAD 通道用）。UI 已移除，仅供测试 extra 与将来的灰度。 */
    const val KEY_SERVER = "offline_server"

    const val DEFAULT_SERVER = "http://127.0.0.1:8765"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(SettingsActivity.PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean {
        ensureForceOn(context)
        return prefs(context).getBoolean(KEY_ENABLED, DEFAULT_ENABLED)
    }

    /**
     * 一次性把遗留的「关」与「下载」纠正为「常开 + 内置」。
     *
     * 没有这一步，升级前手动关过开关的设备会保持 DISABLED，
     * 而设置页已经没有开关能把它打开，等于永久废掉离线功能。
     */
    private fun ensureForceOn(context: Context) {
        val p = prefs(context)
        if (p.getBoolean(KEY_FORCE_ON_DONE, false)) return
        if (p.contains(KEY_ENABLED) && !p.getBoolean(KEY_ENABLED, DEFAULT_ENABLED)) {
            p.edit().putBoolean(KEY_ENABLED, true).apply()
        }
        if (p.getInt(KEY_SOURCE, DEFAULT_SOURCE) != DEFAULT_SOURCE) {
            p.edit().putInt(KEY_SOURCE, DEFAULT_SOURCE).apply()
        }
        p.edit().putBoolean(KEY_FORCE_ON_DONE, true).apply()
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun source(context: Context): Int = prefs(context).getInt(KEY_SOURCE, DEFAULT_SOURCE)

    fun setSource(context: Context, source: Int) {
        prefs(context).edit().putInt(KEY_SOURCE, source).apply()
    }

    fun server(context: Context): String =
        prefs(context).getString(KEY_SERVER, DEFAULT_SERVER)?.takeIf { it.isNotBlank() } ?: DEFAULT_SERVER

    fun setServer(context: Context, url: String) {
        prefs(context).edit().putString(KEY_SERVER, url.trim()).apply()
    }

    /** 当前来源对应的安装模式。 */
    fun installMode(context: Context): OnnxAsrConfig.InstallMode =
        if (source(context) == SOURCE_BUILTIN) {
            OnnxAsrConfig.InstallMode.COPY
        } else {
            OnnxAsrConfig.InstallMode.DOWNLOAD
        }

    fun sourceLabel(context: Context): String = when (source(context)) {
        SOURCE_BUILTIN -> "APK 内置"
        else -> "服务端下载"
    }
}