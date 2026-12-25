package com.nabdai.app

import android.Manifest
import android.app.Activity
import android.content.*
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nabdai.app.audio.CaptureService
import com.nabdai.app.data.SecurePrefs

private val Navy = Color(0xFF080B18)
private val Panel = Color(0xFF141A2D)
private val Cyan = Color(0xFF55D6E8)

class MainActivity : ComponentActivity() {
    private lateinit var prefs: SecurePrefs
    private var pendingStart by mutableStateOf(false)
    private var chosenVoice: String = "Sulafat"
    private var chosenProfile: String = "أفلام Netflix"
    private val captureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val service = Intent(this, CaptureService::class.java).putExtra("resultCode", result.resultCode).putExtra("data", result.data).putExtra("voice", chosenVoice).putExtra("profile", chosenProfile)
            ContextCompat.startForegroundService(this, service)
            pendingStart = false
        }
    }
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) continuePermissions() }
    private val notificationLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) requestCapture() }
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); prefs = SecurePrefs(this); setContent { NabdScreen() } }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable private fun NabdScreen() {
        var key by remember { mutableStateOf(prefs.apiKey) }
        var status by remember { mutableStateOf("جاهز — أضف مفتاح Gemini API") }
        var latest by remember { mutableStateOf("ستظهر الترجمة هنا أثناء التشغيل") }
        var voice by remember { mutableStateOf("Sulafat") }
        var profile by remember { mutableStateOf("أفلام Netflix") }
        val voices = listOf("Sulafat", "Aoede", "Despina", "Vindemiatrix", "Leda", "Callirrhoe", "Kore", "Achernar")
        DisposableEffect(Unit) {
            val receiver = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) { i?.getStringExtra("text")?.let { latest = it }; i?.getStringExtra("state")?.let { status = it } } }
            val filter = IntentFilter().apply { addAction("com.nabdai.NABD_TEXT"); addAction("com.nabdai.NABD_STATE") }
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(receiver, filter)
            }
            onDispose { unregisterReceiver(receiver) }
        }
        MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Navy, surface = Panel)) {
            Column(Modifier.fillMaxSize().background(Navy).windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Cyan, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(48.dp)) { Box(contentAlignment = Alignment.Center) { Text("N", color = Navy, fontSize = 28.sp, fontWeight = FontWeight.Black) } }
                    Spacer(Modifier.width(12.dp)); Column { Text("نبض AI", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold); Text("NABD LIVE TRANSLATOR", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp) }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("محرك الترجمة", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Gemini 4 Live · ترجمة صوتية مباشرة", color = Cyan)
                    Text("الصوت يلتقط من التطبيقات الأخرى فقط، وليس من الميكروفون كمصدر ترجمة.", color = Color.LightGray, fontSize = 12.sp)
                    Text("حالة الاتصال: $status", color = Color.White, fontSize = 13.sp)
                } }
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("مفتاح Gemini API", color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = key, onValueChange = { key = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("ألصق مفتاح API") }, visualTransformation = PasswordVisualTransformation())
                    Button(onClick = { prefs.apiKey = key; status = if (key.isBlank()) "أدخل المفتاح أولاً" else "تم حفظ المفتاح مشفّراً على الجهاز" }, modifier = Modifier.fillMaxWidth()) { Text("حفظ المفتاح") }
                    OutlinedButton(onClick = { testConnection(key) { status = it } }, modifier = Modifier.fillMaxWidth(), enabled = key.isNotBlank()) { Text("فحص الاتصال") }
                } }
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("الصوت النسائي", color = Color.White, fontWeight = FontWeight.Bold)
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(value = voice, onValueChange = {}, readOnly = true, modifier = Modifier.menuAnchor().fillMaxWidth(), label = { Text("الصوت") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { voices.forEach { v -> DropdownMenuItem(text = { Text(v) }, onClick = { voice = v; chosenVoice = v; expanded = false }) } }
                    }
                    Text("الأصوات المحددة مبدئياً من مكتبة Google؛ الصوت المستخدم حالياً هو الصوت المحدد عند بدء الجلسة.", color = Color.LightGray, fontSize = 11.sp)
                } }
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("بروفايلات المشاهدة", color = Color.White, fontWeight = FontWeight.Bold)
                    val profiles = listOf("أفلام Netflix", "مشاهدة ليلية همس", "مسلسلات طويلة", "الوضع المجاني السريع", "ترجمة صامتة", "لهجة عراقية")
                    var pExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = pExpanded, onExpandedChange = { pExpanded = it }) {
                        OutlinedTextField(value = profile, onValueChange = {}, readOnly = true, modifier = Modifier.menuAnchor().fillMaxWidth(), label = { Text("البروفايل") })
                        ExposedDropdownMenu(expanded = pExpanded, onDismissRequest = { pExpanded = false }) { profiles.forEach { p -> DropdownMenuItem(text = { Text(p) }, onClick = { profile = p; chosenProfile = p; pExpanded = false }) } }
                    }
                } }
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("آخر ترجمة", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(latest, color = Color.White, fontSize = 20.sp, lineHeight = 28.sp)
                    OutlinedButton(onClick = { val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager; cm.setPrimaryClip(ClipData.newPlainText("Nabd AI", latest)); status = "تم نسخ آخر ترجمة" }) { Text("نسخ") }
                } }
                Button(onClick = { if (key.isBlank()) status = "احفظ مفتاح Gemini أولاً" else startFlow() }, modifier = Modifier.fillMaxWidth().height(54.dp)) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("تشغيل الترجمة والدبلجة الفورية", fontWeight = FontWeight.Bold) }
                OutlinedButton(onClick = { stopService(Intent(this@MainActivity, CaptureService::class.java).setAction("STOP")); status = "تم طلب إيقاف الترجمة" }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Stop, null); Spacer(Modifier.width(8.dp)); Text("إيقاف") }
                Text("تنبيه: بعض التطبيقات تمنع التقاط صوتها بسياسة DRM أو إعدادات الصوت في التطبيق نفسه.", color = Color.Gray, fontSize = 11.sp)
            }
        }
    }

    private fun startFlow() {
        if (!Settings.canDrawOverlays(this)) { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))); return }
        continuePermissions()
    }
    private fun continuePermissions() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO); return
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS); return
        }
        requestCapture()
    }
    private fun requestCapture() { val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager; captureLauncher.launch(mgr.createScreenCaptureIntent()) }

    private fun testConnection(apiKey: String, done: (String) -> Unit) {
        Thread {
            try {
                val request = okhttp3.Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey").build()
                val response = okhttp3.OkHttpClient().newCall(request).execute()
                val msg = if (response.isSuccessful) "الاتصال ناجح — مفتاح API صالح" else "فشل الفحص: HTTP ${response.code} — تحقق من المفتاح وصلاحيات المشروع"
                response.close(); runOnUiThread { done(msg) }
            } catch (e: Exception) { runOnUiThread { done("تعذر الاتصال: ${e.message}") } }
        }.start()
    }
}
