package dev.social.downloader

import android.content.*
import android.provider.MediaStore
import android.net.Uri
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.ffmpeg.FFmpeg
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Job(val url:String,val height:Int=0,val audio:Boolean=false,val avc:Boolean=false,val start:String="",val end:String="",val subs:Boolean=false,val id:String=UUID.randomUUID().toString()) {
 fun json()=JSONObject().put("url",url).put("height",height).put("audio",audio).put("avc",avc).put("start",start).put("end",end).put("subs",subs).put("id",id)
 companion object { fun read(o:JSONObject)=Job(o.getString("url"),o.optInt("height"),o.optBoolean("audio"),o.optBoolean("avc"),o.optString("start"),o.optString("end"),o.optBoolean("subs"),o.getString("id")) }
}
data class Saved(val name:String,val uri:String)
data class Status(val text:String="جاهز",val progress:Float=0f,val active:Boolean=false)
object Engine {
 val status=MutableStateFlow(Status()); val queue=MutableStateFlow<List<Job>>(emptyList()); val history=MutableStateFlow<List<Saved>>(emptyList())
 val lock=Any(); @Volatile private var ready=false
 fun prefs(c:Context)=c.getSharedPreferences("settings",0)
 @Synchronized fun init(c:Context){ if(!ready){ YoutubeDL.getInstance().init(c.applicationContext); FFmpeg.getInstance().init(c.applicationContext); ready=true } }
 fun links(s:String)=Regex("https?://[^\\s<>]+").findAll(s).map{it.value.trimEnd('.',',',')')}.filter{u-> val h=Uri.parse(u).host?.lowercase().orEmpty(); listOf("youtube.com","youtu.be","x.com","twitter.com","instagram.com","tiktok.com").any{h==it||h.endsWith(".$it")} }.distinct().toList()
 fun restore(c:Context)=synchronized(lock){ queue.value=runCatching{val a=JSONArray(prefs(c).getString("queue","[]")); (0 until a.length()).map{Job.read(a.getJSONObject(it))}}.getOrDefault(emptyList()); history.value=runCatching{val a=JSONArray(prefs(c).getString("history","[]")); (0 until a.length()).map{val o=a.getJSONObject(it); Saved(o.getString("name"),o.getString("uri"))}}.getOrDefault(emptyList()) }
 fun persist(c:Context){prefs(c).edit().putString("queue",JSONArray(queue.value.map{it.json()}).toString()).putString("history",JSONArray(history.value.map{JSONObject().put("name",it.name).put("uri",it.uri)}).toString()).commit()}
 fun add(c:Context,jobs:List<Job>){ synchronized(lock){queue.value=queue.value+jobs.filter{j->queue.value.none{it.url==j.url&&it.height==j.height&&it.audio==j.audio&&it.start==j.start&&it.end==j.end}};persist(c)}; androidx.core.content.ContextCompat.startForegroundService(c,Intent(c,DownloadService::class.java)) }
 fun cookies(c:Context,r:YoutubeDLRequest){val f=File(c.filesDir,"cookies.txt");if(f.isFile)r.addOption("--cookies",f.absolutePath)}
 fun inspect(c:Context,url:String):JSONObject {init(c);val r=YoutubeDLRequest(url);r.addOption("--dump-single-json");r.addOption("--skip-download");cookies(c,r);return JSONObject(YoutubeDL.getInstance().execute(r).out)}
 fun request(c:Context,j:Job,dir:File):YoutubeDLRequest {val r=YoutubeDLRequest(j.url);r.addOption("--no-mtime");r.addOption("--continue");r.addOption("--retries","5");r.addOption("--fragment-retries","5");r.addOption("--newline");r.addOption("-o",File(dir,"%(title).120B [%(id)s].%(ext)s").absolutePath);cookies(c,r)
 if(j.audio){r.addOption("-x");r.addOption("--audio-format","mp3");r.addOption("--audio-quality","0")}else{val h=if(j.height>0)"[height<=${j.height}]" else "";val v=if(j.avc)"[vcodec^=avc]" else "";val a=if(j.avc)"[acodec^=mp4a]" else "";r.addOption("-f","bv$h$v+ba$a/b$h$v$a");if(j.avc)r.addOption("--merge-output-format","mp4")}
 if(j.start.isNotBlank()&&j.end.isNotBlank())r.addOption("--download-sections","*${j.start}-${j.end}");if(j.subs){r.addOption("--write-auto-subs");r.addOption("--sub-langs","en,ar");r.addOption("--embed-subs")};return r }
 fun save(c:Context,f:File,audio:Boolean):Saved {val ext=f.extension.lowercase();val mime=when(ext){"mp3"->"audio/mpeg";"mp4"->"video/mp4";"webm"->"video/webm";"mkv"->"video/x-matroska";"m4a"->"audio/mp4";else->"application/octet-stream"};val values=ContentValues().apply{put(MediaStore.MediaColumns.DISPLAY_NAME,f.name);put(MediaStore.MediaColumns.MIME_TYPE,mime);put(MediaStore.MediaColumns.RELATIVE_PATH,if(audio)"Music/SocialDownloader" else "Movies/SocialDownloader");put(MediaStore.MediaColumns.IS_PENDING,1)};val resolver=c.contentResolver;val uri=resolver.insert(if(audio)MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values)?:error("تعذر الحفظ");try{resolver.openOutputStream(uri)?.use{out->f.inputStream().use{it.copyTo(out)}}?:error("تعذر فتح الملف");resolver.update(uri,ContentValues().apply{put(MediaStore.MediaColumns.IS_PENDING,0)},null,null);return Saved(f.name,uri.toString())}catch(e:Exception){resolver.delete(uri,null,null);throw e}}
}
class App:android.app.Application(){override fun onCreate(){super.onCreate();Engine.restore(this)}}
