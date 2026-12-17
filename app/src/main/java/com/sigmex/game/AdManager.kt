package com.sigmex.game

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * v155 ADS - the ONE place to switch ads on.
 *  1. Paste your AdMob ad-unit IDs below (looks like "ca-app-pub-1234567890123456/1234567890").
 *  2. Put your AdMob APP ID in app/src/main/AndroidManifest.xml (meta-data com.google.android.gms.ads.APPLICATION_ID, now Google's sample id).
 * An EMPTY id = that ad type is OFF: the lobby WATCH VIDEO button stays grey, no ad is requested, nothing can crash.
 */
object AdConfig {
    /** rewarded video behind the lobby WATCH VIDEO button */
    const val REWARDED_ID = "ca-app-pub-3388533105115283/3792617642"
    /** v182: rewarded video behind the 2X COINS button on the match result screen (own ad unit) */
    const val REWARDED_2X_ID = "ca-app-pub-3388533105115283/9384438830"
    /** v183: in-match banner shown for a few seconds when the round clock (starts with the aeroplane) reaches 5:00 */
    const val BANNER_5MIN_ID = "ca-app-pub-3388533105115283/4870478759"
    /** v183: in-match banner shown for a few seconds at 10:00 */
    const val BANNER_10MIN_ID = "ca-app-pub-3388533105115283/7464998296"
    /** v183: how long an in-match banner stays on screen (ms) */
    const val MATCH_BANNER_MS = 4000L
    /** banner (320x50) at the bottom-centre of the lobby */
    const val BANNER_ID = "ca-app-pub-3388533105115283/7667128520"
    /** full-screen ad shown when the 30 s pre-match (warm-up) starts */
    const val INTERSTITIAL_ID = ""
    /** diamonds for one finished rewarded video */
    const val REWARD_DIAMONDS = 5
}

/** v155: loads / shows the rewarded video and the full-screen ad (Google Mobile Ads SDK). Every call is safe when ads are off or not loaded. */
object AdManager {
    private const val TAG = "AdManager"
    private val ui = Handler(Looper.getMainLooper())
    private var started = false
    private var rewarded: RewardedAd? = null
    private var interstitial: InterstitialAd? = null
    private var rewardedLoading = false
    private var rewarded2x: RewardedAd? = null
    private var rewarded2xLoading = false
    private var interstitialLoading = false
    private var appCtx: Context? = null
    private var banner: AdView? = null
    private var sdkReady = false
    private var bannerPending = false

    /** called (main thread) whenever the ready-state of an ad changes - the lobby redraws its WATCH VIDEO button */
    var onChanged: (() -> Unit)? = null

    val enabled: Boolean get() = AdConfig.REWARDED_ID.isNotBlank() || AdConfig.REWARDED_2X_ID.isNotBlank() || AdConfig.BANNER_5MIN_ID.isNotBlank() || AdConfig.BANNER_10MIN_ID.isNotBlank() || AdConfig.INTERSTITIAL_ID.isNotBlank() || AdConfig.BANNER_ID.isNotBlank()
    val rewardedReady: Boolean get() = rewarded != null
    /** v182: the 2X COINS ad is loaded */
    val rewarded2xReady: Boolean get() = rewarded2x != null
    val interstitialReady: Boolean get() = interstitial != null

    fun init(ctx: Context) {
        if (started || !enabled) return
        started = true
        appCtx = ctx.applicationContext
        try {
            MobileAds.initialize(ctx.applicationContext) { ui.post { sdkReady = true; loadRewarded(); loadRewarded2x(); loadInterstitial(); if (bannerPending) { bannerPending = false; loadBanner() } } }
        } catch (e: Throwable) { Log.e(TAG, "ads init failed", e); started = false }
    }

    /**
     * v186 AGE: the answer of the age step. BELOW 18 -> every ad request is tagged "under age of consent" and limited to the content rating T (teen);
     * 18 or above -> no limit. Must run BEFORE the first ad request (a new player answers first, [init] is called only after that).
     */
    fun setMinor(minor: Boolean) {
        try {
            val b = MobileAds.getRequestConfiguration().toBuilder()
            if (minor) b.setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE).setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_T)
            else b.setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_FALSE).setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_UNSPECIFIED)
            MobileAds.setRequestConfiguration(b.build())
        } catch (t: Throwable) { Log.e(TAG, "age config failed", t) }
    }

    private fun retry(what: () -> Unit) { ui.postDelayed(what, 30_000L) }

    private fun loadRewarded() {
        val ctx = appCtx ?: return
        if (AdConfig.REWARDED_ID.isBlank() || rewarded != null || rewardedLoading) return
        rewardedLoading = true
        try {
            RewardedAd.load(ctx, AdConfig.REWARDED_ID, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewardedLoading = false; rewarded = ad; onChanged?.invoke() }
                override fun onAdFailedToLoad(e: LoadAdError) { rewardedLoading = false; rewarded = null; Log.w(TAG, "rewarded load failed: " + e.message); retry { loadRewarded() } }
            })
        } catch (t: Throwable) { rewardedLoading = false; Log.e(TAG, "rewarded load crashed", t) }
    }

    private fun loadRewarded2x() {
        val ctx = appCtx ?: return
        if (AdConfig.REWARDED_2X_ID.isBlank() || rewarded2x != null || rewarded2xLoading) return
        rewarded2xLoading = true
        try {
            RewardedAd.load(ctx, AdConfig.REWARDED_2X_ID, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewarded2xLoading = false; rewarded2x = ad; onChanged?.invoke() }
                override fun onAdFailedToLoad(e: LoadAdError) { rewarded2xLoading = false; rewarded2x = null; Log.w(TAG, "rewarded 2x load failed: " + e.message); retry { loadRewarded2x() } }
            })
        } catch (t: Throwable) { rewarded2xLoading = false; Log.e(TAG, "rewarded 2x load crashed", t) }
    }

    private fun loadInterstitial() {
        val ctx = appCtx ?: return
        if (AdConfig.INTERSTITIAL_ID.isBlank() || interstitial != null || interstitialLoading) return
        interstitialLoading = true
        try {
            InterstitialAd.load(ctx, AdConfig.INTERSTITIAL_ID, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitialLoading = false; interstitial = ad }
                override fun onAdFailedToLoad(e: LoadAdError) { interstitialLoading = false; interstitial = null; Log.w(TAG, "interstitial load failed: " + e.message); retry { loadInterstitial() } }
            })
        } catch (t: Throwable) { interstitialLoading = false; Log.e(TAG, "interstitial load crashed", t) }
    }

    private fun loadBanner() {
        try { banner?.loadAd(AdRequest.Builder().build()) } catch (t: Throwable) { Log.e(TAG, "banner load crashed", t) }
    }

    /** v156: banner at the bottom-centre of [host]; it is shown only while [follow] (the lobby) is visible. No BANNER_ID = nothing is added. */
    fun attachBanner(act: Activity, host: FrameLayout, follow: View) {
        if (AdConfig.BANNER_ID.isBlank() || banner != null) return
        try {
            val ad = AdView(act)
            ad.setAdSize(AdSize.BANNER)
            ad.adUnitId = AdConfig.BANNER_ID
            ad.visibility = follow.visibility
            host.addView(ad, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
            follow.viewTreeObserver.addOnGlobalLayoutListener { if (ad.visibility != follow.visibility) ad.visibility = follow.visibility }
            banner = ad
            if (sdkReady) loadBanner() else bannerPending = true
        } catch (t: Throwable) { Log.e(TAG, "banner attach crashed", t); banner = null }
    }

    private var matchBanner: AdView? = null
    private var matchBannerHide: Runnable? = null

    /**
     * v183: a short in-match banner (top-centre, [AdConfig.MATCH_BANNER_MS] ms). stage 1 = 5:00 of the round (BANNER_5MIN_ID), stage 2 = 10:00 (BANNER_10MIN_ID).
     * The ad is requested now and shown the moment it is loaded; if it does not load nothing is shown. Never blocks the game.
     */
    fun showMatchBanner(act: Activity, host: FrameLayout, stage: Int) {
        val id = if (stage == 1) AdConfig.BANNER_5MIN_ID else if (stage == 2) AdConfig.BANNER_10MIN_ID else ""
        if (id.isBlank() || !sdkReady) return
        hideMatchBanner()
        try {
            val ad = AdView(act)
            ad.setAdSize(AdSize.BANNER)
            ad.adUnitId = id
            ad.visibility = View.INVISIBLE
            ad.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    if (matchBanner !== ad) return
                    ad.visibility = View.VISIBLE
                    val r = Runnable { if (matchBanner === ad) hideMatchBanner() }
                    matchBannerHide = r
                    ui.postDelayed(r, AdConfig.MATCH_BANNER_MS)
                }
                override fun onAdFailedToLoad(e: LoadAdError) { Log.w(TAG, "match banner load failed: " + e.message); if (matchBanner === ad) hideMatchBanner() }
            }
            val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            lp.topMargin = (68f * act.resources.displayMetrics.density).toInt()   // v184: below the ALIVE pill + zone timer (they end at ~62 dp)
            host.addView(ad, lp)
            matchBanner = ad
            ad.loadAd(AdRequest.Builder().build())
        } catch (t: Throwable) { Log.e(TAG, "match banner crashed", t); hideMatchBanner() }
    }

    /** v183: removes the in-match banner (timer ran out, match over, back to the lobby) */
    fun hideMatchBanner() {
        matchBannerHide?.let { ui.removeCallbacks(it) }; matchBannerHide = null
        val ad = matchBanner ?: return
        matchBanner = null
        try { (ad.parent as? android.view.ViewGroup)?.removeView(ad); ad.destroy() } catch (t: Throwable) { Log.w(TAG, "match banner remove: " + t.message) }
    }

    fun pauseBanner() { try { banner?.pause() } catch (t: Throwable) { Log.w(TAG, "banner lifecycle: " + t.message) } }
    fun resumeBanner() { try { banner?.resume() } catch (t: Throwable) { Log.w(TAG, "banner lifecycle: " + t.message) } }
    fun destroyBanner() { try { banner?.destroy() } catch (t: Throwable) { Log.w(TAG, "banner lifecycle: " + t.message) }; banner = null }

    /** shows the rewarded video; [onReward] runs only when the player watched it to the end. [onFail] gets a short message to show. */
    fun showRewarded(act: Activity, onReward: () -> Unit, onFail: (String) -> Unit) {
        val ad = rewarded
        if (ad == null) { onFail(if (enabled) "AD IS LOADING - TRY AGAIN IN A MOMENT" else "VIDEO ADS ARE NOT READY YET"); loadRewarded(); return }
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { rewarded = null; onChanged?.invoke(); loadRewarded(); if (earned) onReward() }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { rewarded = null; onChanged?.invoke(); loadRewarded(); onFail("AD COULD NOT BE SHOWN - TRY AGAIN") }
        }
        try {
            ad.show(act) { earned = true }
        } catch (t: Throwable) { Log.e(TAG, "rewarded show crashed", t); rewarded = null; onChanged?.invoke(); loadRewarded(); onFail("AD COULD NOT BE SHOWN - TRY AGAIN") }
    }

    /**
     * v182: 2X COINS ad on the result screen. A full video the player cannot skip: the coins are paid ONLY when the reward was earned
     * (video watched to the end) - [onReward] runs once, at that moment. [onFinished] runs in every case once the ad flow is over (to unlock the button).
     */
    fun showRewarded2x(act: Activity, onReward: () -> Unit, onFail: (String) -> Unit, onFinished: () -> Unit = {}) {
        val ad = rewarded2x
        if (ad == null) { onFail(if (enabled) "AD IS LOADING - TRY AGAIN IN A MOMENT" else "VIDEO ADS ARE NOT READY YET"); loadRewarded2x(); onFinished(); return }
        var paid = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { rewarded2x = null; onChanged?.invoke(); loadRewarded2x(); onFinished() }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { rewarded2x = null; onChanged?.invoke(); loadRewarded2x(); onFail("AD COULD NOT BE SHOWN - TRY AGAIN"); onFinished() }
        }
        try {
            // v184: the coins are saved the very moment the video is watched to the end (reward earned), once - not only after the ad is closed (a kill / crash while the ad is open no longer loses them)
            ad.show(act) { if (!paid) { paid = true; onReward() } }
        } catch (t: Throwable) { Log.e(TAG, "rewarded 2x show crashed", t); rewarded2x = null; onChanged?.invoke(); loadRewarded2x(); onFail("AD COULD NOT BE SHOWN - TRY AGAIN"); onFinished() }
    }

    /** full-screen ad; does nothing when it is not loaded (the game never waits for an ad). [onDone] runs when it is closed. */
    fun showInterstitial(act: Activity, onDone: () -> Unit = {}) {
        val ad = interstitial
        if (ad == null) { loadInterstitial(); return }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { interstitial = null; loadInterstitial(); onDone() }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { interstitial = null; loadInterstitial() }
        }
        try { ad.show(act) } catch (t: Throwable) { Log.e(TAG, "interstitial show crashed", t); interstitial = null; loadInterstitial() }
    }
}
