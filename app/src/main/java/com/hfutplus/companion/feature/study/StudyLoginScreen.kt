package com.hfutplus.companion.feature.study

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.hfutplus.companion.data.study.ChaoxingCookieJar
import com.hfutplus.companion.data.study.StudyCookie
import kotlinx.coroutines.delay

/**
 * 登录页运行在 App 内置 WebView 中，由用户自己完成手机号/扫码登录。
 * App 不读取输入框、不保存密码，只在用户点击“读取数据”时收割 Cookie 并交回
 * ViewModel 用课程接口验证；未登录或网络失败会留在本页并显示错误。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun StudyLoginScreen(
    cookieJar: ChaoxingCookieJar,
    isLoggingIn: Boolean,
    loginError: String?,
    onCancel: () -> Unit,
    onComplete: (List<StudyCookie>) -> Unit,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loginDetected by remember { mutableStateOf(false) }
    var pageLoading by remember { mutableStateOf(true) }

    BackHandler {
        val view = webViewRef
        if (view != null && view.canGoBack()) {
            view.goBack()
        } else {
            onCancel()
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val cookies = cookieJar.harvest()
            if (cookieJar.looksLoggedIn(cookies)) {
                loginDetected = true
                break
            }
            delay(900)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.Rounded.Close, contentDescription = "取消登录")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("学习通登录", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "在网页中由你本人完成登录，然后点“读取数据”；App 不保存密码。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (loginDetected) {
                    Text(
                        "已检测到登录",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        if (pageLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { context ->
                WebView(context).apply {
                    webViewRef = this
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.saveFormData = false
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(
                            view: WebView?,
                            url: String?,
                            favicon: android.graphics.Bitmap?,
                        ) {
                            super.onPageStarted(view, url, favicon)
                            pageLoading = true
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            pageLoading = false
                        }
                    }
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    loadUrl(ChaoxingCookieJar.LOGIN_URL)
                }
            },
        )
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                if (loginError != null) {
                    Text(
                        loginError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                } else {
                    Text(
                        if (loginDetected) {
                            "登录状态已检测到，点“读取数据”验证会话并加载作业、通知与课件。"
                        } else {
                            "等待登录状态检测；如已登录，也可以直接点“读取数据”。"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onCancel) { Text("取消") }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { onComplete(cookieJar.harvest()) },
                        enabled = !isLoggingIn,
                    ) {
                        if (isLoggingIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("正在校验…")
                        } else {
                            Text("读取数据")
                        }
                    }
                }
            }
        }
    }
}
