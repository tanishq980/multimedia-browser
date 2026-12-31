package com.multimediabrowser

import android.app.Activity
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.TextView
import kotlin.math.max
import kotlin.math.min

/** Samples only the bundled artwork. Never snapshots the web player or login fields. */
internal object Liquid29 {
    fun surface(v: View, tint: Int, light: Boolean=false, scene: View?=null) {
        val l=v.paddingLeft; val t=v.paddingTop; val r=v.paddingRight; val b=v.paddingBottom
        v.backgroundTintList=null
        v.background=Lens(v,tint,light,scene)
        v.setPadding(l,t,r,b)
    }
    fun backdrop(v: View, tint: Int, dim: Boolean=false) {
        v.background=Lens(v,tint,false,v,true,dim)
    }
    fun sheet(host:Activity,dialog:android.app.Dialog,tint:Int=Studio20.accent(host)) {
        dialog.window?.setBackgroundDrawable(Lens(host.window.decorView,tint,false,null))
    }
    fun home(host:Activity,tone:Int) {
        val root=host.findViewById<View>(R.id.auroraRoot)
        val dock=host.findViewById<View>(R.id.auroraDock)
        val phone=host.findViewById<View>(R.id.launchBrowserButton) is TextView &&
            host.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT &&
            host.findViewById<View>(R.id.pairPhone)==null
        val scene=if(phone) root else null
        surface(dock,tone,scene=scene)
        surface(host.findViewById<View>(R.id.nav_home),tone)
        if(!phone)return
        backdrop(root,tone)
        val name=host.findViewById<TextView>(R.id.featureName)
        Studio20.title(name)
        Studio20.title(host.findViewById<TextView>(R.id.wordmark))
        surface(name.parent as View,tone,scene=root)
        surface(host.findViewById<View>(R.id.searchPrompt).parent as View,tone,scene=root)
        surface(host.findViewById<View>(R.id.nav_voice),tone)
        for(id in intArrayOf(R.id.castShortcut,R.id.profileShortcut)){
            host.findViewById<View>(id)?.let { surface(it,tone,scene=root) }
        }
    }

    private class Lens(
        val view:View,val tint:Int,val light:Boolean,val scene:View?,
        val paper:Boolean=false,val dim:Boolean=false
    ):Drawable() {
        private val d=view.resources.displayMetrics.density
        private val area=RectF()
        private val inner=RectF()
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val image=if(scene!=null) (view.context.getDrawable(R.drawable.aurora_ocean) as? BitmapDrawable)?.bitmap else null
        private val texture=image?.let { BitmapShader(it,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP) }
        private val matrix=Matrix()
        private val origin=IntArray(2)
        private val offset=IntArray(2)
        private var radius=0f
        private var layerAlpha=255
        private var hot=false
        private var fill:Shader?=null
        private var edge:Shader?=null
        private var glint:Shader?=null
        private fun tone(a:Int)=(tint and 0xffffff) or (a shl 24)
        override fun onBoundsChange(bounds:Rect){
            area.set(bounds)
            if(bounds.isEmpty)return
            if(!paper) area.inset(d,d)
            inner.set(area)
            inner.inset(2.4f*d,2.4f*d)
            radius=if(paper) 0f else min(32f*d,min(area.height(),area.width())*.5f)
            val colors=when {
                paper && dim -> intArrayOf(0xc505111b.toInt(),0xda051018.toInt(),0xf2041015.toInt(),0xdb051218.toInt())
                paper -> intArrayOf(0x99061520.toInt(),0x13031421,0xb804121b.toInt(),0x88000b12.toInt())
                light -> intArrayOf(Color.WHITE,tone(255),tone(226),0xffeeffff.toInt())
                area.height()>104*d -> intArrayOf(0xf5213941.toInt(),0xfa102128.toInt(),0xfa061119.toInt(),0xf5182a31.toInt())
                else -> intArrayOf(0xdc365864.toInt(),0xc5112931.toInt(),0xd4071822.toInt(),0xc9204047.toInt())
            }
            fill=LinearGradient(0f,area.top,0f,area.bottom,colors,
                if(paper) floatArrayOf(0f,.24f,.59f,1f) else floatArrayOf(0f,.22f,.76f,1f),Shader.TileMode.CLAMP)
            edge=LinearGradient(area.left,area.top,area.right,area.bottom,
                intArrayOf(0x66ffffff,Color.WHITE,tone(92),0x25ffffff,tone(195),0xe6ffffff.toInt(),tone(84)),
                floatArrayOf(0f,.11f,.28f,.5f,.78f,.9f,1f),Shader.TileMode.CLAMP)
            glint=LinearGradient(area.left,area.top,area.left,area.bottom,
                intArrayOf(0x66ffffff,0x00ffffff,0x00ffffff,tone(98)),floatArrayOf(0f,.16f,.83f,1f),Shader.TileMode.CLAMP)
        }
        override fun getOutline(outline:Outline){outline.setRoundRect(bounds,radius)}
        override fun isStateful()=true
        override fun onStateChange(state:IntArray):Boolean {
            val next=android.R.attr.state_pressed in state || android.R.attr.state_focused in state
            if(next==hot)return false
            hot=next
            invalidateSelf()
            return true
        }
        override fun draw(canvas:Canvas){
            if(area.isEmpty)return
            paint.style=Paint.Style.FILL
            paint.color=Color.WHITE
            paint.alpha=layerAlpha
            if(texture!=null && image!=null && scene!=null && scene.width>0 && scene.height>0){
                if(!paper){
                    view.getLocationInWindow(offset)
                    scene.getLocationInWindow(origin)
                }
                val scale=max(scene.width.toFloat()/image.width,scene.height.toFloat()/image.height)
                matrix.setScale(scale,scale)
                matrix.postTranslate((scene.width-image.width*scale)*.5f+origin[0]-offset[0],
                    (scene.height-image.height*scale)*.5f+origin[1]-offset[1])
                if(!paper) matrix.postScale(1.06f,1.32f,area.centerX(),area.centerY())
                texture.setLocalMatrix(matrix)
                paint.shader=texture
                canvas.drawRoundRect(area,radius,radius,paint)
            }
            paint.shader=fill
            canvas.drawRoundRect(area,radius,radius,paint)
            if(paper){
                paint.shader=null
                paint.color=tone(if(dim) 8 else 14)
                canvas.drawRect(area,paint)
                return
            }
            if(hot){
                paint.shader=null
                paint.color=if(light) 0x99ffffff.toInt() else tone(68)
                canvas.drawRoundRect(area,radius,radius,paint)
            }
            paint.color=Color.WHITE
            paint.alpha=layerAlpha
            paint.style=Paint.Style.STROKE
            if(!inner.isEmpty){
                paint.shader=glint
                paint.strokeWidth=2.6f*d
                val curve=(radius-2.4f*d).coerceAtLeast(0f)
                canvas.drawRoundRect(inner,curve,curve,paint)
            }
            paint.shader=if(hot) null else edge
            paint.strokeWidth=if(hot) 2*d else 1.05f*d
            canvas.drawRoundRect(area,radius,radius,paint)
        }
        override fun setAlpha(alpha:Int){layerAlpha=alpha;invalidateSelf()}
        override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
        @Deprecated("Legacy drawable opacity")
        override fun getOpacity()=PixelFormat.TRANSLUCENT
    }
}
