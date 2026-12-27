package com.sightline.app.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sightline.app.R

/**
 * Deliberately plain (no app theme, no camera, no shared state) so it can still render
 * when the rest of the app is what crashes.
 */
@Composable
fun CrashReportScreen(report: String, onContinue: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090908))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Text(
            stringResource(R.string.ui_sightline_closed_unexpectedly),
            color = Color(0xFFF4F1EA),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.crash_report_hint),
            color = Color(0xFF9C968B),
            fontSize = 13.sp
        )
        Spacer(Modifier.height(12.dp))
        SelectionContainer(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF1A1917))
                .padding(10.dp)
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
        ) {
            Text(
                report,
                color = Color(0xFFF4F1EA),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val amber = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFE8A838),
                contentColor = Color(0xFF090908)
            )
            Button(onClick = { copy(context, report) }, colors = amber, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_copy))
            }
            Button(onClick = { share(context, report) }, colors = amber, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_share))
            }
            OutlinedButton(onClick = onContinue, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_open_app), color = Color(0xFFF4F1EA))
            }
        }
    }
}

private fun copy(context: Context, report: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.ui_sightline_crash_report), report))
    Toast.makeText(context, context.getString(R.string.ui_crash_report_copied), Toast.LENGTH_SHORT).show()
}

private fun share(context: Context, report: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.ui_sightline_crash_report))
        putExtra(Intent.EXTRA_TEXT, report)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.ui_share_crash_report)))
}
