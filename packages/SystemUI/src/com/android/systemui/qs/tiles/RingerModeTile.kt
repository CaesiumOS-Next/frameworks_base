/*
 * Copyright (C) 2026 jpb and CaesiumOS developers
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.qs.tiles

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import com.android.internal.logging.MetricsLogger
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.systemui.animation.Expandable
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.plugins.qs.QSTile
import com.android.systemui.plugins.statusbar.StatusBarStateController
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.QsEventLogger
import com.android.systemui.qs.logging.QSLogger
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.res.R
import javax.inject.Inject

/**
 * A 2x1 Quick Settings tile for switching between Ring, Vibrate, and Silent ringer modes.
 *
 * In the Compose QS grid ([com.android.systemui.qs.panels.ui.compose.infinitegrid.Tile]),
 * when rendered as a large (2x1) tile, this spec renders the custom 3-way ColorOS-style
 * segmented switcher via `RingerModeTileContent`.
 */
class RingerModeTile
@Inject
constructor(
    host: QSHost,
    uiEventLogger: QsEventLogger,
    @Background backgroundLooper: Looper,
    @Main mainHandler: Handler,
    falsingManager: FalsingManager,
    metricsLogger: MetricsLogger,
    statusBarStateController: StatusBarStateController,
    activityStarter: ActivityStarter,
    qsLogger: QSLogger,
    private val broadcastDispatcher: BroadcastDispatcher,
) :
    QSTileImpl<QSTile.State>(
        host,
        uiEventLogger,
        backgroundLooper,
        mainHandler,
        falsingManager,
        metricsLogger,
        statusBarStateController,
        activityStarter,
        qsLogger,
    ) {

    private val audioManager: AudioManager =
        mContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == AudioManager.INTERNAL_RINGER_MODE_CHANGED_ACTION) {
                    refreshState()
                }
            }
        }

    override fun newTileState(): QSTile.State = QSTile.State()

    override fun handleSetListening(listening: Boolean) {
        super.handleSetListening(listening)
        if (listening) {
            broadcastDispatcher.registerReceiver(
                receiver,
                IntentFilter(AudioManager.INTERNAL_RINGER_MODE_CHANGED_ACTION),
            )
        } else {
            broadcastDispatcher.unregisterReceiver(receiver)
        }
    }

    override fun handleClick(expandable: Expandable?) {
        // Fallback cycle behavior when rendered as a standard 1x1 icon-only tile.
        val nextMode =
            when (audioManager.ringerModeInternal) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_NORMAL
            }
        audioManager.ringerModeInternal = nextMode
        refreshState()
    }

    override fun getLongClickIntent(): Intent = Intent(Settings.ACTION_SOUND_SETTINGS)

    override fun getTileLabel(): CharSequence =
        mContext.getString(R.string.quick_settings_ringer_mode_label)

    override fun getMetricsCategory(): Int = MetricsEvent.QS_PANEL

    override fun handleUpdateState(state: QSTile.State, arg: Any?) {
        val mode = audioManager.ringerModeInternal
        state.label = tileLabel
        when (mode) {
            AudioManager.RINGER_MODE_NORMAL -> {
                state.state = Tile.STATE_ACTIVE
                state.secondaryLabel = "Ring"
                state.icon = maybeLoadResourceIcon(R.drawable.ic_volume_ringer)
            }
            AudioManager.RINGER_MODE_VIBRATE -> {
                state.state = Tile.STATE_ACTIVE
                state.secondaryLabel = "Vibrate"
                state.icon = maybeLoadResourceIcon(R.drawable.ic_volume_ringer_vibrate)
            }
            AudioManager.RINGER_MODE_SILENT -> {
                state.state = Tile.STATE_INACTIVE
                state.secondaryLabel = "Silent"
                state.icon = maybeLoadResourceIcon(R.drawable.ic_volume_ringer_mute)
            }
        }
        state.contentDescription = "${state.label}, ${state.secondaryLabel}"
    }

    companion object {
        const val TILE_SPEC = "ringer_mode"
    }
}
