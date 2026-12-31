package dev.denison.applianceloop

import android.content.Context
import android.graphics.Matrix
import android.graphics.PointF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.ImageView

class ZoomableImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : android.widget.ImageView(context, attrs) {

    private val matrixValues = FloatArray(9)
    private var baseMatrix = Matrix()
    private var matrixDraw = Matrix()
    private var scaleFactor = 1f
    private var lastPoint = PointF()

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            scaleFactor *= detector.scaleFactor
            scaleFactor = scaleFactor.coerceIn(1f, 8f)
            matrixDraw.postScale(detector.scaleFactor, detector.scaleFactor, detector.focusX, detector.focusY)
            imageMatrix = matrixDraw
            constrainTranslation()
            return true
        }
    })

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastPoint.set(event.x, event.y)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && event.pointerCount == 1) {
                    matrixDraw.postTranslate(event.x - lastPoint.x, event.y - lastPoint.y)
                    lastPoint.set(event.x, event.y)
                    imageMatrix = matrixDraw
                    constrainTranslation()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (scaleFactor <= 1f) resetToFit()
            }
        }
        return true
    }

    override fun setImageBitmap(bm: android.graphics.Bitmap?) {
        super.setImageBitmap(bm)
        post {
            if (drawable == null) return@post
            resetToFit()
        }
    }

    fun resetToFit() {
        val drawable = drawable ?: return
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        if (viewWidth <= 0f || viewHeight <= 0f) return

        val drawableWidth = drawable.intrinsicWidth.toFloat()
        val drawableHeight = drawable.intrinsicHeight.toFloat()
        val scale = minOf(viewWidth / drawableWidth, viewHeight / drawableHeight)
        val dx = (viewWidth - drawableWidth * scale) / 2f
        val dy = (viewHeight - drawableHeight * scale) / 2f

        baseMatrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        matrixDraw = Matrix(baseMatrix)
        scaleFactor = 1f
        imageMatrix = matrixDraw
    }

    private fun constrainTranslation() {
        matrixDraw.getValues(matrixValues)
        val scale = matrixValues[Matrix.MSCALE_X]
        val transX = matrixValues[Matrix.MTRANS_X]
        val transY = matrixValues[Matrix.MTRANS_Y]

        val drawable = drawable ?: return
        val contentWidth = drawable.intrinsicWidth * scale
        val contentHeight = drawable.intrinsicHeight * scale

        val dx = if (contentWidth <= width) (width - contentWidth) / 2f - transX
        else transX.coerceIn(width - contentWidth, 0f) - transX
        val dy = if (contentHeight <= height) (height - contentHeight) / 2f - transY
        else transY.coerceIn(height - contentHeight, 0f) - transY

        matrixDraw.postTranslate(dx, dy)
        imageMatrix = matrixDraw
    }
}
