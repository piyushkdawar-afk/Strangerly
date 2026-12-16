package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ModerationAction
import com.example.model.SafetyReport
import com.example.model.UserAccount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    onlineCount: Int,
    activeRoomsCount: Int,
    reports: List<SafetyReport>,
    users: List<UserAccount>,
    actions: List<ModerationAction>,
    onAppear: () -> Unit,
    onResolveReport: (SafetyReport, status: String, suspendUser: Boolean, reason: String) -> Unit,
    onToggleSuspend: (targetUid: String, suspend: Boolean, reason: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { onAppear() }
    var tabIdx by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Moderation Console") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatCell("Online", onlineCount.toString())
                    StatCell("Active Chats", activeRoomsCount.toString())
                    StatCell("Open Reports", reports.count { it.status == "open" }.toString())
                    StatCell("Suspended", users.count { it.suspended }.toString())
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Privacy rule enforced: Private chat transcripts are inaccessible to admins.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            TabRow(selectedTabIndex = tabIdx) {
                Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("Reports") })
                Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("Accounts") })
                Tab(selected = tabIdx == 2, onClick = { tabIdx = 2 }, text = { Text("Audit Log") })
            }

            Spacer(Modifier.height(10.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                when (tabIdx) {
                    0 -> {
                        items(reports, key = { it.id }) { rep ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${rep.category} • ${rep.reportedName}", fontWeight = FontWeight.Bold)
                                        Text(rep.status.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (rep.details.isNotBlank()) {
                                        Text("Details: ${rep.details}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        "Evidence snippet: ${rep.evidenceSnippet}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (rep.status == "open") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onResolveReport(rep, "dismissed", false, "Dismissed by moderator") }
                                            ) {
                                                Text("Dismiss")
                                            }
                                            Button(
                                                onClick = { onResolveReport(rep, "action_taken", true, "Suspended for ${rep.category}") },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                            ) {
                                                Icon(Icons.Rounded.Gavel, contentDescription = null)
                                                Spacer(Modifier.width(6.dp))
                                                Text("Suspend User")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        items(users, key = { it.userId }) { u ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(u.anonymousName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Strikes: ${u.strikes} • ${if (u.suspended) "SUSPENDED" else "Active"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (u.suspended) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onToggleSuspend(
                                                u.userId,
                                                !u.suspended,
                                                if (u.suspended) "Manual unban" else "Manual suspension"
                                            )
                                        }
                                    ) {
                                        Text(if (u.suspended) "Unban" else "Suspend")
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        items(actions, key = { it.id }) { act ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(act.actionType.uppercase(), style = MaterialTheme.typography.labelLarge)
                                        Text(act.reason, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
