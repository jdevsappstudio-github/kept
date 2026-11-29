package com.jdevsappstudio.kept.feature.readmode

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jdevsappstudio.kept.core.designsystem.Kept
import com.jdevsappstudio.kept.core.designsystem.KeptTheme
import com.jdevsappstudio.kept.core.designsystem.KeptTopBar
import com.jdevsappstudio.kept.core.model.ReadMode
import com.jdevsappstudio.kept.core.presentation.ObserveAsEvents
import com.jdevsappstudio.kept.core.presentation.openUrl
import com.jdevsappstudio.kept.data.ai.DeviceModelState
import com.jdevsappstudio.kept.feature.onboarding.ObStyle
import com.jdevsappstudio.kept.feature.onboarding.PrimaryButton
import com.jdevsappstudio.kept.feature.settings.SettingsCopy
import org.koin.androidx.compose.koinViewModel

@Composable
fun ReadChoiceRoot(
    onBack: () -> Unit,
    onDone: () -> Unit = onBack,
    viewModel: ReadChoiceViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    ObserveAsEvents(viewModel.events) { event -> if (event == ReadChoiceEvent.Done) onDone() }
    ReadChoiceScreen(state) { action ->
        when (action) {
            ReadChoiceAction.OnBack -> onBack()
            ReadChoiceAction.OnPrivacyPolicyClick -> context.openUrl(SettingsCopy.PRIVACY_URL)
            else -> viewModel.onAction(action)
        }
    }
}

/** H76 / H78: all three choices always shown; only an 'On this phone' that can't work here can't be picked. */
@Composable
fun ReadChoiceScreen(state: ReadChoiceState, onAction: (ReadChoiceAction) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
        KeptTopBar("", onBack = { onAction(ReadChoiceAction.OnBack) })
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                ReadChoiceCopy.TITLE, style = ObStyle.title, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val unavailable = state.device == DeviceModelState.UNAVAILABLE
                ChoiceCard(
                    Icons.Outlined.PhoneAndroid, ReadChoiceCopy.PHONE_TITLE, ReadChoiceCopy.phoneBody(state.device),
                    tint = Kept.colors.device, tintBg = Kept.colors.deviceBg, selected = state.selected == ReadMode.PHONE,
                    status = ReadChoiceCopy.phoneStatus(state.device), greyed = unavailable,
                ) { onAction(ReadChoiceAction.OnPick(ReadMode.PHONE)) }
                ChoiceCard(
                    Icons.Outlined.Cloud, ReadChoiceCopy.CLOUD_TITLE, ReadChoiceCopy.cloudBody(state.reads, state.answers),
                    tint = Kept.colors.cloud, tintBg = Kept.colors.cloudBg, selected = state.selected == ReadMode.CLOUD,
                ) { onAction(ReadChoiceAction.OnPick(ReadMode.CLOUD)) }
                ChoiceCard(
                    Icons.Outlined.Edit, ReadChoiceCopy.HAND_TITLE, ReadChoiceCopy.HAND_BODY,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, tintBg = MaterialTheme.colorScheme.surfaceVariant,
                    selected = state.selected == ReadMode.HAND,
                ) { onAction(ReadChoiceAction.OnPick(ReadMode.HAND)) }
            }
            TextButton(onClick = { onAction(ReadChoiceAction.OnDetails) }, contentPadding = PaddingValues(0.dp)) {
                Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("What’s sent?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 6.dp))
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Continue", enabled = state.selected != null) { onAction(ReadChoiceAction.OnContinue) }
            Text(
                ReadChoiceCopy.FOOT, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                onClick = { onAction(ReadChoiceAction.OnPrivacyPolicyClick) },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text("Privacy policy", style = MaterialTheme.typography.titleSmall, textDecoration = TextDecoration.Underline) }
        }
    }
    when (state.dialog) {
        ChoiceDialog.DETAILS -> AlertDialog(
            onDismissRequest = { onAction(ReadChoiceAction.OnDismissDialog) },
            title = { Text(ReadChoiceCopy.DETAILS_TITLE) },
            text = { Text(ReadChoiceCopy.DETAILS) },
            confirmButton = { TextButton(onClick = { onAction(ReadChoiceAction.OnDismissDialog) }) { Text("Got it") } },
        )
        ChoiceDialog.UNAVAILABLE -> AlertDialog(
            onDismissRequest = { onAction(ReadChoiceAction.OnDismissDialog) },
            title = { Text(ReadChoiceCopy.UNAVAILABLE_TITLE) },
            text = { Text(ReadChoiceCopy.UNAVAILABLE_BODY) },
            confirmButton = {
                TextButton(onClick = { onAction(ReadChoiceAction.OnDialogChoose(ReadMode.CLOUD)) }) {
                    Text(ReadChoiceCopy.UNAVAILABLE_CLOUD)
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(ReadChoiceAction.OnDialogChoose(ReadMode.HAND)) }) {
                    Text(ReadChoiceCopy.UNAVAILABLE_HAND)
                }
            },
        )
        ChoiceDialog.NONE -> Unit
    }
}

/** [greyed] stays tappable: the tap explains why it can't be picked. */
@Composable
private fun ChoiceCard(
    icon: ImageVector,
    title: String,
    body: String,
    tint: Color,
    tintBg: Color,
    selected: Boolean,
    status: String? = null,
    greyed: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(shape)
            .background(if (selected) scheme.primary.copy(alpha = 0.10f) else scheme.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .alpha(if (greyed) 0.5f else 1f)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(tintBg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = ObStyle.promiseRow, color = scheme.onSurface)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            if (status != null) Text(status, style = MaterialTheme.typography.labelMedium, color = tint)
        }
        if (greyed) {
            Icon(Icons.Outlined.Info, contentDescription = "Why not?", tint = scheme.onSurfaceVariant)
        } else {
            RadioButton(selected = selected, onClick = null)
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ReadChoiceUnsupportedPreview() {
    KeptTheme(dark = false) { ReadChoiceScreen(ReadChoiceState(device = DeviceModelState.UNAVAILABLE)) {} }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ReadChoiceSupportedPreview() {
    KeptTheme(dark = false) { ReadChoiceScreen(ReadChoiceState(device = DeviceModelState.AVAILABLE)) {} }
}
