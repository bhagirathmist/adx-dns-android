package com.shielddns.adblock.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.shielddns.adblock.R
import com.shielddns.adblock.core.BlockingProfile
import com.shielddns.adblock.core.PrivateDnsState

@Composable
fun BlockingProfile.localizedShortLabel(): String = when (this) {
    BlockingProfile.STREAMING_SAFE -> stringResource(R.string.profile_ott_safe_short)
    BlockingProfile.STRICT -> stringResource(R.string.profile_strict_short)
}

@Composable
fun BlockingProfile.localizedLabel(): String = when (this) {
    BlockingProfile.STREAMING_SAFE -> stringResource(R.string.profile_ott_safe_label)
    BlockingProfile.STRICT -> stringResource(R.string.profile_strict_label)
}

@Composable
fun BlockingProfile.localizedDescription(): String = when (this) {
    BlockingProfile.STREAMING_SAFE -> stringResource(R.string.profile_ott_safe_desc)
    BlockingProfile.STRICT -> stringResource(R.string.profile_strict_desc)
}

fun BlockingProfile.localizedShortLabel(context: Context): String = when (this) {
    BlockingProfile.STREAMING_SAFE -> context.getString(R.string.profile_ott_safe_short)
    BlockingProfile.STRICT -> context.getString(R.string.profile_strict_short)
}

@Composable
fun PrivateDnsState.localizedStatusLabel(): String = when {
    isCustomHostnameActive -> stringResource(R.string.pdns_active_fmt, specifier)
    mode.equals("opportunistic", ignoreCase = true) -> stringResource(R.string.pdns_auto)
    else -> stringResource(R.string.pdns_off)
}
