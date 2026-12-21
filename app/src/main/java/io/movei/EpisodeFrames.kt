package io.movei

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as Pixel
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** On-demand extraction. No source writes or uploads. A file with multiple
 * episodes uses equal time windows as an approximation for its chapter boundaries. */
class EpisodeFrames(private val context:Context) {
    private val dir=File(context.cacheDir,"frames")
    private val limit=Semaphore(2)

    suspend fun frame(file:LocalVideo,part:Int):File?=withContext(Dispatchers.IO) {
        limit.withPermit {
            val input=listOf(file.root,file.docId,file.bytes,file.modified,part,file.episodes).joinToString("\u0000")
            val name=MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
                .joinToString("") { "%02x".format(it) }+".jpg"
            val target=File(dir,name)
            if(target.length()>0) return@withPermit target
            if(!file.present || file.bytes==0L) return@withPermit null
            val reader=MediaMetadataRetriever()
            try {
                val uri=DocumentsContract.buildDocumentUriUsingTree(Uri.parse(file.root),file.docId)
                reader.setDataSource(context,uri)
                val duration=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    ?.coerceIn(1,604800000) ?: return@withPermit null
                val count=file.episodes.split(',').size
                val width=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 16
                val height=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 9
                val scale=480f/maxOf(1,width,height)
                val w=(width*scale).toInt().coerceIn(1,480)
                val h=(height*scale).toInt().coerceIn(1,480)
                for(fraction in listOf(.27,.46,.63,.16)) {
                    currentCoroutineContext().ensureActive()
                    val time=(duration*1000.0*(part.coerceIn(0,count-1)+fraction)/count).toLong()
                    val frame=if(Build.VERSION.SDK_INT>=27) {
                        reader.getScaledFrameAtTime(time,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,w,h) ?: continue
                    } else {
                        val source=reader.getFrameAtTime(time,MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                        val scaled=Bitmap.createScaledBitmap(source,w,h,true)
                        if(scaled!==source) source.recycle()
                        scaled
                    }
                    try {
                        if(!usable(frame)) continue
                        dir.mkdirs()
                        val tmp=File.createTempFile("preview-", ".part",dir)
                        try {
                            tmp.outputStream().use { check(frame.compress(Bitmap.CompressFormat.JPEG,85,it)) }
                            if(tmp.renameTo(target) || target.isFile) return@withPermit target
                        } finally { tmp.delete() }
                    } finally { frame.recycle() }
                }
                null
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { null }
            finally { runCatching { reader.release() } }
        }
    }

    private fun usable(bitmap:Bitmap):Boolean {
        var lit=0
        var total=0
        for(y in 1..8) for(x in 1..12) {
            val pixel=bitmap.getPixel(x*bitmap.width/13,y*bitmap.height/9)
            val luma=(3*Pixel.red(pixel)+6*Pixel.green(pixel)+Pixel.blue(pixel))/10
            total+=luma
            if(luma>42) lit++
        }
        return lit>=14 && total>96*24
    }
}

@Composable
fun EpisodeFrame(model:MetadataModel,file:LocalVideo,part:Int,modifier:Modifier) {
    key(file.root,file.docId,file.modified,file.bytes,part,file.present) {
        val image by produceState<File?>(null) { value=model.frames.frame(file,part) }
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center) {
            if(image!=null) AsyncImage(image,"Frame · "+file.path.substringAfterLast('/'),Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            else Icon(Icons.Default.PlayArrow,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
