package com.example.webviewipdebugapp

import android.annotation.SuppressLint
import android.net.Proxy
import android.os.Bundle
import android.util.Log
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.webviewipdebugapp.ui.theme.WebViewIPDebugAppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

private const val DUMMY_USER = "admin"
private const val DUMMY_PASS = "admin123"

// ---------- centralized logger ----------
private const val TAG = "IP_DEBUG"
private const val LOG_PREFIX = "[com.example.webviewipdebugapp]"
private fun log(msg: String) = Log.d(TAG, "$LOG_PREFIX $msg")
private fun logErr(msg: String, e: Throwable) = Log.e(TAG, "$LOG_PREFIX $msg", e)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        log("===== APP LAUNCHED =====")
        log("MainActivity.onCreate() called")

        enableEdgeToEdge()

        setContent {
            WebViewIPDebugAppTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot() {
    var isLoggedIn by remember { mutableStateOf(false) }
    var deviceIp by remember { mutableStateOf<String?>(null) }
    var proxyInfo by remember { mutableStateOf<String?>(null) }
    var autoSyncEnabled by remember { mutableStateOf(false) }

    log("AppRoot() composed | loggedIn=$isLoggedIn | autoSync=$autoSyncEnabled")

    if (isLoggedIn) {
        DebugScreen(
            autoSyncEnabled = autoSyncEnabled,
            deviceIp = deviceIp,
            proxyInfo = proxyInfo,
            onDeviceIpUpdate = { deviceIp = it },
            onProxyInfoUpdate = { proxyInfo = it },
            onLogout = {
                log("⚡ Logout triggered")
                isLoggedIn = false
            }
        )
    } else {
        LoginScreen(
            autoSyncEnabled = autoSyncEnabled,
            onAutoSyncChange = {
                log("⚡ AutoSync toggled → $it")
                autoSyncEnabled = it
            },
            onLoginSuccess = {
                log("⚡ Login success")
                isLoggedIn = true
            }
        )
    }
}

@Composable
fun LoginScreen(
    autoSyncEnabled: Boolean,
    onAutoSyncChange: (Boolean) -> Unit,
    onLoginSuccess: () -> Unit
) {
    log("LoginScreen() composed | autoSync=$autoSyncEnabled")

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Login",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Demo creds → $DUMMY_USER / $DUMMY_PASS",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.outline
            )

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it
                    error = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Username") },
                singleLine = true
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    error = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )

            error?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {

                    Text(
                        text = "Test Setup",
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {

                        Column(modifier = Modifier.weight(1f)) {

                            Text(
                                text = "Auto-sync WebView",
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                text =
                                    if (autoSyncEnabled) {
                                        "ON → WebView refreshes automatically"
                                    } else {
                                        "OFF → First render may remain stale"
                                    },
                                fontSize = 12.sp
                            )
                        }

                        Switch(
                            checked = autoSyncEnabled,
                            onCheckedChange = onAutoSyncChange
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text =
                            """
                        FLOW
                        
                        • WebView renders immediately
                        
                        • IP fetch happens asynchronously
                        
                        • Native view auto updates
                        
                        • WebView only updates if recreated
                        
                        • Toggle ON recreates WebView
                        
                        • Second login works because
                          state already exists in memory
                        """.trimIndent(),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    log("→ Login button clicked")
                    if (username == DUMMY_USER && password == DUMMY_PASS) {
                        error = null
                        onLoginSuccess()
                    } else {
                        error = "Invalid credentials. Use $DUMMY_USER / $DUMMY_PASS"
                        log("← Login failed: invalid credentials")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Login")
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DebugScreen(
    autoSyncEnabled: Boolean,
    deviceIp: String?,
    proxyInfo: String?,
    onDeviceIpUpdate: (String) -> Unit,
    onProxyInfoUpdate: (String) -> Unit,
    onLogout: () -> Unit
) {
    log("DebugScreen() composed | ip=$deviceIp | proxy=$proxyInfo | autoSync=$autoSyncEnabled")

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Fires whenever deviceIp or proxyInfo change (also fires once on initial composition)
    LaunchedEffect(deviceIp, proxyInfo) {
        log("✓ State observed | ip=$deviceIp | proxy=$proxyInfo")
    }

    fun detectProxy(): String {
        log("→ detectProxy() called")
        return try {
            val host = System.getProperty("http.proxyHost")
            val port = System.getProperty("http.proxyPort")
            @Suppress("DEPRECATION")
            val proxy = Proxy.getDefaultHost()
            @Suppress("DEPRECATION")
            val proxyPort = Proxy.getDefaultPort()

            val result = when {
                host != null -> "JVM Proxy → $host:$port"
                proxy != null -> "System Proxy → $proxy:$proxyPort"
                else -> "No Proxy Detected"
            }
            log("← detectProxy() returned: $result")
            result
        } catch (e: Exception) {
            logErr("✗ detectProxy() failed", e)
            "Error detecting proxy"
        }
    }

    fun fetchLocalDeviceIP() {
        log("→ fetchLocalDeviceIP() called → GET https://api.ipify.org (async on IO thread)")
        scope.launch(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("https://api.ipify.org").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    requestMethod = "GET"
                }

                val code = conn.responseCode
                log("   ↳ HTTP $code")

                val publicIp = if (code == HttpURLConnection.HTTP_OK) {
                    conn.inputStream.bufferedReader().use { it.readText().trim() }
                } else {
                    "HTTP $code"
                }

                log("← fetchLocalDeviceIP() returned: $publicIp")
                onDeviceIpUpdate(publicIp)
            } catch (e: Exception) {
                logErr("✗ fetchLocalDeviceIP() failed", e)
                onDeviceIpUpdate("Failed: ${e.message ?: "unknown"}")
            } finally {
                conn?.disconnect()
            }
        }
    }

    fun generateHtml(): String {
        log("→ generateHtml() called | ip=$deviceIp | proxy=$proxyInfo")
        return """
            <html><body style="font-family:sans-serif;padding:20px;">
                <h2>Network Debug Report</h2>
                <p><b>Public IP:</b> ${deviceIp ?: "Unavailable during initial render"}</p>
                <p><b>Proxy:</b> ${proxyInfo ?: "Unavailable during initial render"}</p>
                <p style="color:gray;font-size:12px;">
                    ${if (autoSyncEnabled) "Auto-sync enabled" else "Auto-sync disabled"}
                </p>
            </body></html>
        """.trimIndent()
    }

    // Fires once on mount (after first composition completes)
    LaunchedEffect(Unit) {
        log("⚡ DebugScreen mounted → running network checks")
        if (proxyInfo == null) {
            onProxyInfoUpdate(detectProxy())
        } else {
            log("   ↳ proxy fetch skipped (state already populated: $proxyInfo)")
        }
        if (deviceIp == null) {
            fetchLocalDeviceIP()
        } else {
            log("   ↳ IP fetch skipped (state already populated: $deviceIp)")
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(12.dp)
                .verticalScroll(rememberScrollState())
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Column(modifier = Modifier.weight(1f)) {

                    Text(
                        text = "Debug Screen",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )

                    Text(
                        text =
                            if (autoSyncEnabled) {
                                "Auto-sync ON"
                            } else {
                                "Auto-sync OFF"
                            },
                        fontSize = 12.sp,
                        color =
                            if (autoSyncEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                    )
                }

                TextButton(onClick = onLogout) {
                    Text("Logout")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ---- Native View ----
            // Reads deviceIp/proxyInfo directly, so it re-renders on every state change.
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    log("🟢 Native card rendering | ip=$deviceIp | proxy=$proxyInfo")

                    Text(
                        text = "NATIVE VIEW",
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(text = "Public IP: ${deviceIp ?: "Fetching..."}")
                    Text(text = "Proxy: ${proxyInfo ?: "Checking..."}")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "WEBVIEW REPORT",
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            /*
             ---- WebView (controlled by key) ----

             Toggle OFF → key stays "static-webview" forever.
                          AndroidView keeps the same WebView instance,
                          factory is NOT called again → stale HTML stays.

             Toggle ON  → key includes deviceIp/proxyInfo.
                          When state changes, key changes,
                          AndroidView destroys old WebView and runs factory again
                          → fresh HTML with current data.

             The "📌 WebView key=..." log lets you see exactly when
             the key changes vs stays the same. If the key is the same
             across recompositions, no "🔵 WebView factory invoked" follows
             → that's the WebView staying stale.
            */
            val webViewKey =
                if (autoSyncEnabled) "${deviceIp}_${proxyInfo}"
                else "static-webview"

            log("📌 WebView block composing | key='$webViewKey' | autoSync=$autoSyncEnabled")

            key(webViewKey) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    factory = {
                        log("🔵 WebView factory invoked → NEW WebView created | ip=$deviceIp | proxy=$proxyInfo")
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            loadDataWithBaseURL(
                                null,
                                generateHtml(),
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    },
                    onRelease = {
                        log("🗑 WebView released (destroyed)")
                        it.destroy()
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {

                    Text(
                        text = "Flow Explanation",
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text =
                            """
                        FIRST LOGIN
                        
                        1. WebView renders immediately
                        
                        2. Async IP fetch still running
                        
                        3. Native view updates automatically
                        
                        4. WebView remains stale if toggle OFF
                        
                        SECOND LOGIN
                        
                        5. State already available
                        
                        6. WebView immediately renders correctly
                        
                        TOGGLE ON
                        
                        7. WebView recreates automatically
                           whenever IP/proxy changes
                        """.trimIndent(),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}