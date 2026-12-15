package com.xx9.app.cast

/**
 * 投屏保活：把进程从 cached（Android 11+ 会被 freezer 冻住所有线程）
 * 提到前台服务，避免息屏后 TV 拉本机 CastProxy 卡死 / Doze 断网。
 */
interface CastKeepAlive {
    fun start(deviceName: String)
    fun stop()
}
