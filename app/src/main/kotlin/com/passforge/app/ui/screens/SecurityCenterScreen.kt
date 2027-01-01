package com.passforge.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.passforge.app.data.VaultAuthState
import com.passforge.app.ui.theme.DangerRed
import com.passforge.app.ui.theme.GlassCard
import com.passforge.app.ui.theme.InkdayTickDial
import com.passforge.app.ui.theme.LocalBottomDockPadding
import com.passforge.app.ui.theme.OdometerCounter
import com.passforge.app.ui.theme.SuccessGreen
import com.passforge.app.ui.theme.WarningAmber
import com.passforge.app.ui.theme.glassTopAppBarColors
import com.passforge.core.domain.ItemContent
import com.passforge.core.domain.VaultItem
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCenterScreen(
    unlocked: VaultAuthState.Unlocked,
    breachCounts: Map<String, Int>,
    onRunBreachCheck: suspend () -> Result<Int>,
    onOpenItem: (String) -> Unit
) {
    val report = unlocked.securityReport
    val scope = rememberCoroutineScope()
    var checkingBreaches by remember { mutableStateOf(false) }
    var breachMessage by remember { mutableStateOf<String?>(null) }

    val compromisedItems = remember(unlocked.items, breachCounts) {
        unlocked.items.filter { !it.isTrashed && (breachCounts[it.id] ?: 0) > 0 }
    }
    val totalLogins = remember(unlocked.items) {
        unlocked.items.count { !it.isTrashed && it.content is ItemContent.Login }
    }
    val totalIssues = report.insecureCount + report.reusedGroups.size + compromisedItems.size
    val healthScore = remember(totalLogins, totalIssues) {
        if (totalLogins == 0) 100 else (100 - (totalIssues * 100 / (totalLogins + totalIssues))).coerceIn(0, 100)
    }
    val dialColor = when {
        healthScore >= 85 -> SuccessGreen
        healthScore >= 60 -> WarningAmber
        else -> DangerRed
    }

    val bottomDockPadding = LocalBottomDockPadding.current

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                title = { Text("Security", fontWeight = FontWeight.SemiBold) },
                colors = glassTopAppBarColors()
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = pad.calculateTopPadding(), bottom = bottomDockPadding)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                accentColor = if (totalIssues == 0) SuccessGreen else null
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    InkdayTickDial(
                        progress = healthScore / 100f,
                        activeColor = dialColor,
                        modifier = Modifier.size(156.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            OdometerCounter(
                                value = healthScore,
                                suffix = "%",
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (totalIssues == 0) "Healthy" else "Health Score",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        InkdayKpiMini("Weak", report.vulnerableItems.size + report.weakItems.size, if (report.insecureCount > 0) DangerRed else MaterialTheme.colorScheme.onSurface)
                        InkdayKpiMini("Reused", report.reusedGroups.size, if (report.reusedGroups.isNotEmpty()) WarningAmber else MaterialTheme.colorScheme.onSurface)
                        InkdayKpiMini("No 2FA", report.missing2faItems.size, MaterialTheme.colorScheme.onSurface)
                        InkdayKpiMini("Watch", report.watchtowerCount, MaterialTheme.colorScheme.onSurface)
                    }

                    Button(
                        enabled = !checkingBreaches,
                        onClick = {
                            checkingBreaches = true
                            breachMessage = null
                            scope.launch {
                                val res = onRunBreachCheck()
                                checkingBreaches = false
                                breachMessage = res.fold(
                                    onSuccess = { count -> "Breach check complete: $count compromised login(s) found." },
                                    onFailure = { err -> "Breach check failed: ${err.message}" }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (checkingBreaches) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.padding(end = 8.dp))
                            Text("Check for Breached Passwords")
                        }
                    }
                    breachMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }

            if (compromisedItems.isNotEmpty()) {
                SecuritySectionCard(
                    title = "Compromised Passwords (${compromisedItems.size})",
                    accent = DangerRed,
                    items = compromisedItems,
                    subtitleProvider = { item -> "Exposed ${breachCounts[item.id]} times in known breaches" },
                    onOpenItem = onOpenItem
                )
            }

            SecuritySectionCard(
                title = "Vulnerable & Weak Passwords (${report.insecureCount})",
                accent = if (report.insecureCount > 0) DangerRed else SuccessGreen,
                items = report.vulnerableItems + report.weakItems,
                subtitleProvider = { item ->
                    if (item in report.vulnerableItems) "Vulnerable password — change immediately" else "Weak entropy — strengthen password"
                },
                onOpenItem = onOpenItem
            )

            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = if (report.reusedGroups.isNotEmpty()) WarningAmber else SuccessGreen) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Warning, null, tint = if (report.reusedGroups.isNotEmpty()) WarningAmber else SuccessGreen)
                        Text("Reused Passwords (${report.reusedGroups.size} groups)", fontWeight = FontWeight.Bold)
                    }
                    if (report.reusedGroups.isEmpty()) {
                        Text("No reused passwords detected.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        report.reusedGroups.forEachIndexed { idx, group ->
                            Text("Group ${idx + 1} (${group.size} logins sharing a password)", style = MaterialTheme.typography.labelMedium, color = WarningAmber)
                            group.forEach { item ->
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    headlineContent = { Text(item.title) },
                                    supportingContent = { Text(itemSubtitle(item)) },
                                    modifier = Modifier.clickable { onOpenItem(item.id) }
                                )
                            }
                        }
                    }
                }
            }

            SecuritySectionCard(
                title = "Missing 2FA (${report.missing2faItems.size})",
                accent = if (report.missing2faItems.isNotEmpty()) WarningAmber else SuccessGreen,
                items = report.missing2faItems,
                subtitleProvider = { "No TOTP or Passkey configured" },
                onOpenItem = onOpenItem
            )

            SecuritySectionCard(
                title = "Expiring & Expired Cards (${report.expiringCards.size})",
                accent = if (report.expiringCards.isNotEmpty()) DangerRed else SuccessGreen,
                items = report.expiringCards,
                subtitleProvider = { item ->
                    val card = item.content as? ItemContent.CreditCard
                    "Card expires ${card?.expirationDate.orEmpty()}"
                },
                onOpenItem = onOpenItem
            )

            SecuritySectionCard(
                title = "Upcoming Dates & Tokens (${report.expiringDates.size})",
                accent = if (report.expiringDates.isNotEmpty()) WarningAmber else SuccessGreen,
                items = report.expiringDates,
                subtitleProvider = { "Scheduled date within 30 days or overdue" },
                onOpenItem = onOpenItem
            )

            SecuritySectionCard(
                title = "Stale Passwords > 180d (${report.stalePasswords.size})",
                accent = if (report.stalePasswords.isNotEmpty()) WarningAmber else SuccessGreen,
                items = report.stalePasswords,
                subtitleProvider = { item ->
                    val days = ((System.currentTimeMillis() - item.updatedAt) / 86_400_000L).coerceAtLeast(1)
                    "Unchanged for $days day(s)"
                },
                onOpenItem = onOpenItem
            )

            if (report.excludedItems.isNotEmpty()) {
                SecuritySectionCard(
                    title = "Excluded from Checks (${report.excludedItems.size})",
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    items = report.excludedItems,
                    subtitleProvider = { it.exclusions.joinToString(", ") { e -> e.name } },
                    onOpenItem = onOpenItem
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SecuritySectionCard(
    title: String,
    accent: Color,
    items: List<VaultItem>,
    subtitleProvider: (VaultItem) -> String,
    onOpenItem: (String) -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = accent) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.PhonelinkLock, null, tint = accent)
                Text(title, fontWeight = FontWeight.Bold)
            }
            if (items.isEmpty()) {
                Text("All clear!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                items.forEach { item ->
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = { Icon(Icons.Default.Key, null, tint = accent) },
                        headlineContent = { Text(item.title) },
                        supportingContent = { Text(subtitleProvider(item)) },
                        modifier = Modifier.clickable { onOpenItem(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun InkdayKpiMini(
    label: String,
    count: Int,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OdometerCounter(
            value = count,
            style = MaterialTheme.typography.titleLarge,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
