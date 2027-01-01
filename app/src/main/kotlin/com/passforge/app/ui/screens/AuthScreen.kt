package com.passforge.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.passforge.app.data.AppLockMode
import com.passforge.app.data.VaultAuthState
import com.passforge.app.security.KeystoreHelper
import com.passforge.app.ui.theme.CyanAurora
import com.passforge.app.ui.theme.DangerRed
import com.passforge.app.ui.theme.GlassBanner
import com.passforge.app.ui.theme.GlassCard
import com.passforge.app.ui.theme.ProtonViolet
import com.passforge.app.ui.theme.SuccessGreen
import com.passforge.app.ui.theme.WarningAmber
import com.passforge.app.ui.theme.glassTextFieldColors
import com.passforge.core.generators.PassphraseOptions
import com.passforge.core.generators.PasswordGenerator
import com.passforge.core.generators.WordSeparator
import com.passforge.core.security.PasswordScore
import com.passforge.core.security.PasswordStrengthAnalyzer
import com.passforge.core.sync.GitSyncConfig

@Composable
fun AuthScreen(
    authState: VaultAuthState,
    activity: FragmentActivity,
    onSetupNew: (masterPassword: String, primaryVaultName: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onSetupGit: (config: GitSyncConfig, masterPassword: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onUnlockMaster: (masterPassword: String, extraPassword: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onUnlockPin: (pin: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onUnlockBiometric: (onResult: (Result<Unit>) -> Unit) -> Unit
) {
    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            com.passforge.app.ui.theme.TesseractGlyph(modifier = Modifier.size(84.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Tesseract",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Your private, offline password safe",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))

            when (authState) {
                VaultAuthState.Loading -> CircularProgressIndicator()
                VaultAuthState.NeedsSetup -> SetupContent(onSetupNew = onSetupNew, onSetupGit = onSetupGit)
                is VaultAuthState.Locked -> LockedContent(
                    authState = authState,
                    activity = activity,
                    onUnlockMaster = onUnlockMaster,
                    onUnlockPin = onUnlockPin,
                    onUnlockBiometric = onUnlockBiometric
                )
                is VaultAuthState.Unlocked -> Unit
            }
        }
    }
}

@Composable
private fun SetupContent(
    onSetupNew: (String, String, (Result<Unit>) -> Unit) -> Unit,
    onSetupGit: (GitSyncConfig, String, (Result<Unit>) -> Unit) -> Unit
) {
    var restoreFromGit by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        accentColor = CyanAurora
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!restoreFromGit) {
                var vaultName by remember { mutableStateOf("Personal") }
                var showVaultName by remember { mutableStateOf(false) }
                var password by remember { mutableStateOf("") }
                var confirm by remember { mutableStateOf("") }
                var showPw by remember { mutableStateOf(false) }

                val score = remember(password) { PasswordStrengthAnalyzer.score(password) }
                val progress = when {
                    password.isEmpty() -> 0f
                    score == PasswordScore.Vulnerable -> 0.33f
                    score == PasswordScore.Weak -> 0.66f
                    else -> 1f
                }
                val barColor = when (score) {
                    PasswordScore.Vulnerable -> DangerRed
                    PasswordScore.Weak -> WarningAmber
                    PasswordScore.Strong -> SuccessGreen
                }
                val strengthText = when (score) {
                    PasswordScore.Vulnerable -> "Too easy to guess — try adding more words"
                    PasswordScore.Weak -> "Good start — a few more characters helps"
                    PasswordScore.Strong -> "Strong password ✓"
                }

                Text(
                    text = "Set up your safe",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Pick one password you’ll remember. It locks everything safely on this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMsg = null },
                    label = { Text("Create your password") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassTextFieldColors(),
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPw = !showPw }) {
                            Icon(
                                if (showPw) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPw) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        val phrase = PasswordGenerator.generatePassphrase(
                            PassphraseOptions(
                                wordCount = 4,
                                separator = WordSeparator.Hyphen,
                                capitalize = false,
                                includeNumbers = false
                            )
                        )
                        password = phrase
                        confirm = phrase
                        showPw = true
                        errorMsg = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Suggest easy 4-word password")
                }

                if (password.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = barColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(strengthText, style = MaterialTheme.typography.labelSmall, color = barColor)
                }

                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it; errorMsg = null },
                    label = { Text("Type it again to confirm") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassTextFieldColors(),
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (showVaultName) {
                    OutlinedTextField(
                        value = vaultName,
                        onValueChange = { vaultName = it },
                        label = { Text("Safe name (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    TextButton(
                        onClick = { showVaultName = true },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Rename safe (default: Personal)")
                    }
                }

                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                Button(
                    enabled = !busy && password.isNotEmpty(),
                    onClick = {
                        if (password != confirm) {
                            errorMsg = "The two passwords don’t match yet"
                            return@Button
                        }
                        if (password.length < 8) {
                            errorMsg = "Please use at least 8 characters"
                            return@Button
                        }
                        busy = true
                        errorMsg = null
                        onSetupNew(password, vaultName.ifBlank { "Personal" }) { res ->
                            busy = false
                            errorMsg = res.exceptionOrNull()?.message
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text("Create My Safe")
                }

                TextButton(
                    onClick = { restoreFromGit = true; errorMsg = null },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Already have a GitHub backup? Restore here")
                }
            } else {
                var remoteUrl by remember { mutableStateOf("") }
                var branch by remember { mutableStateOf("main") }
                var username by remember { mutableStateOf("git") }
                var token by remember { mutableStateOf("") }
                var masterPw by remember { mutableStateOf("") }

                Text(
                    text = "Restore from your private GitHub backup",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "For power users who sync their encrypted safe using a private Git repository.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = remoteUrl,
                    onValueChange = { remoteUrl = it },
                    label = { Text("Private Git Repo HTTPS URL") },
                    placeholder = { Text("https://github.com/user/private-vault.git") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = branch,
                        onValueChange = { branch = it },
                        label = { Text("Branch") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Personal Access Token (PAT)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassTextFieldColors(),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = masterPw,
                    onValueChange = { masterPw = it },
                    label = { Text("Vault Master Password") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassTextFieldColors(),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        errorMsg = null
                        onSetupGit(
                            GitSyncConfig(
                                remoteUrl = remoteUrl.trim(),
                                branch = branch.trim(),
                                username = username.trim(),
                                token = token.trim()
                            ),
                            masterPw
                        ) { res ->
                            busy = false
                            errorMsg = res.exceptionOrNull()?.message
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CloudDownload, null, modifier = Modifier.padding(end = 8.dp))
                    Text(if (busy) "Restoring & Unlocking…" else "Restore from Private Git")
                }

                TextButton(
                    onClick = { restoreFromGit = false; errorMsg = null },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Back to new safe setup")
                }
            }
        }
    }
}

@Composable
private fun LockedContent(
    authState: VaultAuthState.Locked,
    activity: FragmentActivity,
    onUnlockMaster: (String, String, (Result<Unit>) -> Unit) -> Unit,
    onUnlockPin: (String, (Result<Unit>) -> Unit) -> Unit,
    onUnlockBiometric: ((Result<Unit>) -> Unit) -> Unit
) {
    val settings = authState.settings
    val bioAvailable = remember { KeystoreHelper.isBiometricAvailable(activity) && settings.sealedRootKeyBase64 != null }
    var useMasterMode by remember {
        mutableStateOf(settings.appLockMode != AppLockMode.PinCode || !settings.hasPinConfigured)
    }
    var masterPw by remember { mutableStateOf("") }
    var extraPw by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var showForgotHelp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(settings.appLockMode) {
        if (settings.appLockMode == AppLockMode.Biometric && bioAvailable) {
            KeystoreHelper.promptBiometric(
                activity = activity,
                onSuccess = {
                    onUnlockBiometric { res ->
                        errorMsg = res.exceptionOrNull()?.message
                    }
                },
                onError = { /* allow fallback */ }
            )
        }
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        accentColor = ProtonViolet
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!useMasterMode && settings.hasPinConfigured) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 12) pin = it },
                    label = { Text("Enter your PIN") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassTextFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(
                    enabled = !busy && pin.isNotEmpty(),
                    onClick = {
                        busy = true
                        errorMsg = null
                        onUnlockPin(pin) { res ->
                            busy = false
                            errorMsg = res.exceptionOrNull()?.message
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Unlock with PIN")
                }
                OutlinedButton(
                    onClick = { useMasterMode = true; errorMsg = null },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Use password instead")
                }
            } else {
                OutlinedTextField(
                    value = masterPw,
                    onValueChange = { masterPw = it },
                    label = { Text("Your password") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassTextFieldColors(),
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPw = !showPw }) {
                            Icon(
                                if (showPw) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPw) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (settings.hasExtraPassword) {
                    OutlinedTextField(
                        value = extraPw,
                        onValueChange = { extraPw = it },
                        label = { Text("Second lock word (extra password)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassTextFieldColors(),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(
                    enabled = !busy && masterPw.isNotEmpty(),
                    onClick = {
                        busy = true
                        errorMsg = null
                        onUnlockMaster(masterPw, extraPw) { res ->
                            busy = false
                            errorMsg = res.exceptionOrNull()?.message
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text("Unlock My Safe")
                }
                if (settings.hasPinConfigured) {
                    OutlinedButton(
                        onClick = { useMasterMode = false; errorMsg = null },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Use PIN instead")
                    }
                }
            }

            if (bioAvailable) {
                OutlinedButton(
                    onClick = {
                        KeystoreHelper.promptBiometric(
                            activity = activity,
                            onSuccess = {
                                onUnlockBiometric { res ->
                                    errorMsg = res.exceptionOrNull()?.message
                                }
                            },
                            onError = { msg -> errorMsg = msg }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Fingerprint, null, modifier = Modifier.padding(end = 8.dp))
                    Text("Unlock with Fingerprint")
                }
            }

            TextButton(
                onClick = { showForgotHelp = !showForgotHelp },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(if (showForgotHelp) "Hide help" else "Forgot password?")
            }
            if (showForgotHelp) {
                GlassBanner(
                    text = "Because Tesseract keeps everything private on your phone with no company servers, nobody else can see or reset your password. Try your fingerprint/PIN if set, or reinstall and restore from a backup file you saved earlier.",
                    accent = WarningAmber
                )
            }
        }
    }
}
