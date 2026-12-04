package jp.thers.comfortabletact

import android.content.Context
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * 2本指ピンチイン・ピンチアウト（1.0x〜3.5x）と拡大時の横パン移動に対応した
 * PDF ビューア用コンテナレイアウト
 */
class ZoomablePdfContainer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    companion object {
        const val MIN_SCALE = 1.0f
        const val MAX_SCALE = 3.5f
    }

    var currentScale: Float = MIN_SCALE
        private set

    var onZoomChanged: ((Float) -> Unit)? = null

    private var translateX: Float = 0f
    private var lastTouchX: Float = 0f
    private var isPanningHorizontally: Boolean = false
    private var isScaling: Boolean = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                isScaling = true
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val nextScale = (currentScale * detector.scaleFactor).coerceIn(MIN_SCALE, MAX_SCALE)
                applyZoom(nextScale, detector.focusX)
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    )

    private val doubleTapDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                val target = if (currentScale > 1.2f) MIN_SCALE else 1.8f
                applyZoom(target, e.x)
                return true
            }
        }
    )

    fun setZoom(scale: Float) {
        applyZoom(scale.coerceIn(MIN_SCALE, MAX_SCALE), width / 2f)
    }

    private fun applyZoom(newScale: Float, focusX: Float) {
        val child = getChildAt(0) ?: return
        val oldScale = currentScale
        currentScale = newScale

        if (currentScale <= MIN_SCALE + 0.01f) {
            currentScale = MIN_SCALE
            translateX = 0f
        } else if (oldScale > 0f && width > 0) {
            // ピンチ中心を基準に横位置を補正
            val centerX = width / 2f
            val dxFromCenter = focusX - centerX
            val scaleRatio = currentScale / oldScale
            translateX = (translateX - dxFromCenter) * scaleRatio + dxFromCenter
            translateX = clampTranslateX(translateX)
        }

        child.pivotX = width / 2f
        child.pivotY = height / 2f
        child.scaleX = currentScale
        child.scaleY = currentScale
        child.translationX = translateX

        onZoomChanged?.invoke(currentScale)
    }

    private fun clampTranslateX(tx: Float): Float {
        if (width <= 0 || currentScale <= MIN_SCALE) return 0f
        val maxOffset = (width * (currentScale - 1f)) / 2f
        return tx.coerceIn(-maxOffset, maxOffset)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(ev)
        doubleTapDetector.onTouchEvent(ev)

        // 2本指操作中は子ビュー（RecyclerView）のスクロールを止めてピンチに専念
        if (ev.pointerCount >= 2 || isScaling) {
            isPanningHorizontally = false
            return true
        }

        // 拡大中は1本指での横方向パン移動も反映（縦スクロールは RecyclerView にそのまま通す）
        if (currentScale > MIN_SCALE + 0.01f) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = ev.x
                    isPanningHorizontally = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.x - lastTouchX
                    if (abs(dx) > 2f) {
                        isPanningHorizontally = true
                        translateX = clampTranslateX(translateX + dx)
                        getChildAt(0)?.translationX = translateX
                        lastTouchX = ev.x
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isPanningHorizontally = false
                }
            }
        }

        return super.dispatchTouchEvent(ev)
    }
}
