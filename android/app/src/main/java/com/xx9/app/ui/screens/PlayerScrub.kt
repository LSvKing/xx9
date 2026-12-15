package com.xx9.app.ui.screens

import android.annotation.SuppressLint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import kotlin.math.abs

/** 拖动手势 HUD 状态；null = 没在拖。deltaMs 正=快进、负=快退 */
data class ScrubHud(val deltaMs: Long, val targetMs: Long, val totalMs: Long)

/**
 * 画面左右拖动快进/快退（YouTube/MX Player 式）。
 *
 * 挂在 PlayerView 的 OnTouchListener 上而不是 Compose overlay：
 * 未进入拖动前一律 return false 交还 PlayerView.onTouchEvent ——
 * 单击显隐控制条、底部进度条拖动都保持原生行为；
 * 只有横向位移越过 touch slop 才接管后续事件，松手 seekTo。
 */
@OptIn(UnstableApi::class)
@SuppressLint("ClickableViewAccessibility")
fun installScrubSeek(pv: PlayerView, onHud: (ScrubHud?) -> Unit) {
    val slop = ViewConfiguration.get(pv.context).scaledTouchSlop
    var downX = 0f
    var downY = 0f
    var active = false        // 已接管本次手势
    var passthrough = false   // 本次手势交原生处理（落在控制条/纵向滑动）
    var startPos = 0L
    var target = 0L
    var total = 0L
    var msPerPx = 0f

    pv.addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: android.view.View) {}
        override fun onViewDetachedFromWindow(v: android.view.View) {
            active = false
            onHud(null)
        }
    })

    pv.setOnTouchListener { v, e ->
        val player = pv.player
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                active = false
                passthrough = player == null
                downX = e.x
                downY = e.y
                // 控制条可见且手指落在底部 28%（原生 seekbar 区域）→ 交给原生拖进度条
                if (!passthrough && pv.isControllerFullyVisible && e.y > pv.height * 0.72f) {
                    passthrough = true
                }
                false
            }

            MotionEvent.ACTION_MOVE -> {
                if (passthrough || player == null) return@setOnTouchListener false
                val dx = e.x - downX
                val dy = e.y - downY
                if (!active) {
                    if (abs(dy) > slop && abs(dy) > abs(dx)) {
                        // 纵向滑动：不抢
                        passthrough = true
                        return@setOnTouchListener false
                    }
                    if (abs(dx) <= slop) return@setOnTouchListener false
                    // 正式接管：记起点、算灵敏度
                    val dur = player.duration
                    if (dur == C.TIME_UNSET || dur <= 0L) {
                        passthrough = true
                        return@setOnTouchListener false
                    }
                    total = dur
                    startPos = player.currentPosition.coerceIn(0L, total)
                    target = startPos
                    // 整屏宽度扫过 = 完整时长；短片精度高、长片扫得远
                    msPerPx = total.toFloat() / pv.width.coerceAtLeast(1)
                    active = true
                    // 拖动期间收起原生控制条，画面只留 HUD
                    pv.hideController()
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                target = (startPos + (dx * msPerPx).toLong()).coerceIn(0L, total)
                onHud(ScrubHud(target - startPos, target, total))
                true
            }

            MotionEvent.ACTION_UP -> {
                if (active && player != null) {
                    player.seekTo(target)
                    onHud(null)
                    active = false
                    true
                } else {
                    if (active) onHud(null)
                    active = false
                    passthrough = false
                    false
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                val was = active
                active = false
                passthrough = false
                if (was) onHud(null)
                was
            }

            else -> active
        }
    }
}
