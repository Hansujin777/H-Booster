package com.hansujin.hbooster.ui.dashboard

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hansujin.hbooster.R
import com.hansujin.hbooster.domain.SHIZUKU_GUIDE_URL
import com.hansujin.hbooster.domain.SHIZUKU_PACKAGE
import com.hansujin.hbooster.domain.ShizukuStatus

@Composable
fun ShizukuCard(status: ShizukuStatus, onRequestPermission: () -> Unit) {
    val context = LocalContext.current
    val (label, color) = when (status) {
        ShizukuStatus.NotInstalled -> R.string.shizuku_not_installed to MaterialTheme.colorScheme.error
        ShizukuStatus.NotRunning -> R.string.shizuku_not_running to Color(0xFFFFD54F)
        is ShizukuStatus.NoPermission -> R.string.shizuku_no_permission to Color(0xFFFFD54F)
        is ShizukuStatus.Ready -> R.string.shizuku_ready to Color(0xFF81C784)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.card_shizuku), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.shizuku_status),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, color = color)
            }

            val hint = when (status) {
                ShizukuStatus.NotInstalled -> stringResource(R.string.shizuku_not_installed_hint)
                ShizukuStatus.NotRunning -> stringResource(R.string.shizuku_not_running_hint)
                is ShizukuStatus.NoPermission -> stringResource(
                    if (status.permanentlyDenied) R.string.shizuku_denied_hint else R.string.shizuku_no_permission_hint,
                )
                is ShizukuStatus.Ready -> stringResource(
                    R.string.shizuku_ready_detail,
                    stringResource(
                        when (status.uid) {
                            2000 -> R.string.shizuku_uid_shell
                            0 -> R.string.shizuku_uid_root
                            else -> R.string.shizuku_uid_other
                        },
                    ),
                    status.uid,
                    status.serverVersion,
                )
            }
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            when (status) {
                ShizukuStatus.NotInstalled -> GuideButton(context)
                ShizukuStatus.NotRunning -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { openShizuku(context) }) { Text(stringResource(R.string.shizuku_open_app)) }
                    GuideButton(context)
                }
                is ShizukuStatus.NoPermission -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (status.permanentlyDenied) {
                        Button(onClick = { openShizuku(context) }) { Text(stringResource(R.string.shizuku_open_app)) }
                    } else {
                        Button(onClick = onRequestPermission) { Text(stringResource(R.string.shizuku_request_permission)) }
                    }
                }
                is ShizukuStatus.Ready -> Unit
            }
        }
    }
}

@Composable
private fun GuideButton(context: Context) {
    TextButton(onClick = { openUrl(context, SHIZUKU_GUIDE_URL) }) { Text(stringResource(R.string.shizuku_guide)) }
}

private fun openShizuku(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
    if (intent != null) context.startActivity(intent) else openUrl(context, SHIZUKU_GUIDE_URL)
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        Log.w("HBooster", "No browser to open $url")
    }
}
