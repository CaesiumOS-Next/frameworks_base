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

package com.android.systemui.qs.panels.ui.compose.infinitegrid

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.android.systemui.res.R

private val RingActiveColor = Color(0xFF2196F3)
private val VibrateActiveColor = Color(0xFFFF5722)
private val SilentActiveColor = Color(0xFF1C1C1E)
private val ThumbSize = 48.dp

/**
 * ColorOS 17-style 3-way Ringer Mode Switcher rendered inside a movable 2x1 QS tile.
 *
 * Supports tapping any of the 3 zones (Ring / Vibrate / Silent), horizontal drag scrubbing
 * between modes, long-press to open Sound settings, and live updates via
 * [AudioManager.INTERNAL_RINGER_MODE_CHANGED_ACTION].
 */
@Composable
fun RingerModeTileContent(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val audioManager =
        remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var ringerMode by remember { mutableIntStateOf(audioManager.ringerModeInternal) }

    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    if (intent.action == AudioManager.INTERNAL_RINGER_MODE_CHANGED_ACTION) {
                        ringerMode = audioManager.ringerModeInternal
                    }
                }
            }
        context.registerReceiver(
            receiver,
            IntentFilter(AudioManager.INTERNAL_RINGER_MODE_CHANGED_ACTION),
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    fun setModeFromIndex(index: Int) {
        val targetMode =
            when (index.coerceIn(0, 2)) {
                0 -> AudioManager.RINGER_MODE_NORMAL
                1 -> AudioManager.RINGER_MODE_VIBRATE
                else -> AudioManager.RINGER_MODE_SILENT
            }
        if (ringerMode != targetMode) {
            ringerMode = targetMode
            audioManager.ringerModeInternal = targetMode
        }
    }

    val activeIndex =
        when (ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> 0
            AudioManager.RINGER_MODE_VIBRATE -> 1
            else -> 2
        }

    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f)
    val inactiveIconColor = MaterialTheme.colorScheme.onSurface

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .height(CommonTileDefaults.TileHeight)
                .clip(CircleShape)
                .background(containerColor)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { offset ->
                            val segmentWidth = size.width / 3f
                            val tappedIndex = (offset.x / segmentWidth).toInt().coerceIn(0, 2)
                            setModeFromIndex(tappedIndex)
                        },
                        onLongPress = {
                            context.startActivity(
                                Intent(Settings.ACTION_SOUND_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val segmentWidth = size.width / 3f
                        val draggedIndex =
                            (change.position.x / segmentWidth).toInt().coerceIn(0, 2)
                        setModeFromIndex(draggedIndex)
                    }
                },
        contentAlignment = Alignment.CenterStart,
    ) {
        val segmentWidth = maxWidth / 3f
        val thumbOffsetX by
            animateDpAsState(
                targetValue = (segmentWidth * activeIndex) + (segmentWidth - ThumbSize) / 2f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 450f),
                label = "RingerThumbOffset",
            )

        // Sliding white circular thumb
        Box(
            modifier =
                Modifier.offset(x = thumbOffsetX)
                    .size(ThumbSize)
                    .clip(CircleShape)
                    .background(Color.White)
        )

        // 3 equal icon segments: Ring | Vibrate | Silent
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            RingerModeIcon(
                iconRes = R.drawable.ic_volume_ringer,
                contentDescription = "Ring",
                isActive = activeIndex == 0,
                activeColor = RingActiveColor,
                inactiveColor = inactiveIconColor,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            RingerModeIcon(
                iconRes = R.drawable.ic_volume_ringer_vibrate,
                contentDescription = "Vibrate",
                isActive = activeIndex == 1,
                activeColor = VibrateActiveColor,
                inactiveColor = inactiveIconColor,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            RingerModeIcon(
                iconRes = R.drawable.ic_volume_ringer_mute,
                contentDescription = "Silent",
                isActive = activeIndex == 2,
                activeColor = SilentActiveColor,
                inactiveColor = inactiveIconColor,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun RingerModeIcon(
    iconRes: Int,
    contentDescription: String,
    isActive: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
) {
    val tint by
        animateColorAsState(
            targetValue = if (isActive) activeColor else inactiveColor,
            label = "RingerIconTint",
        )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}
