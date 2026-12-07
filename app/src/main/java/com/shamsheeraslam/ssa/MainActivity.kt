package com.shamsheeraslam.ssa

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private var pending: PermissionRequest? = null
    private var chooser: ValueCallback<Array<Uri>>? = null
    private var errorShown = false

    private val home = "https://mumuhammadshamsherali123-arch.github.io/ssa-chat/"
    private val allowed = setOf(
        "mumuhammadshamsherali123-arch.github.io",
        "ssa-chat-api.onrender.com",
        "sf-noor-meet-api.onrender.com",
        "8x8.vc"
    )

    private fun hostOk(h: String?): Boolean {
        if (h == null) return false
        return allowed.any { h == it || h.endsWith(".$it") }
    }

    private fun has(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private val pick = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val cb = chooser
        chooser = null
        cb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        web = WebView(this)
        setContentView(web)

        val s = web.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.javaScriptCanOpenWindowsAutomatically = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.userAgentString = s.userAgentString.replace("; wv", "")
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread {
                    if (!hostOk(request.origin?.host)) { request.deny(); return@runOnUiThread }
                    if (grantable(request).size == request.resources.size) {
                        request.grant(grantable(request))
                    } else {
                        pending = request
                        ActivityCompat.requestPermissions(
                            this@MainActivity,
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                            77
                        )
                    }
                }
            }

            override fun onShowFileChooser(
                v: WebView?, cb: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                chooser?.onReceiveValue(null)
                chooser = cb
                return try {
                    pick.launch(params.createIntent())
                    true
                } catch (e: Exception) {
                    chooser = null
                    false
                }
            }
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (hostOk(u.host)) return false
                try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (e: Exception) { }
                return true
            }

            override fun onPageFinished(view: WebView?, url: String?) { errorShown = false }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame && !errorShown) {
                    errorShown = true
                    AlertDialog.Builder(this@MainActivity)
                        .setMessage("انٹرنیٹ نہیں مل رہا۔ کنکشن دیکھ کر دوبارہ کوشش کریں۔")
                        .setPositiveButton("دوبارہ کوشش") { _, _ -> errorShown = false; web.loadUrl(home) }
                        .setNegativeButton("بند کریں") { _, _ -> finish() }
                        .setCancelable(false).show()
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript("(window.ssaInRoom&&window.ssaInRoom())===true") { inRoom ->
                    if (inRoom == "true") {
                        AlertDialog.Builder(this@MainActivity)
                            .setMessage("کال ختم کریں؟")
                            .setPositiveButton("جی ہاں") { _, _ -> web.evaluateJavascript("window.ssaLeave()", null) }
                            .setNegativeButton("نہیں", null).show()
                    } else {
                        web.evaluateJavascript("(window.ssaBack?window.ssaBack():false)===true") { handled ->
                            if (handled != "true") finish()
                        }
                    }
                }
            }
        })

        val need = listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).filter { !has(it) }
        if (need.isNotEmpty()) ActivityCompat.requestPermissions(this, need.toTypedArray(), 76)

        web.loadUrl(home)
    }

    private fun grantable(r: PermissionRequest): Array<String> = r.resources.filter {
        when (it) {
            PermissionRequest.RESOURCE_VIDEO_CAPTURE -> has(Manifest.permission.CAMERA)
            PermissionRequest.RESOURCE_AUDIO_CAPTURE -> has(Manifest.permission.RECORD_AUDIO)
            else -> false
        }
    }.toTypedArray()

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        val p = pending ?: return
        pending = null
        val g = grantable(p)
        if (g.isNotEmpty()) p.grant(g) else p.deny()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
