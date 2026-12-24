package com.example.sampleapp

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.os.LocaleListCompat

class MainActivity : ComponentActivity() {

    private var numbersState by mutableStateOf<List<String>>(emptyList())
    private var webViewsState by mutableStateOf<List<WebView>>(emptyList())
    private var showClearDialog by mutableStateOf(false)
    private var showLangDialog by mutableStateOf(false)

    // Wait time after page finished before injecting JS
    private val waitTimeMs = 5000L

    private val pickTxtLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val list = NumberStore.readFromUri(this, uri)
            if (list.isNotEmpty()) {
                NumberStore.saveAll(this, list)
                numbersState = NumberStore.currentBatch(this)
                reloadAllWebViews()
                Toast.makeText(this, "Loaded ${list.size} numbers", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "No numbers found in file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        numbersState = NumberStore.currentBatch(this)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                AppScreen()
            }
        }
    }

    private fun reloadAllWebViews() {
        webViewsState.forEach { wv ->
            wv.loadUrl("https://www.instagram.com/accounts/signup/phone")
        }
    }

    @Composable
    fun AppScreen() {
        Box(Modifier.fillMaxSize().background(Color.White)) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    InstagramPane(
                        number = numbersState.getOrNull(0) ?: "",
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    InstagramPane(
                        number = numbersState.getOrNull(1) ?: "",
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    InstagramPane(
                        number = numbersState.getOrNull(2) ?: "",
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    InstagramPane(
                        number = numbersState.getOrNull(3) ?: "",
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                horizontalAlignment = Alignment.End
            ) {
                SmallButton("Load .txt") {
                    pickTxtLauncher.launch(arrayOf("text/plain", "*/*"))
                }
                SmallButton("Next") {
                    numbersState = NumberStore.currentBatch(this@MainActivity, advance = true)
                    reloadAllWebViews()
                }
                SmallButton("Clear Data") { showClearDialog = true }
                SmallButton("Language") { showLangDialog = true }
            }
        }

        if (showClearDialog) {
            AlertDialog(
                onDismissRequest = { showClearDialog = false },
                title = { Text("Clear All Data") },
                text = { Text("WebView data will be cleared. The current 4 numbers will still be used.") },
                confirmButton = {
                    TextButton(onClick = {
                        val cookieManager = CookieManager.getInstance()
                        webViewsState.forEach { wv ->
                            wv.clearCache(true)
                            wv.clearHistory()
                            cookieManager.setCookie("https://www.instagram.com", "; Max-Age=0")
                        }
                        cookieManager.flush()
                        reloadAllWebViews()
                        numbersState = NumberStore.currentBatch(this@MainActivity, advance = false)
                        showClearDialog = false
                    }) { Text("Clear") }
                },
                dismissButton = {
                    TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
                }
            )
        }

        if (showLangDialog) {
            val options = listOf("Auto (follow system)", "English", "中文", "বাংলা")
            val tags = listOf(null, "en", "zh", "bn")
            AlertDialog(
                onDismissRequest = { showLangDialog = false },
                title = { Text("Language") },
                text = {
                    Column {
                        options.forEachIndexed { i, label ->
                            TextButton(onClick = {
                                val tag = tags[i]
                                if (tag == null) {
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                                } else {
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                                }
                                showLangDialog = false
                            }) { Text(label) }
                        }
                    }
                },
                confirmButton = {}
            )
        }
    }

    @Composable
    fun SmallButton(label: String, onClick: () -> Unit) {
        Button(
            onClick = onClick,
            modifier = Modifier.padding(2.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) { Text(label) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    fun InstagramPane(number: String, modifier: Modifier = Modifier) {
        val currentNumber by rememberUpdatedState(number)

        Box(modifier = modifier.background(Color.White).padding(1.dp)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.WHITE)

                        // Enable third-party cookies (critical for Instagram login/signup)
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            javaScriptCanOpenWindowsAutomatically = true
                            mediaPlaybackRequiresUserGesture = false
                            databaseEnabled = true
                            setSupportZoom(false)
                            builtInZoomControls = false
                            displayZoomControls = false

                            // Clean Mobile Chrome User-Agent (removes "wv" WebView token)
                            userAgentString =
                                "Mozilla/5.0 (Linux; Android 10; SM-G973F) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                        }

                        webChromeClient = WebChromeClient()

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(
                                view: WebView?,
                                url: String?,
                                favicon: Bitmap?
                            ) {
                                // Let the page paint directly
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                CookieManager.getInstance().flush()

                                if (!url.isNullOrEmpty() && url.contains("instagram.com") && currentNumber.isNotBlank()) {
                                    Handler(Looper.getMainLooper()).postDelayed({
                                        view?.evaluateJavascript(fillJs(currentNumber), null)
                                    }, waitTimeMs)
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                Toast.makeText(
                                    this@MainActivity,
                                    "Load error: ${error?.description}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }

                        loadUrl("https://www.instagram.com/accounts/signup/phone")
                        webViewsState = webViewsState + this
                    }
                }
            )
        }
    }

    private fun fillJs(num: String): String {
        val safe = num.replace("'", "\\'")
        return """
            (function() {
              function tryFill() {
                const input = document.querySelector('input[name="tel"]')
                           || document.querySelector('input[type="tel"]')
                           || document.querySelector('input[aria-label="Mobile number"]');
                if (!input) return false;

                const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
                setter.call(input, '$safe');
                input.dispatchEvent(new Event('input', { bubbles: true }));
                input.dispatchEvent(new Event('change', { bubbles: true }));

                const btns = Array.from(document.querySelectorAll('button'));
                const next = btns.find(b => b.textContent.trim().toLowerCase() === 'next');
                if (next) next.click();
                return true;
              }

              if (!tryFill()) {
                let tries = 0;
                const timer = setInterval(() => {
                  tries++;
                  if (tryFill() || tries >= 10) clearInterval(timer);
                }, 1000);
              }
            })();
        """.trimIndent()
    }
}
