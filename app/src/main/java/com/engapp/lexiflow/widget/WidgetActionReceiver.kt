package com.engapp.lexiflow.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.engapp.lexiflow.LexiFlowApp
import com.engapp.lexiflow.commute.AudioCommuteService
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Non-exported internal receiver for widget actions and notification delete intents.
 * Prevents external apps from invoking background TTS or mutating widget offset
 * via the exported [LexiFlowWidgetProvider].
 */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        when (action) {
            LexiFlowWidgetProvider.ACTION_WIDGET_NEXT -> {
                val pending = goAsync()
                receiverScope.launch {
                    try {
                        LexiFlowWidgetProvider.handleNextAction(context.applicationContext)
                    } finally {
                        pending.finish()
                    }
                }
            }

            LexiFlowWidgetProvider.ACTION_WIDGET_SPEAK -> {
                val wordId = intent.getLongExtra(LexiFlowWidgetProvider.EXTRA_WORD_ID, -1L)
                val pending = goAsync()
                receiverScope.launch {
                    try {
                        LexiFlowWidgetProvider.handleSpeakAction(context.applicationContext, wordId)
                    } finally {
                        pending.finish()
                    }
                }
            }

            AudioCommuteService.ACTION_STOP -> {
                val app = context.applicationContext as? LexiFlowApp ?: return
                runCatching { app.container.commuteManager.stopSession() }
            }
        }
    }

    companion object {
        private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    }
}
