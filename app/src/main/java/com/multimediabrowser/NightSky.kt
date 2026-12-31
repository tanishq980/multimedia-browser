package com.multimediabrowser

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.*

/** Ambient, playback-clock driven light trails. No microphone or audio capture. */
class NightSky(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val cover by lazy { requireNotNull(context.getDrawable(R.drawable.aurora_ocean)).mutate() }
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trail = Path()
    var time = 0f
    var lite = false
    var night = false
    var scene = 0
    var wideCover=false
        set(value){ field=value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = min(w,h) * .30f
        if (!night && wideCover && w>0f && h>0f) {
            val factor=max(w/cover.intrinsicWidth.coerceAtLeast(1),h/cover.intrinsicHeight.coerceAtLeast(1))
            val dx=cover.intrinsicWidth*factor/2f
            val dy=cover.intrinsicHeight*factor/2f
            cover.setBounds((w/2-dx).toInt(),(h/2-dy).toInt(),(w/2+dx).toInt(),(h/2+dy).toInt())
            cover.draw(canvas)
            return
        }
        if (!night) {
            val side = min(w,h)*.90f
            val box=RectF((w-side)/2,(h-side)/2,(w+side)/2,(h+side)/2)
            val mask=Path().apply { addRoundRect(box,side*.065f,side*.065f,Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(mask)
            val scale=max(side/cover.intrinsicWidth.coerceAtLeast(1),side/cover.intrinsicHeight.coerceAtLeast(1))
            val dx=scale*cover.intrinsicWidth/2
            val dy=scale*cover.intrinsicHeight/2
            cover.setBounds((w/2-dx).toInt(),(h/2-dy).toInt(),(w/2+dx).toInt(),(h/2+dy).toInt())
            cover.draw(canvas)
            canvas.restore()
            pen.shader=null
            pen.style=Paint.Style.STROKE
            pen.strokeWidth=resources.displayMetrics.density
            pen.color=0x8de2fff7.toInt()
            canvas.drawRoundRect(box,side*.065f,side*.065f,pen)
            pen.style=Paint.Style.FILL
            return
        }
        pen.style=Paint.Style.STROKE
        pen.strokeWidth=resources.displayMetrics.density
        pen.color=0x367ce9dd
        canvas.drawCircle(w*.5f,h*.5f,r*1.28f,pen)
        pen.color=0x226dd6ff
        canvas.drawCircle(w*.5f,h*.5f,r*1.33f,pen)
        pen.style=Paint.Style.FILL
        val phase = time * .71f
        if(scene!=0){
            canvas.save()
            canvas.translate(w/2,h/2)
            pen.style=Paint.Style.STROKE
            val rings=if(lite)7 else 18
            if(scene==1){
                canvas.rotate(time*32f)
                pen.color=Color.rgb(243,192,111)
                for(i in 0 until rings){
                    pen.alpha=75+90*i/rings
                    pen.strokeWidth=max(1f,r*.009f)
                    canvas.drawCircle(0f,0f,r*(.45f+i*.76f/rings),pen)
                }
                pen.alpha=225
                pen.strokeWidth=r*.035f
                canvas.drawLine(0f,-r*.54f,0f,-r*1.10f,pen)
                pen.style=Paint.Style.FILL
                canvas.drawCircle(0f,0f,r*.37f,pen)
                pen.color=Color.rgb(31,23,25)
                canvas.drawCircle(0f,0f,r*.07f,pen)
            }else{
                for(i in 0 until rings){
                    val z=i.toFloat()/rings
                    canvas.rotate(180f/rings)
                    pen.color=Color.argb(155,100+(130*z).toInt(),220-(90*z).toInt(),255)
                    pen.strokeWidth=max(1f,r*.014f)
                    val y=r*(.55f+.22f*sin(phase+z*6.28f))
                    canvas.drawOval(-r*1.17f,-y,r*1.17f,y,pen)
                }
                pen.style=Paint.Style.FILL
                pen.color=Color.rgb(179,246,240)
                canvas.drawCircle(r*cos(phase),r*sin(phase),r*.07f,pen)
            }
            canvas.restore()
            return
        }
        val count = if (lite) 5 else if (night) 36 else 12
        val steps = if (lite) 60 else 144
        canvas.save()
        canvas.translate(w/2, h/2)
        pen.style = Paint.Style.STROKE
        for (j in 0 until count) {
            val z = j.toFloat()/count
            val hue = if (night) (216f + 47f*sin(time*.4f+z*5f)) else 158f+56f*z
            hsv[0] = hue
            pen.color = Color.HSVToColor(if (j == 0) 245 else 125, hsv)
            pen.strokeWidth = if (j == 0) r*.029f else max(1f,r*.009f)
            trail.reset()
            for (k in 0..steps) {
                val a = (2*PI*k/steps).toFloat()
                val rad = r*(.93f + .24f*sin(2*a+phase+z*5.6f) + .09f*cos(3*a-phase*1.4f+z))
                val x = rad*cos(a)
                val y = rad*sin(a)*(.84f+.14f*cos(phase+z*5f))
                if (k==0) trail.moveTo(x,y) else trail.lineTo(x,y)
            }
            canvas.drawPath(trail,pen)
        }
        pen.style = Paint.Style.FILL
        pen.color = Color.rgb(186,246,255)
        for (i in -2..2) {
            val x = i * r * .13f
            val y = r*(.06f+.13f*abs(sin(phase*3+i)))
            canvas.drawRoundRect(x-r*.029f,-y,x+r*.029f,y,r*.029f,r*.029f,pen)
        }
        canvas.restore()
    }
    private val hsv = floatArrayOf(160f,.56f,1f)
}
