package com.shiguang.memo.reminder

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shiguang.memo.MainActivity
import com.shiguang.memo.ui.theme.Brand
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.MemorandaTheme

/**
 * 闹钟式提醒的响铃页。由高优先级通知的 fullScreenIntent 拉起，
 * 锁屏也能显示；用户不选铃声时用系统默认闹钟音。
 */
class AlarmRingingActivity : ComponentActivity() {

    private var ringtone: Ringtone? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val noteId = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_ID) ?: ""
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "拾光提醒"
        val content = intent.getStringExtra(ReminderScheduler.EXTRA_CONTENT).orEmpty()
        val ringtoneUri = intent.getStringExtra(EXTRA_RINGTONE)

        ringtone = resolveRingtone(ringtoneUri)
        ringtone?.play()

        setContent {
            MemorandaTheme {
                AlarmScreen(
                    title = title,
                    content = content,
                    onSnooze = {
                        ReminderScheduler.snooze(this, Intent(intent))
                        dismiss(noteId)
                    },
                    onOpen = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(MainActivity.EXTRA_OPEN_NOTE, noteId)
                            }
                        )
                        dismiss(noteId)
                    },
                    onStop = { dismiss(noteId) }
                )
            }
        }
    }

    private fun dismiss(noteId: String) {
        stopSound()
        getSystemService(NotificationManager::class.java).cancel(noteId.hashCode())
        finish()
    }

    private fun stopSound() {
        ringtone?.let { runCatching { it.stop() } }
        ringtone = null
    }

    private fun resolveRingtone(raw: String?): Ringtone? {
        val uri: Uri? = if (raw.isNullOrBlank()) {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } else {
            runCatching { Uri.parse(raw) }.getOrNull()
        }
        val result = uri?.let {
            runCatching { RingtoneManager.getRingtone(this, it) }.getOrNull()
        } ?: runCatching {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?.let { RingtoneManager.getRingtone(this, it) }
        }.getOrNull()
        result?.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        return result
    }

    override fun onDestroy() {
        stopSound()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_RINGTONE = "ringtoneUri"
    }
}

@Composable
private fun AlarmScreen(
    title: String,
    content: String,
    onSnooze: () -> Unit,
    onOpen: () -> Unit,
    onStop: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Brand.HeroStart, Brand.HeroEnd)))
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Alarm, null, tint = Color.White, modifier = Modifier.size(42.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text("该做的事到时间啦", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            if (content.isNotBlank()) {
                Text(
                    content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onStop,
                shape = CardShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Brand.HeroStart
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Close, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("停止响铃")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onSnooze,
                    shape = CardShape,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Schedule, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("10 分钟后")
                }
                TextButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
                    Text("打开笔记", color = Color.White)
                }
            }
        }
    }
}
