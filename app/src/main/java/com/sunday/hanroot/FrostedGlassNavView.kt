package com.sunday.hanroot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView

/**
 * 液态玻璃（Liquid Glass）导航容器。
 *
 * 视觉：一枚悬浮胶囊，底面是【实时模糊的页面内容】+ 顶部高光渐变 + 细描边，
 * 像 iOS 26 液态玻璃那样透出底下界面。
 *
 * 实现（不引第三方库）：
 *  - 调用方通过 [setBackdropSource] 传入「页面内容根视图」。本类把该视图当前画面
 *    draw 成一张 Bitmap，塞进一个内部 ImageView（铺满胶囊、裁剪为圆角），
 *  - API 31+ 给这个 ImageView 设 [RenderEffect.createBlurEffect] —— 硬件实时高斯模糊；
 *  - API 26~30 没有 RenderEffect，退化为「半透明磨砂 + 渐变 + 描边」（仍是玻璃观感）。
 *  - 页面滚动 / 换页后，调用方调用 [refreshBackdrop]（内部 80ms 节流）。
 */
class FrostedGlassNavView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    /** 被模糊的页面根视图 */
    private var backdropSource: View? = null

    /** 承载模糊快照的 ImageView（铺满整个容器） */
    private val backdropView: ImageView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.MATRIX
        setWillNotDraw(false)
        // 圆角裁剪
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
            }
        }
        alpha = 1f
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var snapshot: Bitmap? = null
    private var lastRefreshAt = 0L

    init {
        setWillNotDraw(false)
        addView(backdropView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        // 容器自身裁剪成胶囊（让高光/描边也贴形）
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
            }
        }
    }

    /** 指定“要透出来”的背景内容视图（页面根容器，不含本导航条）。 */
    fun setBackdropSource(source: View?) {
        backdropSource = source
        refreshBackdrop(force = true)
    }

    /** 刷新背景快照；页面滚动 / 换页 / 刷新数据后调用。80ms 节流。 */
    fun refreshBackdrop(force: Boolean = false) {
        val src = backdropSource ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastRefreshAt < 80L) return
        lastRefreshAt = now

        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        src.draw(canvas)

        snapshot?.let { old ->
            if (old !== bmp && !old.isRecycled) old.recycle()
        }
        snapshot = bmp
        backdropView.setImageBitmap(bmp)

        // 快照是【整页】坐标系，本容器只截取自己覆盖的那一块 → 用 Matrix 平移
        backdropView.post { syncCropMatrix() }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val r = 16f * density
            backdropView.setRenderEffect(RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP))
        } else {
            // 低版本：无 GPU 模糊，靠半透明 + 渐变表现玻璃
            backdropView.setRenderEffect(null)
        }
    }

    /** 让整页快照对齐到本容器的屏幕位置：把容器在窗口里的坐标换算成背景源坐标系 */
    private fun syncCropMatrix() {
        val bmp = snapshot ?: return
        val src = backdropSource ?: return
        val locMe = IntArray(2)
        val locSrc = IntArray(2)
        getLocationInWindow(locMe)
        src.getLocationInWindow(locSrc)
        val dx = (locMe[0] - locSrc[0]).toFloat()
        val dy = (locMe[1] - locSrc[1]).toFloat()
        // 快照尺寸可能和源视图尺寸一致；若不一致按缩放比例补齐
        val sx = src.width.toFloat() / bmp.width.toFloat()
        val sy = src.height.toFloat() / bmp.height.toFloat()
        val m = android.graphics.Matrix()
        m.postScale(sx, sy)
        m.postTranslate(-dx, -dy)
        backdropView.scaleType = ImageView.ScaleType.MATRIX
        backdropView.imageMatrix = m
    }

    override fun dispatchDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) { super.dispatchDraw(canvas); return }

        // 1) 玻璃底（半透明）—— 在模糊层之下
        paint.style = Paint.Style.FILL
        paint.color = context.getColor(R.color.glass_tint)
        canvas.drawRoundRect(0f, 0f, w, h, h / 2f, h / 2f, paint)

        // 2) 子 View（blur 层）绘制
        super.dispatchDraw(canvas)

        // 3) 顶部高光渐变（叠在模糊层上）
        val highlightTop = Color.argb(110, 255, 255, 255)
        val highlightBottom = Color.TRANSPARENT
        val shader = LinearGradient(
            0f, 0f, 0f, h * 0.55f,
            intArrayOf(highlightTop, highlightBottom),
            null, Shader.TileMode.CLAMP
        )
        paint.shader = shader
        val path = Path().apply { addRoundRect(0f, 0f, w, h, h / 2f, h / 2f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        canvas.drawRect(0f, 0f, w, h, paint)
        canvas.restore()
        paint.shader = null

        // 细描边
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f * density
        paint.color = context.getColor(R.color.glass_tint_stroke)
        canvas.drawRoundRect(0.5f * density, 0.5f * density, w - 0.5f * density, h - 0.5f * density, h / 2f, h / 2f, paint)
        paint.style = Paint.Style.FILL
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        snapshot?.let { if (!it.isRecycled) it.recycle() }
        snapshot = null
        backdropView.setImageBitmap(null)
    }
}
