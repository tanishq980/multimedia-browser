package com.multimediabrowser

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.widget.ImageView
import kotlin.math.*

class SilkWave(context: Context, attrs: AttributeSet?) : ImageView(context,attrs) {
    init { setWillNotDraw(false) }
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val curve = Path()
    private val lines = ArrayList<Pair<Path,Int>>()
    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int) {
        super.onSizeChanged(w,h,oldw,oldh)
        if (w <= 0 || h <= 0) return
        brush.shader = LinearGradient(0f,0f,w.toFloat(),0f,
            intArrayOf(0xff8c99ff.toInt(),0xffb7f9ff.toInt(),0xff53eddf.toInt(),0xffd3b5ff.toInt(),0xff95bfff.toInt()),null,Shader.TileMode.CLAMP)
        brush.style=Paint.Style.STROKE
        lines.clear()
        for (i in -38..38) {
            val z=i/38f
            curve.reset()
            for (k in 0..96) {
                val x=k/96f
                val y=.5f-.17f*cos(7.2f*x-.62f+z*.6f)+.135f*z*cos(5.4f*x+.95f)+.06f*z
                if(k==0) curve.moveTo(0f,h*y) else curve.lineTo(x*w,h*y)
            }
            lines.add(Path(curve) to (12+75*(1f-abs(z))*(1f-abs(z))).toInt())
        }
    }
    override fun onDraw(canvas: Canvas) {
        if(lines.isEmpty()) return
        for (k in 14 downTo 1) {
            brush.strokeWidth=height*.046f*k
            brush.alpha=3
            canvas.drawPath(lines[38].first,brush)
        }
        brush.strokeWidth=max(1f,height*.0035f)
        for ((i,line) in lines.withIndex()) {
            brush.alpha=if(i==38 || i==56) 238 else line.second
            canvas.drawPath(line.first,brush)
        }
    }
}
