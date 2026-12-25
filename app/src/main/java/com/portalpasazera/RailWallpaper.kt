package com.portalpasazera

import android.graphics.*
import android.os.*
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/** Stylised railway lines, independent of the live feed. */
class RailWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = Tracks()

    inner class Tracks : Engine() {
        private val handler=Handler(Looper.getMainLooper())
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        private val pos=FloatArray(2)
        private val tangent=FloatArray(2)
        private val power=getSystemService(PowerManager::class.java)
        private val prefs=getSharedPreferences("rail_vision",0)
        private val colors=intArrayOf(0xff3ce1ab.toInt(),0xff6faaff.toInt(),0xffffaf69.toInt(),0xffea708a.toInt())
        private val lines=List(4) { i ->
            PathMeasure(Path().apply {
                moveTo(-110f,1200f+i*165)
                cubicTo(420f,1080f+i*165,150f,900f-i*75,520f,710f-i*68)
                cubicTo(840f,510f-i*68,760f,350f+i*170,1120f,90f+i*145)
            },false)
        }
        private val draw=Runnable { render() }
        private fun render() {
            handler.removeCallbacks(draw)
            if(!isVisible || !surfaceHolder.surface.isValid) return
            val reduced=power.isPowerSaveMode || prefs.getString("power","0")=="1"
            val canvas=try { surfaceHolder.lockCanvas() } catch (_:RuntimeException) { null } ?: return
            try {
                canvas.drawColor(0xff060d16.toInt())
                canvas.scale(canvas.width/1000f,canvas.height/2000f)
                for ((i,line) in lines.withIndex()) {
                    val path=Path()
                    line.getSegment(0f,line.length,path,true)
                    paint.color=colors[i]
                    paint.style=Paint.Style.STROKE
                    paint.strokeWidth=4f
                    paint.alpha=90
                    canvas.drawPath(path,paint)
                    paint.style=Paint.Style.FILL
                    for(j in 1..6) {
                        line.getPosTan(line.length*j/7,pos,null)
                        canvas.drawCircle(pos[0],pos[1],8f,paint)
                    }
                    val period=24000L+i*5000
                    val f=((SystemClock.elapsedRealtime()+i*8100)%period)/period.toFloat()
                    line.getPosTan(line.length*(if(i%2==0) f else 1-f),pos,tangent)
                    canvas.save()
                    canvas.translate(pos[0],pos[1])
                    canvas.rotate(Math.toDegrees(kotlin.math.atan2(tangent[1],tangent[0]).toDouble()).toFloat())
                    paint.alpha=30
                    canvas.drawRoundRect(-63f,-22f,63f,22f,22f,22f,paint)
                    paint.alpha=255
                    for(k in -1..1)canvas.drawRoundRect(k*30f-13,-10f,k*30f+13,10f,6f,6f,paint)
                    canvas.restore()
                }
            } finally { surfaceHolder.unlockCanvasAndPost(canvas) }
            if(isVisible)handler.postDelayed(draw,if(reduced) 500L else 50L)
        }
        override fun onVisibilityChanged(visible:Boolean) {
            if(visible)render() else handler.removeCallbacks(draw)
        }
        override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int) { render() }
        override fun onSurfaceDestroyed(holder:SurfaceHolder) {
            handler.removeCallbacks(draw)
            super.onSurfaceDestroyed(holder)
        }
        override fun onDestroy() { handler.removeCallbacks(draw); super.onDestroy() }
    }
}