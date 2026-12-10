package com.hansujin.hbooster.ui.onboarding

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hansujin.hbooster.HBoosterApp
import com.hansujin.hbooster.R
import com.hansujin.hbooster.ui.dashboard.ShizukuCard
import com.hansujin.hbooster.util.hasDndAccess
import com.hansujin.hbooster.util.hasNotificationPermission
import com.hansujin.hbooster.util.hasUsageAccess
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 3
private val OK_COLOR = Color(0xFF81C784)
private val WARN_COLOR = Color(0xFFFFD54F)

/** First-run guide (also reachable from the dashboard): what the app does, Shizuku, permissions. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState(pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == PAGE_COUNT - 1

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (page) {
                        0 -> AboutPage()
                        1 -> ShizukuPage()
                        else -> PermissionsPage()
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Kept in the layout on the last page so the dots do not shift.
                TextButton(onClick = onDone, enabled = !last, modifier = Modifier.alpha(if (last) 0f else 1f)) {
                    Text(stringResource(R.string.onb_skip))
                }
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    repeat(PAGE_COUNT) { i ->
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (i == pager.currentPage) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                        )
                    }
                }
                Button(onClick = {
                    if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }) { Text(stringResource(if (last) R.string.onb_start else R.string.onb_next)) }
            }
        }
    }
}

@Composable
private fun Title(@StringRes text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.headlineSmall)

@Composable
private fun Body(text: String, color: Color = Color.Unspecified) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)

@Composable
private fun Bullet(@StringRes text: Int) = Body("•  " + stringResource(text))

@Composable
private fun AboutPage() {
    Title(R.string.onb_about_title)
    Body(stringResource(R.string.onb_about_intro))
    Bullet(R.string.onb_about_resolution)
    Bullet(R.string.onb_about_focus)
    Bullet(R.string.onb_about_forcestop)
    Bullet(R.string.onb_about_data)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.onb_about_not_title), style = MaterialTheme.typography.titleSmall)
            Body(stringResource(R.string.onb_about_not_text))
        }
    }
    Body(stringResource(R.string.onb_about_safety), WARN_COLOR)
}

@Composable
private fun ShizukuPage() {
    val c = (LocalContext.current.applicationContext as HBoosterApp).container
    val status by c.shizukuManager.status.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        c.shizukuManager.refresh()
        onPauseOrDispose { }
    }
    Title(R.string.onb_shizuku_title)
    Body(stringResource(R.string.onb_shizuku_intro))
    Bullet(R.string.onb_shizuku_step1)
    Bullet(R.string.onb_shizuku_step2)
    Bullet(R.string.onb_shizuku_step3)
    Bullet(R.string.onb_shizuku_step4)
    Body(stringResource(R.string.onb_shizuku_reboot), WARN_COLOR)
    ShizukuCard(status, c.shizukuManager::requestPermission)
}

@Composable
private fun PermissionsPage() {
    val context = LocalContext.current
    var usage by remember { mutableStateOf(hasUsageAccess(context)) }
    var notif by remember { mutableStateOf(hasNotificationPermission(context)) }
    var dnd by remember { mutableStateOf(hasDndAccess(context)) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notif = hasNotificationPermission(context)
    }
    LifecycleResumeEffect(Unit) {
        usage = hasUsageAccess(context)
        notif = hasNotificationPermission(context)
        dnd = hasDndAccess(context)
        onPauseOrDispose { }
    }
    Title(R.string.onb_perm_title)
    Body(stringResource(R.string.onb_perm_intro))
    PermissionItem(R.string.perm_usage, R.string.perm_usage_desc, usage) {
        openSettings(context, Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }
    PermissionItem(R.string.perm_notifications, R.string.perm_notifications_desc, notif) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    PermissionItem(R.string.perm_dnd, R.string.onb_perm_dnd_desc, dnd) {
        openSettings(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    }
    Body(stringResource(R.string.onb_perm_later))
}

@Composable
private fun PermissionItem(@StringRes label: Int, @StringRes desc: Int, granted: Boolean, onGrant: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(if (granted) R.string.granted else R.string.not_granted),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (granted) OK_COLOR else WARN_COLOR,
                    )
                }
                if (!granted) OutlinedButton(onClick = onGrant) { Text(stringResource(R.string.allow)) }
            }
            Text(
                stringResource(desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun openSettings(context: Context, action: String) {
    try {
        context.startActivity(Intent(action, Uri.parse("package:${context.packageName}")))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(action))
    }
}
