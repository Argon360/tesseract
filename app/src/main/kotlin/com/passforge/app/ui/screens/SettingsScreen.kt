package com.passforge.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.view.autofill.AutofillManager
import com.passforge.app.BuildConfig
import com.passforge.app.clipboard.ClipboardHelper
import com.passforge.app.data.AppLockMode
import com.passforge.app.data.AppPreferences
import com.passforge.app.data.PassForgeSettings
import com.passforge.app.data.ThemeMode
import com.passforge.app.data.VaultAuthState
import com.passforge.app.data.VaultRepository
import com.passforge.app.security.KeystoreHelper
import com.passforge.app.ui.theme.DangerRed
import com.passforge.app.ui.theme.GlassBanner
import com.passforge.app.ui.theme.GlassCard
import com.passforge.app.ui.theme.GlassIconOrb
import com.passforge.app.ui.theme.InkdayTickDial
import com.passforge.app.ui.theme.LocalDynamicColorActive
import com.passforge.app.ui.theme.LocalBottomDockPadding
import com.passforge.app.ui.theme.SuccessGreen
import com.passforge.app.ui.theme.glassTextFieldColors
import com.passforge.app.ui.theme.glassTopAppBarColors
import com.passforge.app.update.AppUpdateRelease
import com.passforge.app.update.AppUpdater
import com.passforge.core.alias.AliasRelayProvider
import com.passforge.core.transfer.ExportFormat
import com.passforge.core.transfer.ImportExportEngine
import com.passforge.core.transfer.ImportFormat
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private enum class SettingsSection(val title: String) {
    Hub("Settings"),
    Security("Security & App Lock"),
    Autofill("Autofill & Clipboard"),
    GitSync("Private Git Encrypted Sync"),
    ImportExport("Import & Export Backups"),
    Appearance("Appearance"),
    AliasRelay("Email Alias Relay"),
    AppUpdates("App Updates");

    fun titleFor(simpleMode: Boolean): String = if (!simpleMode) title else when (this) {
        Hub -> "Settings"
        Security -> "Lock & Fingerprint"
        Autofill -> "Auto-fill on Apps & Websites"
        GitSync -> "Cloud Backup (Git)"
        ImportExport -> "Save & Restore Backups"
        Appearance -> "Look & Feel"
        AliasRelay -> "Private Forwarding Emails"
        AppUpdates -> "App Updates"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: PassForgeSettings,
    unlocked: VaultAuthState.Unlocked,
    prefs: AppPreferences,
    repo: VaultRepository,
    onShowMessage: (String) -> Unit = {},
    onDismissMessage: () -> Unit = {},
    initialSection: String? = null,
    onInitialSectionConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sectionName by rememberSaveable { mutableStateOf(SettingsSection.Hub.name) }
    LaunchedEffect(initialSection) {
        if (!initialSection.isNullOrBlank()) {
            val valid = runCatching { SettingsSection.valueOf(initialSection) }.getOrNull()
            if (valid != null) sectionName = valid.name
            onInitialSectionConsumed()
        }
    }
    val currentSection = remember(sectionName) {
        runCatching { SettingsSection.valueOf(sectionName) }.getOrDefault(SettingsSection.Hub)
    }

    LaunchedEffect(sectionName) {
        onDismissMessage()
    }

    BackHandler(enabled = currentSection != SettingsSection.Hub) {
        sectionName = SettingsSection.Hub.name
    }

    var gitUrl by remember(settings.gitRemoteUrl) { mutableStateOf(settings.gitRemoteUrl) }
    var gitBranch by remember(settings.gitBranch) { mutableStateOf(settings.gitBranch) }
    var gitUser by remember(settings.gitUsername) { mutableStateOf(settings.gitUsername) }
    var gitToken by remember { mutableStateOf("") }
    var syncing by remember { mutableStateOf(false) }

    var transferStatus by rememberSaveable { mutableStateOf<String?>(null) }
    var transferIsError by rememberSaveable { mutableStateOf(false) }

    fun publishStatus(message: String, isTransfer: Boolean = false, isError: Boolean = false) {
        if (isTransfer) {
            transferStatus = message
            transferIsError = isError
        }
        onShowMessage(message)
    }

    val syncConflicts by repo.syncConflicts.collectAsState()

    var aliasDomain by remember(settings.aliasDefaultDomain) { mutableStateOf(settings.aliasDefaultDomain) }
    var relayProvider by remember(settings.aliasRelayProvider) { mutableStateOf(settings.aliasRelayProvider) }
    var relayBaseUrl by remember(settings.aliasRelayBaseUrl) { mutableStateOf(settings.aliasRelayBaseUrl) }
    var relayZoneOrDomain by remember(settings.aliasRelayZoneOrDomain) { mutableStateOf(settings.aliasRelayZoneOrDomain) }
    var relayForwardTo by remember(settings.aliasRelayForwardTo) { mutableStateOf(settings.aliasRelayForwardTo) }
    var relayToken by remember { mutableStateOf("") }
    var testingRelay by remember { mutableStateOf(false) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showExtraPwDialog by remember { mutableStateOf(false) }
    var showChangeMasterDialog by remember { mutableStateOf(false) }
    var showExportEncDialog by rememberSaveable { mutableStateOf(false) }
    var showPasteImportDialog by rememberSaveable { mutableStateOf(false) }
    var pendingImportUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingExportFormatName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingExportPassword by rememberSaveable { mutableStateOf<String?>(null) }
    var transferBusy by remember { mutableStateOf(false) }

    val primaryVaultId = unlocked.vaults.firstOrNull { it.isPrimary }?.id ?: unlocked.vaults.firstOrNull()?.id.orEmpty()

    fun handleExportUri(uri: Uri?) {
        val formatName = pendingExportFormatName
        val password = pendingExportPassword
        pendingExportFormatName = null
        pendingExportPassword = null
        if (uri == null || formatName == null) return
        val format = runCatching { ExportFormat.valueOf(formatName) }.getOrNull() ?: return
        transferBusy = true
        scope.launch {
            repo.exportToUri(uri, format, password)
                .onSuccess {
                    prefs.setHasLocalBackup(true)
                    publishStatus(it, isTransfer = true, isError = false)
                }
                .onFailure { publishStatus("Export failed: ${it.message}", isTransfer = true, isError = true) }
            transferBusy = false
        }
    }

    val createJsonDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        handleExportUri(uri)
    }

    val createCsvDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        handleExportUri(uri)
    }

    val importAnyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (primaryVaultId.isEmpty()) {
            publishStatus("Import failed: no primary vault available.", isTransfer = true, isError = true)
            return@rememberLauncherForActivityResult
        }
        transferBusy = true
        scope.launch {
            repo.inspectImportUri(uri)
                .onSuccess { format ->
                    if (format == ImportFormat.PassForgeEncrypted) {
                        transferBusy = false
                        pendingImportUriString = uri.toString()
                    } else {
                        repo.importFromUri(uri, primaryVaultId)
                            .onSuccess { publishStatus(it, isTransfer = true, isError = false) }
                            .onFailure { publishStatus("Import failed: ${it.message}", isTransfer = true, isError = true) }
                        transferBusy = false
                    }
                }
                .onFailure { err ->
                    transferBusy = false
                    publishStatus("Import failed: ${err.message}", isTransfer = true, isError = true)
                }
        }
    }

    fun launchExport(format: ExportFormat, password: String? = null) {
        pendingExportFormatName = format.name
        pendingExportPassword = password
        repo.suppressNextAutoLock()
        runCatching {
            when (format) {
                ExportFormat.Csv -> createCsvDocLauncher.launch(format.defaultFileName)
                ExportFormat.PassForgeJson, ExportFormat.PassForgeEncrypted ->
                    createJsonDocLauncher.launch(format.defaultFileName)
            }
        }.onFailure {
            pendingExportFormatName = null
            pendingExportPassword = null
            publishStatus("Could not open file saver: ${it.message}", isTransfer = true, isError = true)
        }
    }

    val bottomDockPadding = LocalBottomDockPadding.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.6"
        }.getOrDefault("1.0.6")
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (currentSection != SettingsSection.Hub) {
                        IconButton(onClick = { sectionName = SettingsSection.Hub.name }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                title = { Text(currentSection.titleFor(settings.simpleMode), fontWeight = FontWeight.SemiBold) },
                colors = glassTopAppBarColors()
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = pad.calculateTopPadding(), bottom = bottomDockPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedContent(
                targetState = currentSection,
                transitionSpec = {
                    val forward = targetState != SettingsSection.Hub && initialState == SettingsSection.Hub
                    (slideInHorizontally(tween(240)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(200)))
                        .togetherWith(slideOutHorizontally(tween(200)) { if (forward) -it / 5 else it / 5 } + fadeOut(tween(150)))
                },
                label = "settingsSectionTransition"
            ) { activeSection ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (activeSection) {
                SettingsSection.Hub -> {
                    val isSimple = settings.simpleMode
                    val autofillMgr = remember { context.getSystemService(AutofillManager::class.java) }
                    val lifecycleOwner = LocalLifecycleOwner.current
                    var autofillOn by remember {
                        mutableStateOf(autofillMgr?.hasEnabledAutofillServices() == true)
                    }
                    DisposableEffect(lifecycleOwner, autofillMgr) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                autofillOn = autofillMgr?.hasEnabledAutofillServices() == true
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    var showAdvancedHub by rememberSaveable { mutableStateOf(false) }

                    SettingsSectionHeader("App Experience")
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = isSimple,
                                    onClick = { scope.launch { prefs.setSimpleMode(true) } },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    icon = {}
                                ) { Text("Simple") }
                                SegmentedButton(
                                    selected = !isSimple,
                                    onClick = { scope.launch { prefs.setSimpleMode(false) } },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    icon = {}
                                ) { Text("Power User") }
                            }
                            Text(
                                text = if (isSimple) {
                                    "Everyday controls stay front and center. Technical tools are tucked away — nothing is removed."
                                } else {
                                    "Showing all advanced tools: Git sync, alias relays, SSH keys, checksums, and manual builds."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SettingsSectionHeader(if (isSimple) "Safety & Auto-fill" else "Security")
                    SettingsGroupCard {
                        val lockLabel = when (settings.appLockMode) {
                            AppLockMode.None -> "No lock"
                            AppLockMode.MasterPassword -> "Password"
                            AppLockMode.PinCode -> "PIN"
                            AppLockMode.Biometric -> "Fingerprint"
                        }
                        SettingsNavRow(
                            icon = Icons.Default.Lock,
                            title = if (isSimple) "Lock & Fingerprint" else "Security & App Lock",
                            subtitle = if (isSimple) {
                                "$lockLabel • Locks after ${formatAutoLockLabel(settings.autoLockSeconds)}"
                            } else {
                                "${settings.appLockMode.name} • Auto-lock ${formatAutoLockLabel(settings.autoLockSeconds)}"
                            },
                            onClick = { sectionName = SettingsSection.Security.name }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            icon = Icons.Default.Key,
                            title = if (isSimple) "Auto-fill on Apps & Websites" else "Autofill & Clipboard",
                            subtitle = if (isSimple) {
                                if (autofillOn) "ON ✓ • Fills passwords automatically" else "OFF — Tap to turn on Auto-fill"
                            } else {
                                "${if (autofillOn) "Active" else "Inactive"} • ${if (settings.autosavePromptEnabled) "Autosave on" else "Autosave off"} • Clipboard ${formatTimeoutLabel(settings.clipboardClearSeconds)}"
                            },
                            onClick = { sectionName = SettingsSection.Autofill.name }
                        )
                    }

                    SettingsSectionHeader(if (isSimple) "Backups & Appearance" else "Sync & Backups")
                    SettingsGroupCard {
                        SettingsNavRow(
                            icon = Icons.Default.Download,
                            title = if (isSimple) "Save & Restore Backups" else "Import & Export Backups",
                            subtitle = if (isSimple) {
                                "Keep a safe copy or move passwords from another app"
                            } else {
                                "Tesseract, Proton Pass, Bitwarden, 1Password, CSV, JSON"
                            },
                            onClick = { sectionName = SettingsSection.ImportExport.name }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            icon = Icons.Default.Palette,
                            title = if (isSimple) "Look & Feel" else "Appearance",
                            subtitle = if (settings.dynamicColorEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                "Material 3 • Dynamic • ${settings.themeMode.name}"
                            } else {
                                "Material 3 • ${settings.themeMode.name}"
                            },
                            onClick = { sectionName = SettingsSection.Appearance.name }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            icon = Icons.Default.SystemUpdate,
                            title = "App Updates",
                            subtitle = if (isSimple) {
                                "Check for new versions • v$versionName"
                            } else {
                                "GitHub Releases, Obtainium & Git builds • v$versionName"
                            },
                            onClick = { sectionName = SettingsSection.AppUpdates.name }
                        )
                    }

                    val gitSubtitle = if (settings.gitRemoteUrl.isBlank()) {
                        if (isSimple) "Optional private backup to your own GitHub" else "Not configured"
                    } else {
                        "${settings.gitBranch} • ${if (settings.autoSyncEnabled) "Auto-sync on" else "Manual sync"}"
                    }

                    if (!isSimple) {
                        SettingsSectionHeader("Advanced & Sync Tools")
                        SettingsGroupCard {
                            SettingsNavRow(
                                icon = Icons.Default.CloudUpload,
                                title = "Private Git Encrypted Sync",
                                subtitle = gitSubtitle,
                                onClick = { sectionName = SettingsSection.GitSync.name }
                            )
                            SettingsInsetDivider()
                            SettingsNavRow(
                                icon = Icons.Default.AlternateEmail,
                                title = "Email Alias Relay",
                                subtitle = "${settings.aliasRelayProvider.label} • ${settings.aliasDefaultDomain}",
                                onClick = { sectionName = SettingsSection.AliasRelay.name }
                            )
                        }
                    } else {
                        SettingsGroupCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showAdvancedHub = !showAdvancedHub }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Advanced & Sync Tools",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        "Git cloud sync & private forwarding emails",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    if (showAdvancedHub) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            if (showAdvancedHub) {
                                SettingsInsetDivider(startInset = 16.dp)
                                SettingsNavRow(
                                    icon = Icons.Default.CloudUpload,
                                    title = "Cloud Backup (Git)",
                                    subtitle = gitSubtitle,
                                    onClick = { sectionName = SettingsSection.GitSync.name }
                                )
                                SettingsInsetDivider()
                                SettingsNavRow(
                                    icon = Icons.Default.AlternateEmail,
                                    title = "Private Forwarding Emails",
                                    subtitle = "${settings.aliasRelayProvider.label} • ${settings.aliasDefaultDomain}",
                                    onClick = { sectionName = SettingsSection.AliasRelay.name }
                                )
                            }
                        }
                    }

                    val activeItemCount = unlocked.items.count { !it.isTrashed }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            "Tesseract v$versionName (build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            if (isSimple) {
                                "$activeItemCount saved item(s) • Encrypted privately on this phone"
                            } else {
                                "$activeItemCount item(s) • ${unlocked.vaults.size} vault(s) • Argon2id + AES-256-GCM"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SettingsSection.Security -> {
                    val bioSupported = remember { KeystoreHelper.isBiometricAvailable(context) }
                    val isSimple = settings.simpleMode
                    var showExtraSafety by rememberSaveable { mutableStateOf(!isSimple) }

                    SettingsSectionHeader("Unlock Method")
                    SettingsGroupCard {
                        AppLockMode.entries.forEachIndexed { idx, mode ->
                            val enabled = when (mode) {
                                AppLockMode.Biometric -> bioSupported
                                AppLockMode.PinCode -> settings.hasPinConfigured
                                else -> true
                            }
                            if (idx > 0) SettingsInsetDivider(startInset = 16.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = enabled) {
                                        scope.launch { prefs.setLockMode(mode) }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (mode) {
                                            AppLockMode.None -> "None"
                                            AppLockMode.MasterPassword -> if (isSimple) "Password" else "Master Password"
                                            AppLockMode.PinCode -> "PIN Code"
                                            AppLockMode.Biometric -> if (isSimple) "Fingerprint / Face" else "Biometric"
                                        },
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                    if (!enabled) {
                                        Text(
                                            text = if (mode == AppLockMode.PinCode) "Set a PIN below first" else "Fingerprint hardware unavailable",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                                RadioButton(
                                    selected = settings.appLockMode == mode,
                                    enabled = enabled,
                                    onClick = { scope.launch { prefs.setLockMode(mode) } }
                                )
                            }
                        }
                    }

                    SettingsSectionHeader("Auto-Lock Timeout")
                    val timeoutOptions = listOf(0 to "Immediate", 60 to "1 min", 300 to "5 min", 3600 to "1 hr")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        timeoutOptions.forEachIndexed { index, (sec, label) ->
                            SegmentedButton(
                                selected = settings.autoLockSeconds == sec,
                                onClick = { scope.launch { prefs.setAutoLockSeconds(sec) } },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = timeoutOptions.size),
                                icon = {}
                            ) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    SettingsSectionHeader("Credentials & Screen Privacy")
                    SettingsGroupCard {
                        SettingsActionRow(
                            icon = Icons.Default.Pin,
                            title = if (settings.hasPinConfigured) "Change PIN" else "Set PIN",
                            subtitle = if (settings.hasPinConfigured) "App PIN configured" else "Unlock quickly with a numeric PIN",
                            onClick = { showPinDialog = true }
                        )
                        SettingsInsetDivider()
                        SettingsActionRow(
                            icon = Icons.Default.Password,
                            title = if (isSimple) "Change Password" else "Change Master Password",
                            subtitle = if (isSimple) "Pick a new main password" else "Re-wrap vault root key with a new master password",
                            onClick = { showChangeMasterDialog = true }
                        )
                        SettingsInsetDivider()
                        SettingsSwitchRow(
                            title = "Allow Screenshots & Recents Preview",
                            subtitle = if (isSimple) "Off keeps passwords hidden from screenshots" else "Off = FLAG_SECURE blocks screen capture",
                            checked = settings.allowScreenshots,
                            onCheckedChange = { scope.launch { prefs.setAllowScreenshots(it) } }
                        )
                        SettingsInsetDivider(startInset = 16.dp)
                        SettingsSwitchRow(
                            title = "Hide Screen in App Switcher",
                            subtitle = "Cover unlocked secrets when app goes to background",
                            checked = settings.coverRecentsBlur,
                            onCheckedChange = { scope.launch { prefs.setCoverRecentsBlur(it) } }
                        )
                    }

                    if (isSimple) {
                        SettingsGroupCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showExtraSafety = !showExtraSafety }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Extra safety options", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text("Second lock word & auto-wipe", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(
                                    if (showExtraSafety) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }
                        }
                    }

                    if (showExtraSafety) {
                        SettingsGroupCard {
                            SettingsActionRow(
                                icon = Icons.Default.Shield,
                                title = if (settings.hasExtraPassword) "Second Lock Word On" else "Set Optional Second Lock Word",
                                subtitle = if (isSimple) "Extra password needed alongside fingerprint or PIN" else "Secondary password required alongside biometrics or PIN",
                                onClick = { showExtraPwDialog = true }
                            )
                        }
                        SettingsSectionHeader("Wipe Local Vault on Failed Unlocks")
                        val wipeOptions = listOf(0 to "Off", 5 to "5", 10 to "10", 20 to "20")
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            wipeOptions.forEachIndexed { index, (limit, label) ->
                                SegmentedButton(
                                    selected = settings.wipeAfterFailedAttempts == limit,
                                    onClick = { scope.launch { prefs.setWipeAfterFailedAttempts(limit) } },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = wipeOptions.size),
                                    icon = {}
                                ) {
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                SettingsSection.Autofill -> {
                    val autofillManager = remember { context.getSystemService(AutofillManager::class.java) }
                    val lifecycleOwner = LocalLifecycleOwner.current
                    var isAutofillActive by remember {
                        mutableStateOf(autofillManager?.hasEnabledAutofillServices() == true)
                    }
                    DisposableEffect(lifecycleOwner, autofillManager) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                isAutofillActive = autofillManager?.hasEnabledAutofillServices() == true
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    GlassBanner(
                        text = if (isAutofillActive) {
                            "Tesseract is active as your Android Autofill Service."
                        } else {
                            "Tesseract is not active yet — tap 'Set Tesseract as Android Autofill Service' below to turn it on."
                        },
                        accent = if (isAutofillActive) SuccessGreen else MaterialTheme.colorScheme.error
                    )

                    SettingsSectionHeader("System Services")
                    SettingsGroupCard {
                        SettingsActionRow(
                            icon = Icons.Default.Key,
                            title = "Set Tesseract as Android Autofill Service",
                            subtitle = "Fill usernames, passwords, and 2FA across apps & browsers",
                            onClick = {
                                repo.suppressNextAutoLock()
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    )
                                }.onFailure {
                                    publishStatus("Open Android Settings > Passwords & Autofill to select Tesseract.")
                                }
                            }
                        )
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            SettingsInsetDivider()
                            SettingsActionRow(
                                icon = Icons.Default.Security,
                                title = "Enable Tesseract for Passkeys & Passwords",
                                subtitle = "Android 14+ Credential Manager provider",
                                onClick = {
                                    repo.suppressNextAutoLock()
                                    runCatching {
                                        context.startActivity(
                                            Intent("android.settings.CREDENTIAL_PROVIDER").apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                        )
                                    }.onFailure {
                                        publishStatus("Open Android Settings > Passwords, passkeys & accounts to enable Tesseract.")
                                    }
                                }
                            )
                        }
                    }

                    Text(
                        "Using Google Chrome? Open Chrome > Settings > Autofill services, select \"Autofill using another service\", and restart Chrome.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    SettingsSectionHeader("Behavior")
                    SettingsGroupCard {
                        SettingsSwitchRow(
                            title = "Autosave prompt on login",
                            subtitle = "Offer to save new credentials after signing in",
                            checked = settings.autosavePromptEnabled,
                            onCheckedChange = { scope.launch { prefs.setAutosavePromptEnabled(it) } }
                        )
                        SettingsInsetDivider(startInset = 16.dp)
                        SettingsSwitchRow(
                            title = "Auto-copy 2FA code on autofill",
                            subtitle = "Place current TOTP code on clipboard automatically",
                            checked = settings.copyTotpOnAutofill,
                            onCheckedChange = { scope.launch { prefs.setCopyTotpOnAutofill(it) } }
                        )
                    }

                    SettingsSectionHeader("Clear Clipboard Automatically")
                    val clipOptions = listOf(0 to "Never", 60 to "1 min", 180 to "3 min")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        clipOptions.forEachIndexed { index, (sec, label) ->
                            SegmentedButton(
                                selected = settings.clipboardClearSeconds == sec,
                                onClick = { scope.launch { prefs.setClipboardClearSeconds(sec) } },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = clipOptions.size),
                                icon = {}
                            ) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                SettingsSection.GitSync -> {
                    SettingsSectionHeader("Repository")
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = gitUrl,
                                onValueChange = { gitUrl = it },
                                label = { Text("Private Git HTTPS URL") },
                                placeholder = { Text("https://github.com/you/private-vault.git") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = glassTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = gitBranch,
                                    onValueChange = { gitBranch = it },
                                    label = { Text("Branch") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = glassTextFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = gitUser,
                                    onValueChange = { gitUser = it },
                                    label = { Text("Username") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = glassTextFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = gitToken,
                                onValueChange = { gitToken = it },
                                label = { Text(if (settings.hasGitToken) "Personal Access Token (saved — enter to replace)" else "Personal Access Token (PAT)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = glassTextFieldColors(),
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            prefs.saveGitConfig(gitUrl, gitBranch, gitUser, gitToken.takeIf { it.isNotBlank() })
                                            gitToken = ""
                                            publishStatus("Git sync settings saved (PAT sealed in Android Keystore).")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Save Config") }

                                Button(
                                    enabled = !syncing,
                                    onClick = {
                                        syncing = true
                                        scope.launch {
                                            prefs.saveGitConfig(gitUrl, gitBranch, gitUser, gitToken.takeIf { it.isNotBlank() })
                                            gitToken = ""
                                            val res = repo.syncWithGit()
                                            syncing = false
                                            res.fold(
                                                onSuccess = { publishStatus(it) },
                                                onFailure = { publishStatus("Sync failed: ${it.message}") }
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (syncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.CloudUpload, null, modifier = Modifier.padding(end = 6.dp))
                                        Text("Push to Repo")
                                    }
                                }
                            }
                            val lastTime = if (settings.lastGitSyncAt > 0L) {
                                DateFormat.getDateTimeInstance().format(Date(settings.lastGitSyncAt))
                            } else {
                                "Never"
                            }
                            Text(
                                "Last sync: $lastTime • ${settings.lastGitSyncStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SettingsSectionHeader("Automation")
                    SettingsGroupCard {
                        SettingsSwitchRow(
                            title = "Auto-sync on vault changes & unlock",
                            subtitle = "Automatically merge & push encrypted envelopes when remote is set",
                            checked = settings.autoSyncEnabled,
                            onCheckedChange = { scope.launch { prefs.setAutoSyncEnabled(it) } }
                        )
                    }
                    if (syncConflicts.isNotEmpty()) {
                        GlassBanner(
                            text = "${syncConflicts.size} concurrent sync conflict(s) pending resolution in Vaults.",
                            accent = DangerRed
                        )
                    }
                    Text(
                        "Only AES-256-GCM encrypted envelopes and file chunks leave your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                SettingsSection.ImportExport -> {
                    SettingsSectionHeader("Import")
                    SettingsGroupCard {
                        SettingsActionRow(
                            icon = Icons.Default.Download,
                            title = "Import Passwords / Vault",
                            subtitle = if (transferBusy) "Importing..." else "Tesseract, Proton, Bitwarden, 1Password, KeePass, CSV, JSON, XML",
                            enabled = !transferBusy,
                            onClick = {
                                repo.suppressNextAutoLock()
                                runCatching { importAnyLauncher.launch(arrayOf("*/*")) }
                                    .onFailure { publishStatus("Could not open file picker: ${it.message}", isTransfer = true, isError = true) }
                            }
                        )
                        SettingsInsetDivider()
                        SettingsActionRow(
                            icon = Icons.Default.ContentPaste,
                            title = "Paste Backup / CSV / JSON Text",
                            subtitle = "Import directly from pasted CSV, JSON, or XML",
                            enabled = !transferBusy,
                            onClick = { showPasteImportDialog = true }
                        )
                    }

                    SettingsSectionHeader("Export")
                    SettingsGroupCard {
                        SettingsActionRow(
                            icon = Icons.Default.Upload,
                            title = "Export Enc",
                            subtitle = "Encrypted backup (.passforge.enc.json)",
                            enabled = !transferBusy,
                            onClick = { showExportEncDialog = true }
                        )
                        SettingsInsetDivider()
                        SettingsActionRow(
                            icon = Icons.Default.Upload,
                            title = "Export JSON",
                            subtitle = "Unencrypted Tesseract JSON archive",
                            enabled = !transferBusy,
                            onClick = { launchExport(ExportFormat.PassForgeJson) }
                        )
                        SettingsInsetDivider()
                        SettingsActionRow(
                            icon = Icons.Default.Upload,
                            title = "Export CSV",
                            subtitle = "Standard logins CSV for browsers & spreadsheets",
                            enabled = !transferBusy,
                            onClick = { launchExport(ExportFormat.Csv) }
                        )
                    }

                    transferStatus?.let { msg ->
                        GlassBanner(
                            text = msg,
                            accent = if (transferIsError) DangerRed else SuccessGreen
                        )
                    }
                }

                SettingsSection.Appearance -> {
                    val dynamicActive = LocalDynamicColorActive.current
                    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    SettingsSectionHeader("Preview")
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                InkdayTickDial(
                                    progress = 0.82f,
                                    activeColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Sample Login", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (dynamicActive) "Material 3 • Dynamic Color" else "Material 3 • Tesseract Palette",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    settings.themeMode.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    MaterialTheme.colorScheme.tertiaryContainer,
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                ).forEach { swatch ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(swatch)
                                    )
                                }
                            }
                        }
                    }

                    SettingsSectionHeader("Theme")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { scope.launch { prefs.setThemeMode(mode) } },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size),
                                modifier = Modifier.testTag("theme_mode_${mode.name}"),
                                icon = {}
                            ) {
                                Text(mode.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    SettingsGroupCard {
                        SettingsSwitchRow(
                            title = "Dynamic Color",
                            subtitle = if (supportsDynamic) {
                                "Adapt colors from your wallpaper (Material 3)"
                            } else {
                                "Requires Android 12+ — using Tesseract baseline palette"
                            },
                            checked = settings.dynamicColorEnabled && supportsDynamic,
                            enabled = supportsDynamic,
                            onCheckedChange = { scope.launch { prefs.setDynamicColorEnabled(it) } }
                        )
                    }

                    SettingsSectionHeader("Vault Rows")
                    SettingsGroupCard {
                        SettingsSwitchRow(
                            title = "Show Installed App Icons",
                            subtitle = "Display matching Android app icons on Login entries",
                            checked = settings.showAppIcons,
                            onCheckedChange = { scope.launch { prefs.setShowAppIcons(it) } }
                        )
                    }
                }

                SettingsSection.AliasRelay -> {
                    SettingsSectionHeader("Default Alias Domain")
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = aliasDomain,
                                onValueChange = { aliasDomain = it },
                                label = { Text("Default Alias Domain") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = glassTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                scope.launch {
                                    prefs.setAliasDefaultDomain(aliasDomain)
                                    publishStatus("Alias domain saved.")
                                }
                            }) { Text("Save") }
                        }
                    }

                    SettingsSectionHeader("Forwarding Provider")
                    SettingsGroupCard {
                        AliasRelayProvider.entries.forEachIndexed { index, provider ->
                            if (index > 0) SettingsInsetDivider(startInset = 16.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { relayProvider = provider }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(provider.label, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = when (provider) {
                                            AliasRelayProvider.LocalOnly -> "Placeholder addresses unless using your own catch-all domain"
                                            else -> provider.defaultBaseUrl
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                RadioButton(
                                    selected = relayProvider == provider,
                                    onClick = { relayProvider = provider }
                                )
                            }
                        }
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (relayProvider != AliasRelayProvider.LocalOnly) {
                                OutlinedTextField(
                                    value = relayToken,
                                    onValueChange = { relayToken = it },
                                    label = {
                                        Text(if (settings.hasAliasRelayToken) "Relay API Key / Token (saved — enter to replace)" else "Relay API Key / Token")
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = glassTextFieldColors(),
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = relayBaseUrl,
                                    onValueChange = { relayBaseUrl = it },
                                    label = { Text("Server URL (optional override)") },
                                    placeholder = { Text(relayProvider.defaultBaseUrl) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = glassTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (relayProvider == AliasRelayProvider.AddyIo || relayProvider == AliasRelayProvider.Cloudflare) {
                                    OutlinedTextField(
                                        value = relayZoneOrDomain,
                                        onValueChange = { relayZoneOrDomain = it },
                                        label = {
                                            Text(
                                                if (relayProvider == AliasRelayProvider.Cloudflare) "Cloudflare Zone ID (or ZoneID|domain.com)"
                                                else "addy.io Alias Domain (e.g. you.anonaddy.com)"
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = glassTextFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (relayProvider == AliasRelayProvider.Cloudflare) {
                                    OutlinedTextField(
                                        value = relayForwardTo,
                                        onValueChange = { relayForwardTo = it },
                                        label = { Text("Forward To Inbox Email") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = glassTextFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                prefs.saveAliasRelayConfig(
                                                    relayProvider,
                                                    relayBaseUrl,
                                                    relayZoneOrDomain,
                                                    relayForwardTo,
                                                    relayToken.takeIf { it.isNotBlank() }
                                                )
                                                relayToken = ""
                                                publishStatus("Email relay settings saved.")
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Save Relay") }

                                    Button(
                                        enabled = !testingRelay,
                                        onClick = {
                                            testingRelay = true
                                            scope.launch {
                                                prefs.saveAliasRelayConfig(
                                                    relayProvider,
                                                    relayBaseUrl,
                                                    relayZoneOrDomain,
                                                    relayForwardTo,
                                                    relayToken.takeIf { it.isNotBlank() }
                                                )
                                                relayToken = ""
                                                val res = repo.testAliasRelay()
                                                testingRelay = false
                                                res.fold(
                                                    onSuccess = { publishStatus(it) },
                                                    onFailure = { publishStatus("Relay test failed: ${it.message}") }
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (testingRelay) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        else Text("Test Relay")
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            prefs.saveAliasRelayConfig(AliasRelayProvider.LocalOnly, "", "", "", "")
                                            publishStatus("Email alias set to local-only mode.")
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Save Local-Only Mode") }
                            }
                        }
                    }
                }

                SettingsSection.AppUpdates -> {
                    val isSimple = settings.simpleMode
                    var checkingUpdate by remember { mutableStateOf(false) }
                    var latestRelease by remember { mutableStateOf<AppUpdateRelease?>(null) }
                    var latestSha256 by remember { mutableStateOf<String?>(null) }
                    var updateStatus by remember { mutableStateOf<String?>(null) }
                    var updateIsError by remember { mutableStateOf(false) }
                    var dispatchToken by remember { mutableStateOf("") }
                    var dispatchBranch by remember { mutableStateOf("main") }
                    var dispatchingBuild by remember { mutableStateOf(false) }
                    var showAdvancedUpdates by rememberSaveable { mutableStateOf(!isSimple) }

                    GlassBanner(
                        text = if (isSimple) {
                            "Because Tesseract is open-source and outside Google Play, your phone may show a warning when installing an update. Tap \"Check for Updates\" below to get the newest official copy."
                        } else {
                            "To avoid triggering Play Protect warnings on sideloaded apps, Tesseract does not request self-install permission. Updates download through your browser or Obtainium from signed GitHub Releases (${AppUpdater.REPO_OWNER}/${AppUpdater.REPO_NAME})."
                        },
                        accent = MaterialTheme.colorScheme.secondary
                    )

                    SettingsSectionHeader("Installed Version")
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Tesseract v$versionName (build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (!isSimple) {
                                Text(
                                    "Source: github.com/${AppUpdater.REPO_OWNER}/${AppUpdater.REPO_NAME}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                enabled = !checkingUpdate,
                                onClick = {
                                    checkingUpdate = true
                                    updateStatus = null
                                    updateIsError = false
                                    scope.launch {
                                        AppUpdater.checkLatestRelease()
                                            .onSuccess { rel ->
                                                latestRelease = rel
                                                latestSha256 = AppUpdater.fetchSha256Checksum(rel).getOrNull()
                                                updateStatus = if (rel.isNewerThan(versionName)) {
                                                    "Update available: ${rel.tagName}"
                                                } else {
                                                    "You're up to date (${rel.tagName})."
                                                }
                                            }
                                            .onFailure { err ->
                                                updateIsError = true
                                                updateStatus = "Update check failed: ${err.message}"
                                            }
                                        checkingUpdate = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (checkingUpdate) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Check for Updates")
                                }
                            }
                        }
                    }

                    updateStatus?.let { msg ->
                        GlassBanner(
                            text = msg,
                            accent = if (updateIsError) DangerRed else SuccessGreen
                        )
                    }

                    latestRelease?.let { rel ->
                        val isNewer = rel.isNewerThan(versionName)
                        val sizeMb = if (rel.apkSizeBytes > 0) {
                            "%.1f MB".format(rel.apkSizeBytes / (1024.0 * 1024.0))
                        } else {
                            "Unknown size"
                        }
                        SettingsSectionHeader(if (isNewer) "Update Available" else "Latest Release")
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentColor = if (isNewer) SuccessGreen else MaterialTheme.colorScheme.primary
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(rel.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${rel.apkName} • $sizeMb" +
                                        (if (rel.publishedAt.isNotBlank()) " • ${rel.publishedAt.take(10)}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (rel.releaseNotes.isNotBlank()) {
                                    Text(
                                        rel.releaseNotes.take(400),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        repo.suppressNextAutoLock()
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rel.apkUrl)))
                                        }.onFailure { err ->
                                            updateIsError = true
                                            updateStatus = "Could not open browser: ${err.message}"
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text(if (isNewer) "Download Update" else "Download Latest Version")
                                }
                                if (showAdvancedUpdates) {
                                    latestSha256?.let { sha ->
                                        Text(
                                            "SHA-256: ${sha.take(24)}…${sha.takeLast(8)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                ClipboardHelper.copy(
                                                    context = context,
                                                    label = "SHA-256",
                                                    text = sha,
                                                    isSensitive = false,
                                                    clearAfterSeconds = 0
                                                )
                                                publishStatus("Copied SHA-256 checksum.")
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Copy SHA-256 Checksum")
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        repo.suppressNextAutoLock()
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rel.htmlUrl)))
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("What’s New")
                                }
                            }
                        }
                    }

                    if (isSimple) {
                        SettingsGroupCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showAdvancedUpdates = !showAdvancedUpdates }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Advanced verification & Git builds",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        "Obtainium, SHA-256 checksums, manual GitHub rebuilds",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    if (showAdvancedUpdates) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }
                        }
                    }

                    if (showAdvancedUpdates) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        repo.suppressNextAutoLock()
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdater.OBTAINIUM_ADD_URL)))
                                        }.onFailure {
                                            updateStatus = "Obtainium isn't installed — opening Obtainium releases."
                                            updateIsError = false
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdater.OBTAINIUM_RELEASES_URL)))
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Track Updates in Obtainium")
                                }
                                HorizontalDivider()
                                Text(
                                    "Every push to main automatically builds a new APK on GitHub Actions. Optionally trigger a manual rebuild here with a GitHub token (actions:write, kept only in memory).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = dispatchBranch,
                                    onValueChange = { dispatchBranch = it },
                                    label = { Text("Branch") },
                                    singleLine = true,
                                    colors = glassTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = dispatchToken,
                                    onValueChange = { dispatchToken = it },
                                    label = { Text("GitHub PAT (actions:write, optional)") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    colors = glassTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    enabled = !dispatchingBuild && dispatchToken.isNotBlank(),
                                    onClick = {
                                        dispatchingBuild = true
                                        updateStatus = null
                                        updateIsError = false
                                        val tok = dispatchToken
                                        dispatchToken = ""
                                        scope.launch {
                                            AppUpdater.triggerGitHubBuild(tok, dispatchBranch)
                                                .onSuccess {
                                                    updateStatus = "Build triggered on GitHub Actions ($dispatchBranch). Check back in ~2–3 min to install it."
                                                }
                                                .onFailure { err ->
                                                    updateIsError = true
                                                    updateStatus = err.message ?: "Failed to trigger build"
                                                }
                                            dispatchingBuild = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (dispatchingBuild) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Trigger Fresh Git Build")
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            repo.suppressNextAutoLock()
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdater.RELEASES_PAGE_URL)))
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Releases")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            repo.suppressNextAutoLock()
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdater.ACTIONS_PAGE_URL)))
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Actions")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set App Lock PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it; dialogError = null },
                        label = { Text("PIN (4+ digits)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = dialogError != null
                    )
                    dialogError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pin.length >= 4) {
                        scope.launch {
                            prefs.savePin(pin)
                            prefs.setLockMode(AppLockMode.PinCode)
                            showPinDialog = false
                            publishStatus("PIN lock enabled.")
                        }
                    } else {
                        dialogError = "PIN must be at least 4 characters."
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (settings.hasPinConfigured) {
                        TextButton(onClick = { scope.launch { prefs.clearPin(); showPinDialog = false } }) { Text("Remove") }
                    }
                    TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showExtraPwDialog) {
        var extra by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExtraPwDialog = false },
            title = { Text("Extra Password") },
            text = {
                OutlinedTextField(
                    value = extra,
                    onValueChange = { extra = it },
                    label = { Text("Extra password (blank removes)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        prefs.setExtraPassword(extra.takeIf { it.isNotBlank() })
                        showExtraPwDialog = false
                        publishStatus(if (extra.isBlank()) "Extra password removed." else "Extra password set.")
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showExtraPwDialog = false }) { Text("Cancel") } }
        )
    }

    if (showChangeMasterDialog) {
        var newPw by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangeMasterDialog = false },
            title = { Text("Change Master Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it; dialogError = null },
                        label = { Text("New Master Password (8+ chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = dialogError != null
                    )
                    dialogError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repo.changeMasterPassword(newPw).onSuccess {
                            showChangeMasterDialog = false
                            publishStatus("Master password updated.")
                        }.onFailure { dialogError = it.message ?: "Failed to update master password." }
                    }
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { showChangeMasterDialog = false }) { Text("Cancel") } }
        )
    }

    if (showExportEncDialog) {
        var pw by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showExportEncDialog = false },
            title = { Text("Encrypted Backup Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pw,
                        onValueChange = { pw = it; dialogError = null },
                        label = { Text("Backup encryption password (4+ chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = dialogError != null
                    )
                    dialogError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pw.length < 4) {
                        dialogError = "Backup password must be at least 4 characters."
                    } else {
                        showExportEncDialog = false
                        launchExport(ExportFormat.PassForgeEncrypted, pw)
                    }
                }) { Text("Export") }
            },
            dismissButton = { TextButton(onClick = { showExportEncDialog = false }) { Text("Cancel") } }
        )
    }

    pendingImportUriString?.let { uriString ->
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingImportUriString = null },
            title = { Text("Decrypt Backup File") },
            text = {
                OutlinedTextField(
                    value = pw,
                    onValueChange = { pw = it },
                    label = { Text("Backup password") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = glassTextFieldColors(),
                    visualTransformation = PasswordVisualTransformation()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !transferBusy,
                    onClick = {
                        pendingImportUriString = null
                        transferBusy = true
                        scope.launch {
                            repo.importFromUri(Uri.parse(uriString), primaryVaultId, pw)
                                .onSuccess { publishStatus(it, isTransfer = true, isError = false) }
                                .onFailure { publishStatus("Import failed: ${it.message}", isTransfer = true, isError = true) }
                            transferBusy = false
                        }
                    }
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { pendingImportUriString = null }) { Text("Cancel") } }
        )
    }

    if (showPasteImportDialog) {
        var rawText by remember { mutableStateOf("") }
        var backupPw by remember { mutableStateOf("") }
        var pasteError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPasteImportDialog = false },
            title = { Text("Paste CSV / JSON / Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it; pasteError = null },
                        label = { Text("Paste exported CSV, JSON, or XML") },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = backupPw,
                        onValueChange = { backupPw = it; pasteError = null },
                        label = { Text("Password (only for encrypted backups)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassTextFieldColors(),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    pasteError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !transferBusy,
                    onClick = {
                        if (rawText.isBlank()) {
                            pasteError = "Paste CSV, JSON, or XML content first."
                            return@TextButton
                        }
                        if (primaryVaultId.isEmpty()) {
                            pasteError = "No target vault available."
                            return@TextButton
                        }
                        transferBusy = true
                        scope.launch {
                            val bytes = rawText.encodeToByteArray()
                            val parsed = ImportExportEngine.importAuto(
                                rawBytes = bytes,
                                targetVaultId = primaryVaultId,
                                password = backupPw.takeIf { it.isNotEmpty() },
                                fileName = null
                            )
                            parsed.fold(
                                onSuccess = { res ->
                                    repo.importPlainBundle(res.bundle, primaryVaultId, res.format.displayName)
                                        .onSuccess {
                                            showPasteImportDialog = false
                                            publishStatus(it, isTransfer = true, isError = false)
                                        }
                                        .onFailure { pasteError = it.message ?: "Import failed" }
                                },
                                onFailure = { err ->
                                    pasteError = err.message ?: "Unrecognized backup or CSV format"
                                }
                            )
                            transferBusy = false
                        }
                    }
                ) { Text("Import Text") }
            },
            dismissButton = { TextButton(onClick = { showPasteImportDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsInsetDivider(startInset: androidx.compose.ui.unit.Dp = 64.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startInset, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val contentAlpha = if (enabled) 1f else 0.38f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                fontWeight = FontWeight.Medium
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                )
            }
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}

private fun formatAutoLockLabel(seconds: Int): String = when (seconds) {
    0 -> "Immediate"
    else -> formatTimeoutLabel(seconds)
}

private fun formatTimeoutLabel(seconds: Int): String = when (seconds) {
    0 -> "Off"
    60 -> "1 min"
    180 -> "3 min"
    300 -> "5 min"
    3600 -> "1 hr"
    else -> "${seconds}s"
}
