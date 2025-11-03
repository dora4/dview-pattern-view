package dora.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import dora.widget.patternview.R
import java.util.Timer
import java.util.TimerTask
import kotlin.math.sqrt
import kotlin.math.tan

class DoraPatternView : View {

    private val side = 3 // 设置每个边有几个点，默认3*3九宫格
    private var arrowPaint = Paint()
    private var errorPaint = Paint()
    private var successPaint = Paint()
    private var linePaint = Paint()
    private var normalPaint = Paint()
    private var selectedPaint = Paint()
    private var innerColor = -0x11767677 // 内圆颜色
    private var outerColor = -0x11262627 // 外圆颜色
    private var selectedInnerColor = -0x11cc00ef // 选中时内圆颜色
    private var selectedOuterColor = -0x330033ee // 选中时外圆颜色
    private var successInnerColor = -0x15f6bb // 密码正确时内圆颜色
    private var successOuterColor = -0x6fefce // 密码正确时外圆颜色
    private var errorInnerColor = -0x15f6bb // 密码错误时内圆颜色
    private var errorOuterColor = -0x6fefce // 密码错误时外圆颜色
    private var lineColor = -0x04d5d5 // 选中时线条颜色
    private var arrowColor = selectedInnerColor // 选中时箭头颜色
    private var successArrowColor = successInnerColor // 密码正确时箭头颜色
    private var errorArrowColor = errorInnerColor // 密码错误时箭头颜色
    private var errorLineColor = errorInnerColor // 密码错误时线条颜色
    private var successLineColor = successInnerColor
    private var outerRadius = 0f // 外圆半径
    private var innerRadius = 0f // 内圆半径
    private var checking = false // 是否正在滑屏
    private var hasDrawArrow = false // 是否显示箭头
    private var initialized = false
    private val patternPoints = Array(side) { arrayOfNulls<PatternPoint>(side) }
    private var movingX = 0f
    private var movingY = 0f
    private var movingNoPoint = false // 滑屏时未到达下一个点
    private var pwdMaxLen = side * side // 密码最大长度
    private var pwdMinLen = 4 // 密码最小长度，默认4
    private val selectedPatternPoints: MutableList<PatternPoint> = ArrayList()
    private var touchEnable = true
    private var viewWidth = 0f
    private var viewHeight = 0f
    private val timer = Timer()
    private var timerTask: TimerTask? = null

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet) : super(context, attrs) {
        initAttrs(attrs)
    }
    private fun initAttrs(attributeSet: AttributeSet) {
        val ta = context.obtainStyledAttributes(attributeSet, R.styleable.DoraPatternView)

        pwdMinLen = ta.getInt(R.styleable.DoraPatternView_dview_pv_passwordMinLength, pwdMinLen)
        pwdMaxLen = ta.getInt(R.styleable.DoraPatternView_dview_pv_passwordMaxLength, pwdMaxLen)

        innerColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_innerColor, innerColor)
        outerColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_outerColor, outerColor)

        selectedInnerColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_selectedInnerColor, selectedInnerColor)
        selectedOuterColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_selectedOuterColor, selectedOuterColor)

        successInnerColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_successInnerColor, successInnerColor)
        successOuterColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_successOuterColor, successOuterColor)

        errorInnerColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_errorInnerColor, errorInnerColor)
        errorOuterColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_errorOuterColor, errorOuterColor)

        lineColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_lineColor, lineColor)
        errorLineColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_errorLineColor, errorLineColor)
        successLineColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_successLineColor, successLineColor)

        arrowColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_arrowColor, arrowColor)
        errorArrowColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_errorArrowColor, errorArrowColor)
        successArrowColor = ta.getColor(R.styleable.DoraPatternView_dview_pv_successArrowColor, successArrowColor)

        hasDrawArrow = ta.getBoolean(R.styleable.DoraPatternView_dview_pv_drawArrow, hasDrawArrow)

        ta.recycle()
    }

    private fun getColor(@ColorRes resId: Int): Int {
        return ContextCompat.getColor(context, resId)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!touchEnable) return false
        movingNoPoint = false
        val ex = event.x
        val ey = event.y
        var p: PatternPoint? = null
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (timerTask != null) {
                    timerTask!!.cancel()
                    timerTask = null
                }
                reset()
                p = isInRound(ex, ey)
                if (p != null) checking = true
            }

            MotionEvent.ACTION_MOVE -> if (checking) {
                p = isInRound(ex, ey)
                if (p == null) {
                    movingNoPoint = true
                    movingX = ex
                    movingY = ey
                }
            }

            MotionEvent.ACTION_UP -> {
                p = isInRound(ex, ey)
                checking = false
            }
        }
        if (checking && p != null) {
            if (isNewPoint(p)) {
                p.state = PatternPoint.Companion.STATE_CHECK
                selectedPatternPoints.add(p)
            } else {
                movingNoPoint = true
                movingX = ex
                movingY = ey
            }
        }
        if (!checking && completeListener != null) {
            if (selectedPatternPoints.isEmpty()) return true
            touchEnable = false
            if (selectedPatternPoints.size < pwdMinLen || selectedPatternPoints.size > pwdMaxLen) {
                completeListener!!.onPwdTooShort(selectedPatternPoints.size)
                passwordError()
            } else {
                completeListener!!.onComplete(getPassword())
                clearPassword(CLEAR_TIME)
            }
        }
        this.postInvalidate()
        return true
    }

    /**
     * 密码数字以英文逗号分隔，直接使用加密工具加密即可。
     */
    private fun getPassword(): String {
        val pwd = StringBuilder()
        for (p in selectedPatternPoints) pwd.append(",").append(p.value)
        return pwd.deleteCharAt(0).toString()
    }

    private fun isNewPoint(p: PatternPoint): Boolean {
        return !selectedPatternPoints.contains(p)
    }

    private fun isInRound(x: Float, y: Float): PatternPoint? {
        for (i in patternPoints.indices) {
            for (j in patternPoints[i].indices) if (isInRound(
                    patternPoints[i][j]!!.x.toDouble(),
                    patternPoints[i][j]!!.y.toDouble(),
                    outerRadius.toDouble(),
                    x.toDouble(),
                    y.toDouble()
                )
            ) return patternPoints[i][j]
        }
        return null
    }

    private fun drawArrow(
        canvas: Canvas,
        paint: Paint?,
        start: PatternPoint,
        end: PatternPoint,
        arrowHeight: Float
    ) {
        val d = distance(
            start.x.toDouble(),
            start.y.toDouble(),
            end.x.toDouble(),
            end.y.toDouble()
        )
        val cosB = ((end.x - start.x) / d).toFloat()
        val sinB = ((end.y - start.y) / d).toFloat()
        val tanC = tan(Math.PI / 4).toFloat() // 箭头尖锐程度，默认为直角
        val h = (d - arrowHeight - outerRadius).toFloat()
        val l = arrowHeight * tanC
        val a = l * cosB
        val b = l * sinB
        val x0 = h * cosB
        val y0 = h * sinB
        val x1 = start.x + (h + arrowHeight) * cosB
        val y1 = start.y + (h + arrowHeight) * sinB
        val x2 = start.x + x0 - b
        val y2 = start.y + y0 + a
        val x3 = start.x + x0 + b
        val y3 = start.y + y0 - a
        val path = Path()
        path.moveTo(x1, y1)
        path.lineTo(x2, y2)
        path.lineTo(x3, y3)
        path.close()
        canvas.drawPath(path, paint!!)
    }

    private fun drawLine(start: PatternPoint, end: PatternPoint, canvas: Canvas, paint: Paint?) {
        val d = distance(
            start.x.toDouble(),
            start.y.toDouble(),
            end.x.toDouble(),
            end.y.toDouble()
        )
        val cosA = ((end.x - start.x) / d).toFloat()
        val sinA = ((end.y - start.y) / d).toFloat()
        val rx = cosA * innerRadius
        val ry = sinA * innerRadius
        canvas.drawLine(rx + start.x, ry + start.y, end.x - rx, end.y - ry, paint!!)
    }

    private fun drawLockPattern(canvas: Canvas) {
        var lineType = 0
        for (i in patternPoints.indices) {
            for (j in patternPoints[i].indices) {
                val p = patternPoints[i][j]
                var tempOuterColor = 0
                var tempInnerColor = 0
                var temP: Paint? = null
                when (p!!.state) {
                    PatternPoint.Companion.STATE_CHECK -> {
                        tempOuterColor = selectedOuterColor
                        tempInnerColor = selectedInnerColor
                        temP = selectedPaint
                    }

                    PatternPoint.Companion.STATE_CHECK_ERROR -> {
                        tempOuterColor = errorOuterColor
                        tempInnerColor = errorInnerColor
                        temP = errorPaint
                        lineType = 2
                    }

                    PatternPoint.Companion.STATE_CHECK_SUCCESS -> {
                        tempOuterColor = successOuterColor
                        tempInnerColor = successInnerColor
                        temP = successPaint
                        lineType = 1
                    }

                    PatternPoint.Companion.STATE_NORMAL -> {
                        tempOuterColor = outerColor
                        tempInnerColor = innerColor
                        temP = normalPaint
                    }
                }
                temP!!.color = tempOuterColor
                canvas.drawCircle(p.x, p.y, outerRadius, temP)
                temP.color = tempInnerColor
                canvas.drawCircle(p.x, p.y, innerRadius, temP)
            }
        }
        if (lineType == 1) {
            arrowPaint.color = errorArrowColor
            linePaint.color = successLineColor
        } else if (lineType == 2) {
            arrowPaint.color = errorArrowColor
            linePaint.color = errorLineColor
        } else {
            arrowPaint.color = arrowColor
            linePaint.color = lineColor
        }
        if (selectedPatternPoints.size > 0) {
            var tp = selectedPatternPoints[0]
            for (i in 1 until selectedPatternPoints.size) {
                val p = selectedPatternPoints[i]
                drawLine(tp, p, canvas, linePaint)
                if (hasDrawArrow) drawArrow(canvas, arrowPaint, tp, p, innerRadius)
                tp = p
            }
            if (movingNoPoint) drawLine(tp, PatternPoint(movingX, movingY, -1), canvas, linePaint)
        }
    }

    private fun init() {
        viewWidth = width.toFloat()
        viewHeight = height.toFloat()
        var offsetX = 0f
        var offsetY = 0f
        // 强烈建议AndroidManifest.xml中对应的Activity加入
        // android:screenOrientation="portrait"强制竖屏
        if (viewWidth > viewHeight) { // 防止横屏
            offsetX = (viewWidth - viewHeight) / 2
            viewWidth = viewHeight
        } else { // 竖屏
            offsetY = (viewHeight - viewWidth) / 2
            viewHeight = viewWidth
        }
        val avgCount = 3 * side + 1
        val spacing = viewWidth / avgCount
        var value = 0
        for (i in patternPoints.indices) {
            val y = offsetY + (3 * i + 2) * spacing
            for (j in patternPoints[i].indices) {
                val x = offsetX + (3 * j + 2) * spacing
                patternPoints[i][j] = PatternPoint(x, y, value++)
            }
        }
        outerRadius = spacing
        innerRadius = spacing / 4
        initialized = true
        initPaints()
    }

    private fun initPaints() {
        arrowPaint = Paint()
        arrowPaint.color = arrowColor
        arrowPaint.style = Paint.Style.FILL
        arrowPaint.isAntiAlias = true
        linePaint = Paint()
        linePaint.color = lineColor
        linePaint.style = Paint.Style.STROKE
        linePaint.isAntiAlias = true
        linePaint.strokeWidth = outerRadius / 8
        selectedPaint = Paint()
        selectedPaint.style = Paint.Style.STROKE
        selectedPaint.isAntiAlias = true
        selectedPaint.strokeWidth = outerRadius / 6
        errorPaint = Paint()
        errorPaint.style = Paint.Style.STROKE
        errorPaint.isAntiAlias = true
        errorPaint.strokeWidth = outerRadius / 6
        successPaint = Paint()
        successPaint.style = Paint.Style.STROKE
        successPaint.isAntiAlias = true
        successPaint.strokeWidth = outerRadius / 6
        normalPaint = Paint()
        normalPaint.style = Paint.Style.STROKE
        normalPaint.isAntiAlias = true
        normalPaint.strokeWidth = outerRadius / 9
    }

    /**
     * 隐藏滑屏轨迹。
     *
     * @return
     */
    fun hideLocus(): DoraPatternView {
        arrowColor = android.R.color.transparent
        lineColor = android.R.color.transparent
        selectedInnerColor = innerColor
        selectedOuterColor = outerColor
        return this
    }

    override fun onDraw(canvas: Canvas) {
        if (!initialized) init()
        drawLockPattern(canvas)
    }

    fun passwordSuccess() {
        for (p in selectedPatternPoints) p.state = PatternPoint.Companion.STATE_CHECK_SUCCESS
        clearPassword(CLEAR_TIME)
    }

    /**
     * 密码错误时调用，显示错误轨迹，1秒后清屏。
     */
    fun passwordError() {
        for (p in selectedPatternPoints) p.state = PatternPoint.Companion.STATE_CHECK_ERROR
        clearPassword(CLEAR_TIME)
    }

    private fun clearPassword(time: Long) {
        if (time > 1) {
            if (timerTask != null) timerTask!!.cancel()
            postInvalidate()
            timer.schedule(object : TimerTask() {
                override fun run() {
                    reset()
                    postInvalidate()
                }
            }, time)
        } else {
            reset()
            postInvalidate()
        }
    }

    fun reset() {
        for (p in selectedPatternPoints) p.state = PatternPoint.Companion.STATE_NORMAL
        selectedPatternPoints.clear()
        touchEnable = true
    }

    private var completeListener: OnCompleteListener? = null

    fun setOnCompleteListener(listener: OnCompleteListener) {
        this.completeListener = listener
    }

    interface OnCompleteListener {

        fun onComplete(password: String)
        fun onPwdTooShort(pwdLength: Int)
    }

    companion object {

        private const val CLEAR_TIME: Long = 1000
    }

    private fun isInRound(x1: Double, y1: Double, r: Double, x2: Double, y2: Double): Boolean {
        return (x1 - x2) * (x1 - x2) + (y1 - y2) * (y1 - y2) < r * r
    }

    private fun distance(x1: Double, y1: Double, x2: Double, y2: Double): Double {
        return sqrt((x1 - x2) * (x1 - x2) + (y1 - y2) * (y1 - y2))
    }
}