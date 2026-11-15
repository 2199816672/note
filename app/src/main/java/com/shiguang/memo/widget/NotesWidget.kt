package com.shiguang.memo.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.shiguang.memo.MainActivity
import com.shiguang.memo.MemorandaApp
import kotlinx.coroutines.flow.first

/**
 * 桌面小组件：展示最近几条笔记，点击打开应用。
 */
class NotesWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? MemorandaApp
        val titles = app?.container?.noteRepository?.activeNotes
            ?.first().orEmpty()
            .take(5)
            .map { it.note.title.ifBlank { "无标题" } }

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .background(Color(0xFFFBF7F0))
                    .clickable(actionStartActivity<MainActivity>())
            ) {
                Text(
                    "拾光备忘录",
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium)
                )
                Spacer(GlanceModifier.height(8.dp))
                if (titles.isEmpty()) {
                    Text("还没有记录，点这里写下第一条", style = TextStyle(fontSize = 14.sp))
                } else {
                    titles.forEach {
                        Text(it, style = TextStyle(fontSize = 14.sp), maxLines = 1)
                    }
                }
            }
        }
    }
}
