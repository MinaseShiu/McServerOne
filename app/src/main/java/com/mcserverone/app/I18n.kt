package com.mcserverone.app

import android.app.Application
import android.content.Context

/** 应用级上下文，供 Composable、Service、object 等任意位置读取字符串资源。 */
class McApp : Application() {
    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
    }

    companion object {
        @Volatile
        var appContext: Context? = null
            private set
    }
}

/** 读取字符串资源（支持 %1$s 形式的位置参数）。单元测试等没有应用上下文时返回资源 ID 占位。 */
fun tr(id: Int, vararg args: Any?): String {
    val context = McApp.appContext ?: return "string#$id"
    return if (args.isEmpty()) context.getString(id) else context.getString(id, *args)
}
