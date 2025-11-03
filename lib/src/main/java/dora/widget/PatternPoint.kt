package dora.widget

internal class PatternPoint {

    /**
     * 圆心x坐标。
     */
    var x = 0f

    /**
     * 圆心y坐标。
     */
    var y = 0f

    /**
     * 该点当前状态。
     */
    var state = STATE_NORMAL

    /**
     * 该点对应的密码值。
     */
    var value = 0

    constructor()
    constructor(x: Float, y: Float, value: Int) {
        this.x = x
        this.y = y
        this.value = value
    }

    companion object {
        const val STATE_NORMAL = 0 // 默认未选中
        const val STATE_CHECK = 1 // 选中
        const val STATE_CHECK_ERROR = 2 // 选中密码错误或密码太短，太长
        const val STATE_CHECK_SUCCESS = 3
    }
}