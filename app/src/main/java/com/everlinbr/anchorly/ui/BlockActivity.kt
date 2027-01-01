package com.everlinbr.anchorly.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.everlinbr.anchorly.MainActivity
import com.everlinbr.anchorly.service.BlockReason

class BlockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showBlock(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        showBlock(intent)
    }

    private fun showBlock(blockIntent: Intent) {
        val appName = blockIntent.getStringExtra(EXTRA_APP_NAME) ?: "This app"
        val reasonName = blockIntent.getStringExtra(EXTRA_REASON)
        val reason = BlockReason.values()
            .firstOrNull { it.name == reasonName }
            ?: BlockReason.APP_BLOCKED
        setContent {
            MaterialTheme {
                BlockScreen(
                    appName = appName,
                    explanation = reason.explanation(),
                    onGoHome = {
                        startActivity(
                            Intent(Intent.ACTION_MAIN)
                                .addCategory(Intent.CATEGORY_HOME)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        finish()
                    },
                    onReturnToAnchorly = {
                        startActivity(
                            Intent(this, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        )
                        finish()
                    },
                )
            }
        }
    }

    private fun BlockReason.explanation(): String = when (this) {
        BlockReason.APP_BLOCKED -> "This app is on your focus list."
        BlockReason.DAILY_LIMIT -> "You’ve reached today’s limit for this app."
        BlockReason.YOUTUBE_SHORTS -> "Shorts are paused while you protect your attention."
        BlockReason.INSTAGRAM_REELS -> "Reels are paused while you protect your attention."
    }

    companion object {
        const val EXTRA_APP_NAME = "com.everlinbr.anchorly.extra.APP_NAME"
        const val EXTRA_REASON = "com.everlinbr.anchorly.extra.BLOCK_REASON"
    }
}

@Composable
private fun BlockScreen(
    appName: String,
    explanation: String,
    onGoHome: () -> Unit,
    onReturnToAnchorly: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color(0xFFF6F5EF)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(appName, style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(12.dp))
            Text(explanation, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(28.dp))
            Button(onClick = onGoHome) {
                Text("Close app")
            }
            TextButton(onClick = onReturnToAnchorly) {
                Text("Return to Anchorly")
            }
        }
    }
}
