package com.jdevsappstudio.kept.feature.readmode

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jdevsappstudio.kept.core.designsystem.ButtonShape
import org.koin.androidx.compose.koinViewModel

/** H79: shown over whatever screen is open. Nothing switches without a tap; dismissing it is 'Not now'. */
@Composable
fun PhoneTroubleHost(viewModel: PhoneTroubleViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.show) return
    AlertDialog(
        onDismissRequest = viewModel::notNow,
        title = { Text(ReadChoiceCopy.TROUBLE_TITLE) },
        text = { Text(ReadChoiceCopy.troubleBody(state.reads)) },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val wide = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                Button(onClick = viewModel::switchToCloud, shape = ButtonShape, modifier = wide) {
                    Text(ReadChoiceCopy.TROUBLE_SWITCH)
                }
                OutlinedButton(onClick = viewModel::tryAgain, shape = ButtonShape, modifier = wide) {
                    Text(ReadChoiceCopy.TROUBLE_RETRY)
                }
                TextButton(onClick = viewModel::notNow, modifier = wide) { Text(ReadChoiceCopy.TROUBLE_LATER) }
            }
        },
    )
}
