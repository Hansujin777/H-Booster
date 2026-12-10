package com.hansujin.hbooster.boost

import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import com.hansujin.hbooster.AppContainer
import com.hansujin.hbooster.R
import com.hansujin.hbooster.domain.ForceStopResult
import com.hansujin.hbooster.domain.PUBG_FLASH_PACKAGE
import com.hansujin.hbooster.domain.ShizukuStatus
import com.hansujin.hbooster.domain.scaled
import com.hansujin.hbooster.resolution.GameWatcherService
import com.hansujin.hbooster.util.hasUsageAccess
import kotlinx.coroutines.flow.first

/** How long the watcher keeps the lowered state while the game is still starting. */
private const val LAUNCH_GRACE_MS = 15_000L

sealed interface BoostOutcome {
    data class Started(val forceStop: ForceStopResult?, val resolutionApplied: Boolean, val focusOn: Boolean) : BoostOutcome
    data class Blocked(@StringRes val reason: Int) : BoostOutcome
}

object BoostAndPlay {
    /** Force-stop selected -> DND -> resolution -> auto mode on -> open PUBG Flash. */
    suspend fun run(context: Context, c: AppContainer): BoostOutcome {
        val launch = context.packageManager.getLaunchIntentForPackage(PUBG_FLASH_PACKAGE)
            ?: return BoostOutcome.Blocked(R.string.bp_need_game)
        if (c.shizukuManager.status.value !is ShizukuStatus.Ready) return BoostOutcome.Blocked(R.string.bp_need_shizuku)
        if (!hasUsageAccess(context)) return BoostOutcome.Blocked(R.string.bp_need_usage)
        val focusOn = c.settings.focusMode.first()
        if (focusOn && !c.focusController.hasAccess()) return BoostOutcome.Blocked(R.string.bp_need_dnd)

        c.eventLog.add("BOOST & PLAY mulai")

        // Only apps that are both checked and still in the recent list (what the user can see).
        val selected = c.settings.boostSelected.first()
        val targets = c.recentAppsRepository.recentApps().map { it.packageName }.filter { it in selected }
        val forceStop = if (targets.isNotEmpty()) c.appKiller.forceStop(targets) else null

        if (focusOn) c.focusController.enable()

        // Set before applying, so a running watcher does not restore while the game starts.
        GameWatcherService.graceUntilMs = System.currentTimeMillis() + LAUNCH_GRACE_MS
        val percent = c.settings.presetPercent.first()
        val defaults = c.settings.defaults.first()
        val applied = percent < 100 && defaults != null && c.resolutionController.apply(defaults.scaled(percent))

        c.settings.setAutoMode(true)
        GameWatcherService.start(context)

        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        c.eventLog.add("BOOST & PLAY membuka $PUBG_FLASH_PACKAGE (resolusi=${if (applied) "$percent%" else "tidak diubah"}, DND=$focusOn)")
        return BoostOutcome.Started(forceStop, applied, focusOn)
    }
}
