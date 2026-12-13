package com.adearn.app

import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

class MainActivity : AppCompatActivity() {

    private val siteUrl = "https://raj86556.github.io/adearn/"
    private val rewardedAdUnitId = "ca-app-pub-3940256099942544/5224354917"

    private lateinit var webView: WebView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var progressBar: ProgressBar
    private var rewardedAd: RewardedAd? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        MobileAds.initialize(this)

        webView = findViewById(R.id.webView)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        progressBar = findViewById(R.id.progressBar)

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.databaseEnabled = true
        webView.settings.setSupportZoom(false)

        // Make the WebView look like a normal Chrome browser so Google
        // allows sign-in inside it (Google blocks logins when it detects
        // an embedded "WebView" user agent).
        val normalChromeUA =
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        webView.settings.userAgentString = normalChromeUA

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.addJavascriptInterface(AdBridge(), "AndroidAds")

        webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                // Let everything, including Google login, load inside
                // this same WebView (no separate Custom Tab anymore).
                return false
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                swipeRefresh.isRefreshing = false
                progressBar.visibility = ProgressBar.GONE
                webView.evaluateJavascript(
                    "window.hasNativeAds = true;", null
                )
            }
        }

        webView.webChromeClient = object : android.webkit.WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progressBar.visibility = ProgressBar.VISIBLE
                progressBar.progress = newProgress
                if (newProgress >= 100) progressBar.visibility = ProgressBar.GONE
            }
        }

        swipeRefresh.setOnRefreshListener { webView.reload() }

        if (savedInstanceState == null) {
            webView.loadUrl(siteUrl)
        }

        loadRewardedAd()
    }

    private fun loadRewardedAd() {
        RewardedAd.load(
            this,
            rewardedAdUnitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.e("AdEarn", "Rewarded ad failed to load: ${error.message}")
                    rewardedAd = null
                }
            }
        )
    }

    inner class AdBridge {
        @JavascriptInterface
        fun showRewardedAd() {
            runOnUiThread {
                val ad = rewardedAd
                if (ad == null) {
                    Toast.makeText(
                        this@MainActivity,
                        "Ad abhi ready nahi hai, thodi der me try karein",
                        Toast.LENGTH_SHORT
                    ).show()
                    notifyWeb(false)
                    loadRewardedAd()
                    return@runOnUiThread
                }

                var userEarnedReward = false

                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        rewardedAd = null
                        notifyWeb(userEarnedReward)
                        loadRewardedAd()
                    }

                    override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                        rewardedAd = null
                        notifyWeb(false)
                        loadRewardedAd()
                    }
                }

                ad.show(this@MainActivity) { _ ->
                    userEarnedReward = true
                }
            }
        }

        private fun notifyWeb(success: Boolean) {
            runOnUiThread {
                webView.evaluateJavascript(
                    "if (window.onAdReward) { window.onAdReward($success); }",
                    null
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
