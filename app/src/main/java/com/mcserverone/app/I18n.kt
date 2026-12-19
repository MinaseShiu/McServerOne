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
        lateinit var appContext: Context
            private set
    }
}

/** 读取字符串资源（支持 %1$s 形式的位置参数）。 */
fun tr(id: Int, vararg args: Any?): String =
    if (args.isEmpty()) McApp.appContext.getString(id) else McApp.appContext.getString(id, *args)
