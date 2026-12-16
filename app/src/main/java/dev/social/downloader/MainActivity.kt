package dev.social.downloader
import android.Manifest
import android.content.*
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.util.Locale
import com.yausername.youtubedl_android.YoutubeDL

class MainActivity:ComponentActivity(){override fun onCreate(b:Bundle?){super.onCreate(b);if(android.os.Build.VERSION.SDK_INT>=33)requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),1);setContent{Theme{Screen()}}}}
class ShareActivity:ComponentActivity(){override fun onCreate(b:Bundle?){super.onCreate(b);val text=intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty();setContent{Theme{Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter){Surface(shape=MaterialTheme.shapes.extraLarge,color=MaterialTheme.colorScheme.surface){Screen(text,true){finish()}}}}}}}
@Composable fun Theme(content:@Composable ()->Unit){MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFFB9A7FF),background=Color(0xFF141518),surface=Color(0xFF202127)),content={CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,content=content)})}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Screen(initial:String="",quick:Boolean=false,close:()->Unit={}){
 val c=LocalContext.current;val scope=rememberCoroutineScope();val prefs=remember{Engine.prefs(c)};var input by remember{mutableStateOf(initial)};var tab by remember{mutableIntStateOf(0)};var info by remember{mutableStateOf<JSONObject?>(null)};var busy by remember{mutableStateOf(false)};var error by remember{mutableStateOf("")};var avc by remember{mutableStateOf(prefs.getBoolean("avc",false))};var auto by remember{mutableStateOf(prefs.getBoolean("auto",false))};var subs by remember{mutableStateOf(false)};var start by remember{mutableStateOf("")};var end by remember{mutableStateOf("")};val status by Engine.status.collectAsState();val queue by Engine.queue.collectAsState();val history by Engine.history.collectAsState()
 fun seconds(s:String):Long?{val m=Regex("(\\d{2,}):([0-5]\\d):([0-5]\\d)").matchEntire(s)?:return null;return m.groupValues[1].toLongOrNull()?.let{it*3600+m.groupValues[2].toLong()*60+m.groupValues[3].toLong()}}
 fun enqueue(h:Int=0,a:Boolean=false){val links=Engine.links(input);if(links.isEmpty()){error="أدخل رابطًا مدعومًا";return};if(start.isNotBlank()||end.isNotBlank()){val s=seconds(start);val e=seconds(end);if(s==null||e==null||e<=s){error="أدخل وقت بداية ونهاية صحيحين HH:MM:SS";return}};runCatching{Engine.add(c,links.map{Job(it,h,a,avc,start,end,subs)})}.onSuccess{info=null;input="";error="";if(quick)close() else tab=1}.onFailure{error=it.message.orEmpty()}}
 fun analyze(){val links=Engine.links(input);if(links.isEmpty()){error="الرابط غير مدعوم";return};if(auto){enqueue();return};busy=true;error="";info=null;scope.launch{try{info=withContext(Dispatchers.IO){Engine.inspect(c,links.first())}}catch(e:Exception){error=e.message?:"تعذر التحليل"}finally{busy=false}}}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch{error=withContext(Dispatchers.IO){runCatching{val bytes=c.contentResolver.openInputStream(uri)?.use{it.readBytes()}?:error("ملف غير صالح");require(bytes.size<=2_000_000);require(String(bytes).contains("Netscape HTTP Cookie File"));File(c.filesDir,"cookies.txt").writeBytes(bytes);"تم استيراد الملف"}.getOrElse{"تعذر استيراد الملف"}}}}
 LaunchedEffect(Unit){if(quick&&initial.isNotBlank())analyze()}
 Scaffold(containerColor=MaterialTheme.colorScheme.background,topBar={TopAppBar(title={Text("Social Downloader")},actions={if(quick)TextButton(onClick=close){Text("إغلاق")}})},bottomBar={if(!quick)NavigationBar{listOf("الرئيسية","التحميلات","الإعدادات").forEachIndexed{i,t->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Text(listOf("⌂","↓","⚙")[i])},label={Text(t)})}}}){padding->LazyColumn(Modifier.fillMaxWidth().then(if(quick)Modifier.heightIn(max=650.dp) else Modifier.fillMaxHeight()).padding(padding).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=20.dp)){
 if(tab==0){item{Text("حمّل بجودتك المفضلة",style=MaterialTheme.typography.headlineSmall);Text("YouTube • TikTok • Instagram • X")};item{OutlinedTextField(input,{input=it;info=null},label={Text("رابط أو عدة روابط")},modifier=Modifier.fillMaxWidth(),minLines=2);Row{TextButton(onClick={val cm=c.getSystemService(ClipboardManager::class.java);input=cm.primaryClip?.getItemAt(0)?.coerceToText(c)?.toString().orEmpty();info=null}){Text("لصق")};Button(onClick={analyze()},enabled=!busy){Text("تحليل الرابط")}};if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())};item{Toggle("توافق H.264",avc){avc=it;prefs.edit().putBoolean("avc",it).apply()};Toggle("الترجمة العربية والإنجليزية",subs){subs=it};Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(start,{start=it},label={Text("البداية")},placeholder={Text("00:00:00")},modifier=Modifier.weight(1f));OutlinedTextField(end,{end=it},label={Text("النهاية")},placeholder={Text("00:00:30")},modifier=Modifier.weight(1f))}}
 info?.let{root->val data=root.optJSONArray("entries")?.optJSONObject(0)?:root;val formats=data.optJSONArray("formats");val rows=(0 until (formats?.length()?:0)).mapNotNull{formats?.optJSONObject(it)}.filter{it.optInt("height")>0&&it.optString("vcodec")!="none"&&(!avc||it.optString("vcodec").startsWith("avc"))};item{Card{Column(Modifier.padding(12.dp)){AsyncImage(model=data.optString("thumbnail"),contentDescription="معاينة",modifier=Modifier.fillMaxWidth().height(150.dp));Text(data.optString("title"),style=MaterialTheme.typography.titleLarge);Text("${data.optString("extractor")} • ${data.optLong("duration")} ثانية");Text("عدد المقاطع: ${root.optJSONArray("entries")?.length()?:1}")}}};item{Button(onClick={enqueue()},modifier=Modifier.fillMaxWidth()){Text("أعلى جودة متاحة ${rows.maxOfOrNull{it.optInt("height")}?.let{"${it}p"}.orEmpty()}")}};items(rows.map{it.optInt("height")}.distinct().sortedDescending()){h->val f=rows.filter{it.optInt("height")==h}.maxByOrNull{it.optDouble("tbr",0.0)};val size=f?.let{it.optLong("filesize",it.optLong("filesize_approx",0))}?:0;OutlinedButton(onClick={enqueue(h)},modifier=Modifier.fillMaxWidth()){Text("${h}p • ${f?.optString("vcodec").orEmpty()} • ${if(size>0)String.format(Locale.US,"%.1f MB للفيديو",size/1048576.0) else "الحجم غير معروف"}")}};item{OutlinedButton(onClick={enqueue(a=true)},modifier=Modifier.fillMaxWidth()){Text("صوت فقط MP3")}}};item{Text("استخدم التطبيق فقط للمحتوى المصرح بتنزيله.",style=MaterialTheme.typography.bodySmall)}
 }else if(tab==1){item{Text(status.text.take(400));LinearProgressIndicator(progress={status.progress},modifier=Modifier.fillMaxWidth());Text("الطابور: ${queue.size}");Button(onClick={Engine.add(c,emptyList())},enabled=queue.isNotEmpty()&&!status.active){Text("استكمال الطابور")};TextButton(onClick={c.startService(Intent(c,DownloadService::class.java).setAction("cancel"))},enabled=status.active){Text("إلغاء الحالي")}};items(queue){j->Text(j.url)};item{Text("الملفات المحفوظة",style=MaterialTheme.typography.titleLarge)};items(history){f->Card{Column(Modifier.padding(12.dp)){Text(f.name);Row{TextButton(onClick={runCatching{c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(f.uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))}.onFailure{error="لا يمكن فتح الملف"}}){Text("تشغيل")};TextButton(onClick={c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(c.contentResolver.getType(Uri.parse(f.uri))?:"*/*").putExtra(Intent.EXTRA_STREAM,Uri.parse(f.uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),"مشاركة"))}){Text("مشاركة")}}}}}
 }else{item{Toggle("تحميل تلقائي بأعلى دقة",auto){auto=it;prefs.edit().putBoolean("auto",it).apply()};Toggle("تفضيل H.264",avc){avc=it;prefs.edit().putBoolean("avc",it).apply()};Button(enabled=!busy&&!status.active,onClick={busy=true;scope.launch{error=withContext(Dispatchers.IO){runCatching{Engine.init(c);YoutubeDL.getInstance().updateYoutubeDL(c.applicationContext,YoutubeDL.UpdateChannel.NIGHTLY);"اكتمل طلب التحديث"}.getOrElse{it.message?:"فشل التحديث"}};busy=false}}){Text("تحديث محرك التحميل")};OutlinedButton(onClick={picker.launch(arrayOf("text/plain","application/octet-stream"))}){Text("استيراد cookies.txt")};TextButton(onClick={File(c.filesDir,"cookies.txt").delete();error="تم حذف ملف الجلسة"}){Text("حذف ملف الجلسة")};Text("الملفات الحساسة تحفظ محليًا. لا تستورد جلسات لا تملكها.")}}
 if(error.isNotBlank())item{Text(error,color=MaterialTheme.colorScheme.error)}
 }}}
@Composable fun Toggle(label:String,value:Boolean,change:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(value,change)}}
