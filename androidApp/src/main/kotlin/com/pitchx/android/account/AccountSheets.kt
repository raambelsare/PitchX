package com.pitchx.android.account

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pitchx.android.ui.theme.PitchXColors
import com.pitchx.shared.domain.model.scoring.MatchPreset
import com.pitchx.shared.domain.model.social.CricHeroesImportPreview

data class CricHeroesImportCallbacks(
    val onRawChange: (String) -> Unit,
    val onUrlChange: (String) -> Unit,
    val onStepChange: (Int) -> Unit,
    val onOpenBrowser: () -> Unit,
    val onDismissBrowser: () -> Unit,
    val onBrowserExtracted: (String, Boolean) -> Unit,
    val onCheckClipboard: (String?) -> Unit,
    val onApplyClipboard: () -> Unit,
    val onDraftChange: ((StatDraftState) -> StatDraftState) -> Unit,
    val onSelectFormat: (MatchPreset) -> Unit,
    val onParsePreview: () -> Unit,
    val onSaveDirectImport: () -> Unit,
    val onConfirmImport: () -> Unit,
    val onDismiss: () -> Unit
)

fun AccountHubViewModel.cricHeroesCallbacks() = CricHeroesImportCallbacks(
    onRawChange = ::updateImportRawText,
    onUrlChange = ::updateImportUrl,
    onStepChange = ::setImportStep,
    onOpenBrowser = ::openBrowserExtractor,
    onDismissBrowser = ::dismissBrowserExtractor,
    onBrowserExtracted = ::onBrowserTextExtracted,
    onCheckClipboard = ::checkClipboardForStats,
    onApplyClipboard = ::applyClipboardAutoFill,
    onDraftChange = ::updateImportDraft,
    onSelectFormat = ::selectImportFormat,
    onParsePreview = ::parseCricHeroesPreview,
    onSaveDirectImport = ::saveDirectImportedStats,
    onConfirmImport = ::confirmCricHeroesImport,
    onDismiss = ::dismissImportSheet
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CareerStatsUploadSheet(
    draft: StatDraftState,
    onSelectFormat: (MatchPreset) -> Unit,
    onUpdateDraft: ((StatDraftState) -> StatDraftState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PitchXColors.PitchXCardSurface) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Upload Career Stats", color = PitchXColors.PitchXTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            FormatChipBar(draft.format, onSelectFormat)
            StatDraftFieldsGrid(draft, onUpdateDraft)
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save Career Stats", color = Color.Black, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FormatChipBar(selected: MatchPreset, onSelect: (MatchPreset) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(MatchPreset.LEATHER, MatchPreset.TENNIS, MatchPreset.BOX).forEach { fmt ->
            FilterChip(
                selected = selected == fmt,
                onClick = { onSelect(fmt) },
                label = { Text(fmt.displayName) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PitchXColors.PitchXVoltGreen, selectedLabelColor = Color.Black)
            )
        }
    }
}

@Composable
private fun StatDraftFieldsGrid(draft: StatDraftState, onUpdate: ((StatDraftState) -> StatDraftState) -> Unit) {
    StatFieldPair("Matches", draft.matches, { v -> onUpdate { it.copy(matches = v) } }, "Innings", draft.innings, { v -> onUpdate { it.copy(innings = v) } })
    StatFieldPair("Runs Scored", draft.runs, { v -> onUpdate { it.copy(runs = v) } }, "High Score", draft.highScore, { v -> onUpdate { it.copy(highScore = v) } })
    StatFieldPair("50s", draft.fifties, { v -> onUpdate { it.copy(fifties = v) } }, "100s", draft.hundreds, { v -> onUpdate { it.copy(hundreds = v) } })
    StatFieldPair("4s", draft.fours, { v -> onUpdate { it.copy(fours = v) } }, "6s", draft.sixes, { v -> onUpdate { it.copy(sixes = v) } })
    StatFieldPair("Wickets", draft.wickets, { v -> onUpdate { it.copy(wickets = v) } }, "Best Bowling", draft.bestBowling, { v -> onUpdate { it.copy(bestBowling = v) } })
    StatFieldPair("Economy", draft.economy, { v -> onUpdate { it.copy(economy = v) } }, "Catches", draft.catches, { v -> onUpdate { it.copy(catches = v) } })
}

@Composable
private fun StatFieldPair(
    l1: String, v1: String, c1: (String) -> Unit,
    l2: String, v2: String, c2: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = v1, onValueChange = c1, label = { Text(l1, fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = v2, onValueChange = c2, label = { Text(l2, fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CricHeroesImportSheet(
    uiState: AccountHubUiState,
    callbacks: CricHeroesImportCallbacks
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) callbacks.onCheckClipboard(readClipboardText(context))
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { callbacks.onCheckClipboard(readClipboardText(context)) }

    if (uiState.showBrowserExtractor) {
        CricHeroesBrowserDialog(uiState.importProfileUrl, callbacks.onBrowserExtracted, callbacks.onDismissBrowser)
    }
    ModalBottomSheet(onDismissRequest = callbacks.onDismiss, containerColor = PitchXColors.PitchXCardSurface) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Import from CricHeroes", color = PitchXColors.PitchXTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            CricHeroesStepPills(uiState.importStep, callbacks.onStepChange)
            if (uiState.clipboardDetectedText != null) ClipboardAutoFillBanner(callbacks.onApplyClipboard)
            if (uiState.importStep < 3) CricHeroesLinkStep(uiState, callbacks, context) else CricHeroesReviewStep(uiState, callbacks)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CricHeroesStepPills(step: Int, onStepSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(1 to "1. Paste Link", 2 to "2. Extract", 3 to "3. Review").forEach { (num, label) ->
            val active = step == num
            Box(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(if (active) PitchXColors.PitchXVoltGreen else PitchXColors.PitchXCardElevated)
                    .clickable { if (num != 2) onStepSelect(num) }.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, color = if (active) Color.Black else PitchXColors.PitchXTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ClipboardAutoFillBanner(onApply: () -> Unit) {
    Card(
        onClick = onApply,
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardElevated),
        border = BorderStroke(1.dp, PitchXColors.PitchXVoltGreen),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            "Stats detected on clipboard — Tap to Auto-Fill",
            color = PitchXColors.PitchXVoltGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun ColumnScope.CricHeroesLinkStep(uiState: AccountHubUiState, callbacks: CricHeroesImportCallbacks, context: Context) {
    Text("Paste your CricHeroes profile link to auto-extract career stats in-app.", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
    OutlinedTextField(
        value = uiState.importProfileUrl, onValueChange = callbacks.onUrlChange,
        label = { Text("CricHeroes Profile URL") }, placeholder = { Text("https://cricheroes.com/player-profile/...") },
        singleLine = true, modifier = Modifier.fillMaxWidth()
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { readClipboardText(context)?.let(callbacks.onUrlChange) },
            shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp)
        ) { Text("Paste Link", color = PitchXColors.PitchXTextPrimary) }
        Button(
            onClick = callbacks.onOpenBrowser, shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen),
            modifier = Modifier.weight(1f).height(48.dp)
        ) { Text("Open & Extract Stats", color = Color.Black, fontWeight = FontWeight.Bold) }
    }
    uiState.statusMessage?.let { Text(it, color = PitchXColors.PitchXAccentRed, fontSize = 12.sp) }
    TextButton(onClick = { callbacks.onStepChange(3) }, modifier = Modifier.align(Alignment.End)) {
        Text("Or enter / paste JSON & CSV manually →", color = PitchXColors.PitchXTextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun CricHeroesReviewStep(uiState: AccountHubUiState, callbacks: CricHeroesImportCallbacks) {
    FormatChipBar(uiState.importDraft.format, callbacks.onSelectFormat)
    OutlinedTextField(
        value = uiState.importRawText, onValueChange = callbacks.onRawChange,
        label = { Text("Extracted Text / JSON / CSV (optional)") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth()
    )
    if (uiState.importRawText.isNotBlank()) {
        OutlinedButton(onClick = callbacks.onParsePreview, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Text("Re-Parse Text & Detect Milestones", color = PitchXColors.PitchXTextPrimary, fontSize = 12.sp)
        }
    }
    StatDraftFieldsGrid(uiState.importDraft, callbacks.onDraftChange)
    uiState.statusMessage?.let {
        val ok = it.startsWith("Extracted") || it.startsWith("Auto-filled")
        Text(it, color = if (ok) PitchXColors.PitchXVoltGreen else PitchXColors.PitchXAccentRed, fontSize = 12.sp)
    }
    uiState.importPreview?.let { CricHeroesPreviewCard(it, callbacks.onConfirmImport) }
    Button(
        onClick = callbacks.onSaveDirectImport, shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PitchXColors.PitchXVoltGreen),
        modifier = Modifier.fillMaxWidth().height(50.dp)
    ) { Text("Save Imported Stats", color = Color.Black, fontWeight = FontWeight.Bold) }
}

@Composable
private fun CricHeroesPreviewCard(preview: CricHeroesImportPreview, onConfirm: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PitchXColors.PitchXCardElevated),
        border = BorderStroke(1.dp, PitchXColors.PitchXVoltGreen),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("DETECTED STATS & MILESTONES", color = PitchXColors.PitchXVoltGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            preview.records.forEach { r ->
                Text("${r.format?.displayName ?: "All"}: ${r.matches} Mat, ${r.runsScored} Runs, ${r.wicketsTaken} Wkts", color = PitchXColors.PitchXTextPrimary, fontSize = 12.sp)
            }
            if (preview.certificates.isNotEmpty()) {
                Text("${preview.certificates.size} milestone certificate(s) ready", color = PitchXColors.PitchXTextSecondary, fontSize = 11.sp)
            }
            TextButton(onClick = onConfirm, contentPadding = PaddingValues(0.dp)) {
                Text("Confirm Parsed Records Directly", color = PitchXColors.PitchXVoltGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun readClipboardText(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val item = cm.primaryClip?.getItemAt(0) ?: return null
    return item.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
}
