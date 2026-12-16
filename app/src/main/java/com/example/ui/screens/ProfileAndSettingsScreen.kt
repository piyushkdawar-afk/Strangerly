package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UserSettings
import com.example.localization.StrangerlyStrings
import com.example.model.AVATAR_CATALOG
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.BlockedUser
import com.example.model.COUNTRY_OPTIONS
import com.example.model.GENDER_OPTIONS
import com.example.model.INTEREST_TAGS
import com.example.model.LANGUAGE_PREF_OPTIONS
import com.example.model.PREFERRED_GENDER_OPTIONS
import com.example.model.SubscriptionRecord
import com.example.model.UserAccount
import com.example.model.generateRandomAnonymousName
import com.example.ui.components.AnonymousAvatar
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MagentaPink

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    account: UserAccount,
    settings: UserSettings,
    isAdmin: Boolean,
    strings: StrangerlyStrings,
    onSaveProfile: (
        anonymousName: String,
        avatarId: String,
        preferredLanguage: String,
        appLanguage: AppLanguage,
        country: String,
        gender: String,
        preferredGender: String,
        interests: List<String>
    ) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(account.anonymousName) { mutableStateOf(account.anonymousName) }
    var avatarId by remember(account.avatarId) { mutableStateOf(account.avatarId) }
    var preferredLang by remember(account.preferredLanguage) { mutableStateOf(account.preferredLanguage) }
    var country by remember(account.country) { mutableStateOf(account.country) }
    var gender by remember(account.gender) { mutableStateOf(account.gender) }
    var preferredGender by remember(account.preferredGender) { mutableStateOf(account.preferredGender) }
    val interests = remember(account.interests) { mutableStateListOf(*account.interests.toTypedArray()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.navProfile,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("profile_settings_button")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                }
            }

            // Anonymous Identity Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnonymousAvatar(avatarId = avatarId, size = 60.dp, showRing = true)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${account.totalChats} chats • 18+ Verified Mask",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { name = generateRandomAnonymousName() },
                            modifier = Modifier.testTag("profile_regen_name_button")
                        ) {
                            Icon(
                                Icons.Rounded.Casino,
                                contentDescription = "Regenerate random username",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Avatar", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AVATAR_CATALOG.forEach { av ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { avatarId = av.id }
                            ) {
                                AnonymousAvatar(
                                    avatarId = av.id,
                                    size = 46.dp,
                                    showRing = av.id == avatarId
                                )
                            }
                        }
                    }
                }
            }

            // Plus Preview Banner
            Surface(
                onClick = onOpenPremium,
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(ElectricViolet.copy(alpha = 0.22f), MagentaPink.copy(alpha = 0.22f))))
                    .testTag("open_premium_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.premiumTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${strings.premiumPrice} • Country & gender filters, ad-free",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("Preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }

            if (isAdmin) {
                Surface(
                    onClick = onOpenAdmin,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_admin_console_button")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                strings.adminConsoleTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "Reports queue, live metrics & account controls",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            // Preferences Editor
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Chat Language Preference", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LANGUAGE_PREF_OPTIONS.forEach { (code, label) ->
                            FilterChip(
                                selected = preferredLang == code,
                                onClick = { preferredLang = code },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Country", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        COUNTRY_OPTIONS.forEach { c ->
                            FilterChip(
                                selected = country == c,
                                onClick = { country = c },
                                label = { Text(c) }
                            )
                        }
                    }

                    Text("Your Gender (Optional)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GENDER_OPTIONS.forEach { g ->
                            FilterChip(
                                selected = gender == g,
                                onClick = { gender = g },
                                label = { Text(g) }
                            )
                        }
                    }

                    Text("Interests (${interests.size}/5)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        INTEREST_TAGS.forEach { tag ->
                            val selected = tag in interests
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) interests.remove(tag)
                                    else if (interests.size < 5) interests.add(tag)
                                },
                                label = { Text(tag) }
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            onSaveProfile(
                                name,
                                avatarId,
                                preferredLang,
                                settings.appLanguage,
                                country,
                                gender,
                                preferredGender,
                                interests.toList()
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_profile_button")
                    ) {
                        Text("Save Profile & Preferences")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    blockedUsers: List<BlockedUser>,
    strings: StrangerlyStrings,
    onBack: () -> Unit,
    onThemeChanged: (AppThemeMode) -> Unit,
    onAppLanguageChanged: (AppLanguage) -> Unit,
    onConfirmBeforeNextChanged: (Boolean) -> Unit,
    onReadReceiptsChanged: (Boolean) -> Unit,
    onNotificationsChanged: (Boolean) -> Unit,
    onUnblockUser: (String) -> Unit,
    onOpenPremium: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    BackHandler(onBack = onBack)
    var policyModalTitle by remember { mutableStateOf<String?>(null) }
    var policyModalBody by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle) },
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
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSwitchRow(
                        label = strings.darkModeLabel,
                        checked = settings.themeMode == AppThemeMode.DARK,
                        onCheckedChange = { isDark ->
                            onThemeChanged(if (isDark) AppThemeMode.DARK else AppThemeMode.LIGHT)
                        }
                    )
                    SettingsSwitchRow(
                        label = strings.confirmNextLabel,
                        checked = settings.confirmBeforeNext,
                        onCheckedChange = onConfirmBeforeNextChanged
                    )
                    SettingsSwitchRow(
                        label = strings.readReceiptsLabel,
                        checked = settings.readReceiptsEnabled,
                        onCheckedChange = onReadReceiptsChanged
                    )
                    SettingsSwitchRow(
                        label = "Notifications",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = onNotificationsChanged
                    )

                    Text(strings.languageLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.appLanguage == lang,
                                onClick = { onAppLanguageChanged(lang) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                }
            }

            // Blocked Users
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Blocked Users (${blockedUsers.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    if (blockedUsers.isEmpty()) {
                        Text(
                            "No blocked users.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        blockedUsers.forEach { b ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(b.blockedName, style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { onUnblockUser(b.blockedUid) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            }

            // Policies & Premium
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    TextButton(onClick = onOpenPremium, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("${strings.premiumTitle} (${strings.premiumPrice})")
                    }
                    TextButton(
                        onClick = {
                            policyModalTitle = "Community Guidelines"
                            policyModalBody = "1. Strictly 18+ only.\n2. Zero harassment, hate speech, threats, scams, or non-consensual sexual content.\n3. Disappearing photos require recipient consent and are moderated before delivery.\n4. Repeat violations result in account suspension."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Community Guidelines")
                    }
                    TextButton(
                        onClick = {
                            policyModalTitle = "Privacy Policy"
                            policyModalBody = "Strangerly isolates your Google sign-in identity from public profiles. Strangers only see your chosen anonymous avatar and handle. Ephemeral chat media is wiped upon expiry or room disconnect; only safety report snapshots are retained for moderation review."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Verified, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Privacy Policy & Retention")
                    }
                    TextButton(
                        onClick = {
                            policyModalTitle = "Terms & Conditions"
                            policyModalBody = "By using Strangerly you confirm you are 18+, accept automated AI safety moderation on messages and photos, and acknowledge that external screenshots cannot be completely prevented by any mobile device."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Terms & Conditions")
                    }
                }
            }

            OutlinedButton(
                onClick = onLogout,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("logout_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.logoutLabel)
            }

            Button(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("delete_account_button")
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.deleteAccountLabel)
            }
        }
    }

    if (policyModalTitle != null) {
        AlertDialog(
            onDismissRequest = { policyModalTitle = null },
            title = { Text(policyModalTitle.orEmpty()) },
            text = { Text(policyModalBody) },
            confirmButton = {
                TextButton(onClick = { policyModalTitle = null }) { Text("Close") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account?") },
            text = { Text("This removes your anonymous profile, preferences, and queue entries permanently.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumPlanScreen(
    subscription: SubscriptionRecord?,
    strings: StrangerlyStrings,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.premiumTitle) },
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
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Free Plan (Active)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("• Random global matchmaking\n• Unlimited text messaging (anti-spam protected)\n• Consent-based disappearing photos & voice notes\n• Basic interest matching")
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.premiumTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(strings.premiumPrice, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                    Text("• Advanced matching preferences & priority queue\n• Country & Gender preference filters\n• Ad-free experience\n• Exclusive animated avatars\n• Extended mutual reconnect history")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Current status: ${subscription?.plan ?: "free"} (${subscription?.status ?: "inactive"}). " +
                            "Payments are disabled during initial development; upgrades require verified Razorpay or Google Play Billing server confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text("Billing Disabled in Dev Preview")
                    }
                }
            }
        }
    }
}
