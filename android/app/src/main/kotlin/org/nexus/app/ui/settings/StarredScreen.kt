package org.nexus.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.nexus.app.R
import org.nexus.app.core.ChatsViewModel
import org.nexus.app.core.Starred
import org.nexus.app.ui.Glyph
import org.nexus.app.ui.chats.preview
import org.nexus.app.ui.timeLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredScreen(vm: ChatsViewModel, onOpen: (Starred) -> Unit, onBack: () -> Unit) {
    val chats by vm.chats.collectAsStateWithLifecycle()
    val starred by produceState<List<Starred>?>(null, chats) { value = vm.starred() }
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                { Text("Starred messages") },
                navigationIcon = { IconButton(onBack) { Glyph(R.drawable.ic_back, "Back", tint = MaterialTheme.colorScheme.onSurface) } },
            )
        },
    ) { inner ->
        if (starred?.isEmpty() == true) Text("Hold a message in a chat and choose Star to find it here.", Modifier.padding(inner).padding(24.dp))
        LazyColumn(Modifier.fillMaxSize().padding(inner)) {
            items(starred.orEmpty(), key = { it.message.id }) { item ->
                Row(Modifier.fillMaxWidth().animateItem().clickable { onOpen(item) }.padding(16.dp, 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${if (item.message.mine) "You to " else ""}${item.chatName} · ${timeLabel(item.message.sentAt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(item.message.preview(), maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton({ scope.launch { vm.star(item.message.id, false) } }) { Text("Unstar") }
                }
            }
        }
    }
}
