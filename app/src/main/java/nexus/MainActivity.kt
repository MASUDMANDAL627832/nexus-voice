package nexus

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private var enabled by mutableStateOf(false)

    override fun onResume() {
        super.onResume()
        enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains("$packageName/") == true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Player.init(this)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = if (Build.VERSION.SDK_INT >= 31) { if (dark) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this) }
                else if (dark) darkColorScheme() else lightColorScheme()
            MaterialTheme(colors) {
                Surface(Modifier.fillMaxSize()) { Screen() }
            }
        }
    }

    @Composable
    private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
        ElevatedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                content()
            }
        }
    }

    @Composable
    private fun Screen() {
        val p = Player.prefs
        val status by Player.status.collectAsState()
        var auto by remember { mutableStateOf(p.getBoolean("auto", true)) }
        var lang by remember { mutableStateOf(p.getString("lang", "Auto")) }
        var apps by remember { mutableStateOf(allowedApps()) }
        var showApps by remember { mutableStateOf(false) }
        val installed = remember {
            packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
                .distinctBy { it.first }.filter { it.first != packageName && !isMoneyApp(it.first) }
                .sortedBy { it.second.lowercase() }
        }
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("NEXUS Voice", style = MaterialTheme.typography.headlineLarge)
            Section(if (enabled) "● চালু আছে" else "○ বন্ধ আছে") {
                Text(getString(R.string.why))
                Button({ startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, Modifier.fillMaxWidth()) {
                    Text(if (enabled) "সেটিংস / বন্ধ করুন" else "চালু করুন")
                }
            }
            Section("প্লেব্যাক: $status") {
                Row { Text("ChatGPT-র নতুন উত্তর নিজে পড়ুক", Modifier.weight(1f)); Switch(auto, {
                    auto = it; p.edit().putBoolean("auto", it).apply(); if (!it) Player.stop()
                }) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ Player.toggle() }) { Text("পজ / চালু") }
                    FilledTonalButton({ Player.stop() }) { Text("বন্ধ") }
                }
                OutlinedButton({ sendBroadcast(Intent("nexus.READ").setPackage(packageName)) }, enabled = enabled) { Text("শেষ উত্তর পড়ুন") }
            }
            Section("ভাষা ও কণ্ঠ") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Auto" to "Auto", "Bengali" to "বাংলা", "English" to "English").forEach { (key, label) ->
                        FilterChip(lang == key, { lang = key; p.edit().putString("lang", key).apply() }, { Text(label) })
                    }
                }
                listOf("speed" to "গতি", "pitch" to "পিচ").forEach { (key, label) ->
                    var v by remember { mutableFloatStateOf(p.getFloat(key, 1f)) }
                    Text("$label ${"%.1f".format(v)}")
                    Slider(v, { v = it; p.edit().putFloat(key, it).apply() }, valueRange = 0.5f..2f)
                }
                OutlinedButton({ Player.stop(); Player.add("This is NEXUS. আমি আপনার উত্তর পড়ে শোনাব।") }) { Text("কণ্ঠ পরীক্ষা") }
            }
            Section("কোন অ্যাপে পড়বে (${apps.size})") {
                TextButton({ showApps = !showApps }) { Text(if (showApps) "তালিকা বন্ধ করুন" else "অ্যাপ বাছাই করুন") }
                if (showApps) installed.forEach { (pkg, name) ->
                    Row { Text(name, Modifier.weight(1f)); Switch(pkg in apps, {
                        apps = if (it) apps + pkg else apps - pkg
                        p.edit().putStringSet("apps", apps).apply()
                    }) }
                }
            }
        }
    }
}
