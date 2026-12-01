package com.pitchx.android.account

import android.annotation.SuppressLint
import android.content.Context
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.engine.CricHeroesImportParser
import org.json.JSONTokener

@Composable
fun CricHeroesBrowserDialog(
    url: String,
    onStatsExtracted: (rawText: String, closeAfter: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CricHeroesBrowserBody(url, onStatsExtracted, onDismiss)
    }
}

@Composable
private fun CricHeroesBrowserBody(
    url: String,
    onStatsExtracted: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var progress by remember { mutableIntStateOf(0) }
    var detectedText by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(PitchXColors.PitchXOledBlack)) {
        BrowserTopBar(
            statsReady = detectedText != null,
            onCopyAndReturn = { triggerExtract(webViewRef, detectedText, onStatsExtracted) },
            onDismiss = onDismiss
        )
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                color = PitchXColors.PitchXVoltGreen,
                trackColor = PitchXColors.PitchXCardSurface,
                modifier = Modifier.fillMaxWidth().height(3.dp)
            )
        }
        CricHeroesWebViewBox(
            url = url,
            onProgress = { progress = it },
            onAutoDetect = { raw -> if (CricHeroesImportParser.parse(raw, null, "preview", 0L).isSuccess) detectedText = raw },
            onWebViewReady = { webViewRef = it },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun triggerExtract(webView: WebView?, cachedText: String?, onExtracted: (String, Boolean) -> Unit) {
    if (webView != null) {
        extractPageInnerText(webView) { raw -> onExtracted(raw.ifBlank { cachedText.orEmpty() }, true) }
    } else {
        onExtracted(cachedText.orEmpty(), true)
    }
}

@Composable
private fun BrowserTopBar(
    statsReady: Boolean,
    onCopyAndReturn: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(PitchXColors.PitchXCardSurface).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextButton(onClick = onDismiss) { Text("Close", color = PitchXColors.PitchXTextSecondary) }
        Column(modifier = Modifier.weight(1f)) {
            Text("CricHeroes Profile", color = PitchXColors.PitchXTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                if (statsReady) "Stats detected on page" else "Navigate to Career Stats tab",
                color = if (statsReady) PitchXColors.PitchXVoltGreen else PitchXColors.PitchXTextSecondary,
                fontSize = 11.sp
            )
        }
        Button(
            onClick = onCopyAndReturn,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) { Text("Copy Stats & Return", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun CricHeroesWebViewBox(
    url: String,
    onProgress: (Int) -> Unit,
    onAutoDetect: (String) -> Unit,
    onWebViewReady: (WebView) -> Unit,
    modifier: Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            createConfiguredWebView(ctx, onProgress, onAutoDetect).also {
                onWebViewReady(it)
                it.loadUrl(url)
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    onProgress: (Int) -> Unit,
    onAutoDetect: (String) -> Unit
): WebView = WebView(context).apply {
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) = onProgress(newProgress)
    }
    webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView?, url: String?) {
            view?.let { extractPageInnerText(it, onAutoDetect) }
        }
    }
}

private fun extractPageInnerText(webView: WebView, onResult: (String) -> Unit) {
    webView.evaluateJavascript("document.body ? document.body.innerText : ''") { jsEncoded ->
        val decoded = runCatching {
            if (jsEncoded.isNullOrBlank() || jsEncoded == "null") ""
            else JSONTokener(jsEncoded).nextValue() as? String ?: ""
        }.getOrDefault("")
        onResult(decoded)
    }
}
