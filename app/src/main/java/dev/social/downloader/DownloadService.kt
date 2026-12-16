package dev.social.downloader
import android.app.*
import android.content.*
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.*
import java.io.File

class DownloadService:Service(){
 private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO);private var worker:kotlinx.coroutines.Job?=null;@Volatile private var current:Job?=null;@Volatile private var cancelled=false
 override fun onBind(i:Intent?):IBinder?=null
 override fun onCreate(){super.onCreate();getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("downloads","التحميلات",NotificationManager.IMPORTANCE_LOW))}
 private fun notification(s:String,p:Int)=NotificationCompat.Builder(this,"downloads").setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("Social Downloader").setContentText(s.take(150)).setProgress(100,p,p==0).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)).addAction(android.R.drawable.ic_menu_close_clear_cancel,"إلغاء",PendingIntent.getService(this,1,Intent(this,DownloadService::class.java).setAction("cancel"),PendingIntent.FLAG_IMMUTABLE)).build()
 override fun onStartCommand(i:Intent?,flags:Int,startId:Int):Int{if(i?.action=="cancel"){cancelled=true;current?.let{YoutubeDL.getInstance().destroyProcessById(it.id)};return START_NOT_STICKY};startForeground(10,notification("جارٍ التحضير",0));if(worker?.isActive!=true)worker=scope.launch{runQueue()};return START_NOT_STICKY}
 private suspend fun runQueue(){while(currentCoroutineContext().isActive){val j=synchronized(Engine.lock){Engine.queue.value.firstOrNull()}?:break;current=j;cancelled=false;val dir=File(filesDir,"jobs/${j.id}").apply{mkdirs()};try{Engine.init(this);if(cancelled)throw IllegalStateException("ملغى");Engine.status.value=Status("جارٍ التحميل",0f,true);YoutubeDL.getInstance().execute(Engine.request(this,j,dir),j.id){p,eta,line->val n=p.coerceIn(0f,100f);val msg="${n.toInt()}% • ${eta}s • $line";Engine.status.value=Status(msg,n/100,true);getSystemService(NotificationManager::class.java).notify(10,notification(msg,n.toInt()))};if(!cancelled){val files=dir.listFiles().orEmpty().filter{it.extension.lowercase() in listOf("mp4","webm","mkv","mp3","m4a","mov")};check(files.isNotEmpty()){ "لا توجد ملفات نهائية" };for(f in files){val saved=Engine.save(this,f,j.audio);synchronized(Engine.lock){Engine.history.value=listOf(saved)+Engine.history.value;Engine.persist(this)};f.delete()};Engine.status.value=Status("اكتمل التحميل",1f)}}catch(e:Exception){Engine.status.value=Status(if(cancelled)"تم الإلغاء" else "فشل: ${e.message}")};if(cancelled)dir.deleteRecursively();synchronized(Engine.lock){Engine.queue.value=Engine.queue.value.filterNot{it.id==j.id};Engine.persist(this)};current=null};withContext(Dispatchers.Main){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()}}
 override fun onTimeout(startId:Int,fgsType:Int){current?.let{YoutubeDL.getInstance().destroyProcessById(it.id)};scope.cancel();stopSelf()}
 override fun onDestroy(){current?.let{YoutubeDL.getInstance().destroyProcessById(it.id)};scope.cancel();super.onDestroy()}
}
