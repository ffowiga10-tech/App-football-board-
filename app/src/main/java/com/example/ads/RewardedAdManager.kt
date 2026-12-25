package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AdLoadState {
    IDLE,
    LOADING,
    READY,
    UNAVAILABLE
}

/**
 * Manages Google AdMob Rewarded Video Ads safely using BuildConfig.ADMOB_REWARDED_AD_UNIT_ID
 * (defaults to Google's official test ad unit ID for safe development testing).
 * Only grants a reward inside the SDK's OnUserEarnedRewardListener callback.
 */
class RewardedAdManager(private val appContext: Context) {

    private val adUnitId: String = BuildConfig.ADMOB_REWARDED_AD_UNIT_ID
    private var rewardedAd: RewardedAd? = null
    private var isInitialized = false

    private val _state = MutableStateFlow(AdLoadState.IDLE)
    val state: StateFlow<AdLoadState> = _state.asStateFlow()

    val isUsingTestAds: Boolean
        get() = adUnitId.contains("3940256099942544")

    fun initializeAndPreload() {
        if (isInitialized) {
            if (rewardedAd == null && _state.value != AdLoadState.LOADING) {
                loadRewardedAd()
            }
            return
        }
        isInitialized = true
        runCatching {
            MobileAds.initialize(appContext) {
                loadRewardedAd()
            }
        }.onFailure { err ->
            Log.w("RewardedAd", "MobileAds init failed: ${err.message}")
            _state.value = AdLoadState.UNAVAILABLE
        }
    }

    fun loadRewardedAd() {
        if (_state.value == AdLoadState.LOADING || rewardedAd != null) return
        _state.value = AdLoadState.LOADING

        runCatching {
            val request = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                adUnitId,
                request,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        _state.value = AdLoadState.READY
                        Log.d("RewardedAd", "Rewarded ad loaded (test=$isUsingTestAds)")
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        _state.value = AdLoadState.UNAVAILABLE
                        Log.w("RewardedAd", "Failed to load rewarded ad: ${error.message}")
                    }
                }
            )
        }.onFailure { err ->
            rewardedAd = null
            _state.value = AdLoadState.UNAVAILABLE
            Log.w("RewardedAd", "Exception loading rewarded ad: ${err.message}")
        }
    }

    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onDismissedWithoutReward: () -> Unit = {},
        onUnavailable: (String) -> Unit = {}
    ) {
        val ad = rewardedAd
        if (ad == null) {
            onUnavailable("Rewarded ad is still loading. Try again in a moment.")
            loadRewardedAd()
            return
        }

        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _state.value = AdLoadState.IDLE
                loadRewardedAd()
                if (!earned) {
                    onDismissedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                _state.value = AdLoadState.UNAVAILABLE
                loadRewardedAd()
                onUnavailable("Ad could not be displayed: ${adError.message}")
            }
        }

        ad.show(activity) { _ ->
            earned = true
            onRewardEarned()
        }
    }
}
