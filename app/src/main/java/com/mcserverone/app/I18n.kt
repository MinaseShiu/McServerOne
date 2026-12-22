package com.mcserverone.app

import androidx.compose.material.icons.automirrored.filled.ArrowBack
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** 应用语言：跟随系统 / 简体中文 / English。保存在 download_settings 偏好里。 */
object AppLanguage {
    const val PREF = "app_language"
    const val SYSTEM = "system"
    const val ZH = "zh"
    const val EN = "en"

    fun saved(context: Context): String =
        context.getSharedPreferences("download_settings", Context.MODE_PRIVATE).getString(PREF, SYSTEM) ?: SYSTEM

    fun save(context: Context, value: String) {
        context.getSharedPreferences("download_settings", Context.MODE_PRIVATE).edit().putString(PREF, value).apply()
    }

    /** 按所选语言包装上下文；跟随系统时原样返回。 */
    fun wrap(base: Context, value: String = saved(base)): Context {
        val locale = when (value) {
            ZH -> Locale.SIMPLIFIED_CHINESE
            EN -> Locale.ENGLISH
            else -> return base
        }
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}

/** 应用级上下文，供 Composable、Service、object 等任意位置读取字符串资源。 */
class McApp : Application() {
    override fun onCreate() {
        super.onCreate()
        base = applicationContext
        AppStorage.init(applicationContext)
        refresh()
    }

    companion object {
        private var base: Context? = null

        @Volatile
        var appContext: Context? = null
            private set

        /** 语言切换后刷新用于读取字符串的上下文。 */
        fun refresh() {
            val b = base ?: return
            appContext = AppLanguage.wrap(b)
        }
    }
}

/** 读取字符串资源（支持 %1$s 形式的位置参数）。单元测试等没有应用上下文时返回资源 ID 占位。 */
fun tr(id: Int, vararg args: Any?): String {
    val context = McApp.appContext ?: return "string#$id"
    return if (args.isEmpty()) context.getString(id) else context.getString(id, *args)
}

/** 统一的“返回”图标按钮（取代各页面文字形式的“返回/Back”，避免英文换行）。 */
@androidx.compose.runtime.Composable
fun BackIconButton(onClick: () -> Unit, enabled: Boolean = true, description: String = tr(R.string.mod_screens_009)) {
    androidx.compose.material3.IconButton(onClick = onClick, enabled = enabled) {
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = description
        )
    }
}

