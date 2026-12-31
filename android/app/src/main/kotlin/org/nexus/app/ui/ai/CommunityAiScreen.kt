package org.nexus.app.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.nexus.app.core.CommunityAiViewModel
import org.nexus.app.core.DeviceProfile
import org.nexus.app.core.DeviceTier
import org.nexus.app.core.Repo
import org.nexus.app.ui.Composer
import org.nexus.app.ui.DeviceBadge
import org.nexus.app.ui.Notice
import org.nexus.app.ui.ScreenTitle
import org.nexus.app.ui.Section

private val Repo.label get() = if (this == Repo.Private) "Private DB" else "Shared Verified DB"

@Composable
fun CommunityAiScreen(vm: CommunityAiViewModel, device: DeviceProfile) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Same rule as `allow_local_llm` in Rust.
    val available = !device.paused && device.tier != DeviceTier.Low
    val list = rememberLazyListState()
    LaunchedEffect(state.answers.size) { if (state.answers.isNotEmpty()) list.animateScrollToItem(state.answers.lastIndex) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                ScreenTitle("Community AI")
                DeviceBadge(device)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Repo.entries.forEachIndexed { i, repo ->
                    SegmentedButton(
                        selected = state.repo == repo,
                        onClick = { vm.choose(repo) },
                        shape = SegmentedButtonDefaults.itemShape(i, Repo.entries.size),
                    ) { Text(repo.label, maxLines = 1) }
                }
            }
            Text(
                if (state.repo == Repo.Private) "Searches your own messages. Nothing leaves this phone."
                else "Searches community documents with a verified author signature.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (device.paused) {
                Notice("Paused to save battery", "Community AI resumes at 15% battery. Your messages keep sending.")
            } else if (!available) {
                Notice("Not available on this phone", "The local model needs at least 6 GB of memory.")
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(16.dp, 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.answers) { answer ->
                Section(answer.question) {
                    Text(answer.text)
                    Text(
                        "${answer.repo.label}: ${answer.sources.joinToString()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (state.thinking) LinearProgressIndicator(Modifier.fillMaxWidth())
        Composer(if (available) "Ask a question" else "Unavailable right now", vm::ask, enabled = available && !state.thinking)
    }
}
