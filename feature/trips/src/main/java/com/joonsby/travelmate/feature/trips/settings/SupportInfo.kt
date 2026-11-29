package com.joonsby.travelmate.feature.trips.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/** 고객 지원 연락처 (iOS SupportInfo). 약관 주소는 ApiConfig.termsUrl · privacyUrl */
internal object SupportInfo {
    /** 문의 받을 메일 주소. 비어 있으면 설정에서 문의하기를 숨긴다. */
    const val CONTACT_EMAIL = "flamewizkey@naver.com"

    fun appVersion(context: Context): Pair<String, String> = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val build = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toString() else @Suppress("DEPRECATION") info.versionCode.toString()
        (info.versionName ?: "—") to build
    }.getOrDefault("—" to "—")

    fun contactMailUri(context: Context): Uri {
        val version = appVersion(context).first
        val subject = Uri.encode("[여행짜자 문의]")
        val body = Uri.encode("\n\n---\n앱 버전: $version\nAndroid: ${Build.VERSION.RELEASE}")
        return Uri.parse("mailto:$CONTACT_EMAIL?subject=$subject&body=$body")
    }
}

/** 브라우저(또는 메일 앱)로 연다. 열 앱이 없으면 아무것도 하지 않는다. */
internal fun openUrl(context: Context, url: String) {
    openUri(context, Uri.parse(url))
}

internal fun openUri(context: Context, uri: Uri) {
    val action = if (uri.scheme == "mailto") Intent.ACTION_SENDTO else Intent.ACTION_VIEW
    try {
        context.startActivity(Intent(action, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    }
}
