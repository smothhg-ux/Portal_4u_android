package com.portalpasazera.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.portalpasazera.R
import com.portalpasazera.data.*
import com.portalpasazera.ui.LocalVision
import kotlinx.coroutines.*
import java.time.*
import kotlin.math.*
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.core.content.FileProvider
import java.io.File

private fun decodePhoto(context:Context, uri:Uri):Bitmap? = runCatching {
    val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,opts) }
    if(opts.outWidth<=0 || opts.outHeight<=0) return null
    while(max(opts.outWidth,opts.outHeight)/opts.inSampleSize > 1440) opts.inSampleSize*=2
    opts.inJustDecodeBounds=false
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,opts) }
}.getOrNull()

@Composable
internal fun PhotoPicker(value:String, update:(String)->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) scope.launch {
            val result=withContext(Dispatchers.IO) {
                val bitmap=decodePhoto(context,uri) ?: return@withContext null
                runCatching {
                    val folder=File(context.filesDir,"pictures").apply { mkdirs() }
                    val file=File.createTempFile("rail",".jpg",folder)
                    file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG,90,it)) }
                    file.name
                }.getOrNull()
            }
            if(result==null)Toast.makeText(context,R.string.ex_error,Toast.LENGTH_SHORT).show()
            else update(result)
        }
    }
    Row(verticalAlignment=Alignment.CenterVertically) {
        OutlinedButton({ open.launch(arrayOf("image/*")) }) { Text(stringResource(R.string.ex_photo)) }
        if(value.isNotEmpty()) TextButton({update("")}){Text(stringResource(R.string.saved_remove_cd))}
    }
    Photo(value)
}

@Composable
internal fun Photo(file:String) {
    if(file.isBlank()) return
    val context=LocalContext.current
    val photo by produceState<Bitmap?>(null,file) {
        value=null
        value=withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(File(context.filesDir,"pictures/"+file.substringAfterLast('/')).path)
        }
    }
    photo?.let { Image(it.asImageBitmap(),null,Modifier.fillMaxWidth().heightIn(max=210.dp),contentScale=ContentScale.Fit) }
}

@Composable
internal fun TrainStudio(train:TrainService) {
    val context=LocalContext.current
    val key=train.id+"@"+train.serviceDate
    val prefs=remember { context.getSharedPreferences("stock22",0) }
    var file by remember(key){mutableStateOf(prefs.getString(key,"").orEmpty())}
    var model by remember(key){mutableStateOf(prefs.getString("model:"+key,"").orEmpty())}
    var expanded by remember(key){mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            FilledTonalButton(enabled=!busy,onClick={
                busy=true
                scope.launch {
                    try {
                        val uri=withContext(Dispatchers.IO) { makeCard(context,train,file,model) }
                        val intent=Intent(Intent.ACTION_SEND).setType("image/png")
                            .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        context.startActivity(Intent.createChooser(intent,null))
                    } catch(e:CancellationException){throw e}
                    catch(_:Exception){Toast.makeText(context,R.string.ex_error,Toast.LENGTH_SHORT).show()}
                    finally {busy=false}
                }
            }) { Text(stringResource(R.string.ex_card)) }
            TextButton({expanded=!expanded}){Text(stringResource(R.string.ex_stock))}
        }
        if(expanded) {
            OutlinedTextField(model,{model=it.take(80);prefs.edit().putString("model:"+key,model).apply()},
                label={Text(stringResource(R.string.ex_model))},modifier=Modifier.fillMaxWidth(), singleLine=true)
            PhotoPicker(file) { new ->
                val old=file
                file=new
                prefs.edit().putString(key,new).apply()
                if(old.isNotEmpty() && old!=new) File(context.filesDir,"pictures/"+old.substringAfterLast('/')).delete()
            }
        } else {
            if(model.isNotEmpty())Text(stringResource(R.string.ex_model)+" · "+model)
            Photo(file)
        }
    }
}

private fun makeCard(context:Context,t:TrainService,file:String,model:String):Uri {
    val folder=File(context.cacheDir,"cards").apply { mkdirs() }
    folder.listFiles()?.filter { it.lastModified()<System.currentTimeMillis()-86400000L }?.forEach { it.delete() }
    val out=File.createTempFile("Portal4u-", ".png",folder)
    val image=Bitmap.createBitmap(1080,1350,Bitmap.Config.ARGB_8888)
    val canvas=android.graphics.Canvas(image)
    val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val accent=railInk(t.id).rgb
    val white=0xfff4f9ff.toInt()
    val grey=0xffb3c2d0.toInt()
    canvas.drawColor(0xff08121b.toInt())
    p.color=accent
    p.alpha=30
    canvas.drawCircle(910f,90f,550f,p)
    fun label(s:String,x:Float,y:Float,size:Float,color:Int,width:Float=924f) {
        p.color=color
        p.typeface=if(size>=48f) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        p.textSize=size
        while(p.textSize>26f && p.measureText(s)>width)p.textSize-=2f
        val text=if(p.measureText(s)>width) s.take(p.breakText(s,true,width-38f,null))+"…" else s
        canvas.drawText(text,x,y,p)
    }
    label("PORTAL 4U     /     RAIL EXPLORER",76f,100f,34f,accent)
    label(t.number,76f,232f,88f,white)
    label(t.carrier.name+"   ·   "+(t.serviceDate ?: ""),76f,301f,39f,grey)
    val photo=if(file.isBlank())null else BitmapFactory.decodeFile(File(context.filesDir,"pictures/"+file.substringAfterLast('/')).path)
    if(photo!=null) {
        val scale=min(940f/photo.width,388f/photo.height)
        val x=photo.width*scale/2
        val y=photo.height*scale/2
        p.color=white
        canvas.drawBitmap(photo,null,android.graphics.RectF(540-x,545-y,540+x,545+y),p)
    } else {
        for(i in 0..5){
            p.color=accent
            p.alpha=45+i*28
            canvas.drawRoundRect(80f+i*122,640f-i*44,188f+i*122,688f-i*44,12f,12f,p)
        }
        p.color=accent
        canvas.drawCircle(899f,398f,42f,p)
    }
    if(model.isNotBlank()) label(context.getString(R.string.ex_model)+" · "+model,76f,795f,32f,grey)
    p.color=accent
    canvas.drawLine(99f,872f,99f,1000f,p.apply { strokeWidth=6f })
    for(y in listOf(872f,1000f))canvas.drawCircle(99f,y,15f,p)
    label(t.stops.firstOrNull()?.station?.name ?: t.origin.name,152f,890f,56f,white,850f)
    label(t.stops.lastOrNull()?.station?.name ?: t.destination.name,152f,1018f,56f,white,850f)
    label(context.getString(R.string.share_actual),76f,1150f,30f,grey,410f)
    label(t.actualTime.toString().take(5),76f,1260f,88f,accent)
    label(context.getString(R.string.share_delay),575f,1150f,30f,grey,425f)
    label(if(t.status==ServiceStatus.CANCELLED) "—" else t.delayMinutes.toString()+" min",575f,1260f,78f,white,425f)
    out.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG,100,it)) }
    return FileProvider.getUriForFile(context,context.packageName+".cards",out)
}