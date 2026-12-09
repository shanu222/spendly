package com.rtl.spendly.ads

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.rtl.spendly.ui.components.Panel
import com.rtl.spendly.ui.theme.extra

/** A native ad styled as one of the app's cards. Shows nothing until an ad has loaded. */
@Composable
fun NativeAdCard(unitId: String, modifier: Modifier = Modifier) {
    if (!Ads.ready || !com.rtl.spendly.ui.components.LocalApp.current.adsEnabled) return
    val context = LocalContext.current
    var ad by remember(unitId) { mutableStateOf<NativeAd?>(null) }
    DisposableEffect(unitId) {
        var alive = true
        var loaded: NativeAd? = null
        val loader = AdLoader.Builder(context, unitId)
            .forNativeAd { n -> if (alive) { loaded = n; ad = n } else n.destroy() }
            .withNativeAdOptions(NativeAdOptions.Builder().setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT).build())
            .withAdListener(object : AdListener() { override fun onAdFailedToLoad(error: LoadAdError) { ad = null } })
            .build()
        loader.loadAd(AdRequest.Builder().build())
        onDispose { alive = false; loaded?.destroy() }
    }
    val current = ad ?: return
    val colors = AdColors(
        text = MaterialTheme.colorScheme.onSurface.toArgb(),
        sub = extra.ink3.toArgb(),
        button = MaterialTheme.colorScheme.primary.toArgb(),
        onButton = MaterialTheme.colorScheme.onPrimary.toArgb(),
        badge = extra.warnSoft.toArgb(),
        onBadge = extra.warn.toArgb(),
    )
    Panel(modifier, padding = androidx.compose.ui.unit.Dp(0f)) {
        AndroidView(
            factory = { buildNativeView(it, colors) },
            update = { bind(it, current) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** An adaptive banner the width of the screen. */
@Composable
fun BannerAd(unitId: String, modifier: Modifier = Modifier) {
    if (!Ads.ready || !com.rtl.spendly.ui.components.LocalApp.current.adsEnabled) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth.value.toInt()
        AndroidView(
            factory = { ctx ->
                AdView(ctx).apply {
                    adUnitId = unitId
                    setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, width))
                    loadAd(AdRequest.Builder().build())
                }
            },
            onRelease = { it.destroy() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private data class AdColors(val text: Int, val sub: Int, val button: Int, val onButton: Int, val badge: Int, val onBadge: Int)

private fun Context.dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

private fun buildNativeView(ctx: Context, c: AdColors): NativeAdView {
    val root = NativeAdView(ctx)
    val col = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(ctx.dp(16f), ctx.dp(14f), ctx.dp(16f), ctx.dp(16f))
    }
    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val icon = ImageView(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(ctx.dp(40f), ctx.dp(40f)).apply { marginEnd = ctx.dp(12f) }
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        background = GradientDrawable().apply { cornerRadius = ctx.dp(10f).toFloat() }
    }
    val texts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) }
    val headline = TextView(ctx).apply {
        setTextColor(c.text); setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f); typeface = Typeface.DEFAULT_BOLD
        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }
    val line2 = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val badge = TextView(ctx).apply {
        text = "Ad"; setTextColor(c.onBadge); setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f); typeface = Typeface.DEFAULT_BOLD
        setPadding(ctx.dp(6f), ctx.dp(1f), ctx.dp(6f), ctx.dp(1f))
        background = GradientDrawable().apply { cornerRadius = ctx.dp(6f).toFloat(); setColor(c.badge) }
    }
    val advertiser = TextView(ctx).apply {
        setTextColor(c.sub); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        setPadding(ctx.dp(8f), 0, 0, 0)
    }
    line2.addView(badge); line2.addView(advertiser)
    texts.addView(headline); texts.addView(line2)
    top.addView(icon); top.addView(texts)
    val body = TextView(ctx).apply {
        setTextColor(c.sub); setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f); maxLines = 2; ellipsize = TextUtils.TruncateAt.END
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = ctx.dp(10f) }
    }
    val media = MediaView(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ctx.dp(150f)).apply { topMargin = ctx.dp(12f) }
        setImageScaleType(ImageView.ScaleType.CENTER_CROP)
        clipToOutline = true
        background = GradientDrawable().apply { cornerRadius = ctx.dp(14f).toFloat() }
    }
    val cta = Button(ctx).apply {
        isAllCaps = false; setTextColor(c.onButton); typeface = Typeface.DEFAULT_BOLD
        backgroundTintList = ColorStateList.valueOf(c.button)
        background = GradientDrawable().apply { cornerRadius = ctx.dp(14f).toFloat(); setColor(c.button) }
        stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ctx.dp(46f)).apply { topMargin = ctx.dp(12f) }
    }
    col.addView(top); col.addView(body); col.addView(media); col.addView(cta)
    root.addView(col)
    root.iconView = icon; root.headlineView = headline; root.advertiserView = advertiser
    root.bodyView = body; root.mediaView = media; root.callToActionView = cta
    return root
}

private fun bind(v: NativeAdView, ad: NativeAd) {
    (v.headlineView as TextView).text = ad.headline
    (v.advertiserView as TextView).text = ad.advertiser ?: ad.store ?: ""
    (v.bodyView as TextView).apply { text = ad.body; visibility = if (ad.body.isNullOrBlank()) android.view.View.GONE else android.view.View.VISIBLE }
    (v.iconView as ImageView).apply { setImageDrawable(ad.icon?.drawable); visibility = if (ad.icon == null) android.view.View.GONE else android.view.View.VISIBLE }
    v.mediaView?.apply { mediaContent = ad.mediaContent; visibility = if (ad.mediaContent == null) android.view.View.GONE else android.view.View.VISIBLE }
    (v.callToActionView as Button).apply { text = ad.callToAction ?: "Learn more"; visibility = if (ad.callToAction == null) android.view.View.GONE else android.view.View.VISIBLE }
    v.setNativeAd(ad)
}
