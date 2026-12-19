package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.billing.BillingManager
import com.example.billing.BillingUiState
import com.example.data.local.UserSettings
import com.example.i18n.LocalAppStrings
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PillChip
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.LocalExtendedColors

@Composable
fun PremiumScreen(
    settings: UserSettings,
    billingState: BillingUiState,
    onSelectMonthly: (Activity) -> Unit,
    onSelectYearly: (Activity) -> Unit,
    onRestorePurchases: () -> Unit,
    onToggleDevProMode: (Boolean) -> Unit,
    onSelectAccentTheme: (AccentTheme) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val strings = LocalAppStrings.current
    val ext = LocalExtendedColors.current

    val monthlyPrice = billingState.availableProducts
        .firstOrNull { it.productId == BillingManager.PRODUCT_PRO_MONTHLY }
        ?.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
        ?: "$4.99 / mo"

    val yearlyPrice = billingState.availableProducts
        .firstOrNull { it.productId == BillingManager.PRODUCT_PRO_YEARLY }
        ?.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
        ?: "$29.99 / yr"

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.premiumTitle, style = MaterialTheme.typography.headlineLarge)
                    PillChip(
                        label = if (settings.isProUnlocked) "PRO ACTIVE" else "FREE PLAN",
                        icon = Icons.Rounded.WorkspacePremium,
                        containerColor = if (settings.isProUnlocked) ext.success.copy(alpha = 0.22f) else ext.accentPrimary.copy(alpha = 0.2f),
                        contentColor = if (settings.isProUnlocked) ext.success else ext.accentSecondary
                    )
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_premium_badge),
                            contentDescription = "Kishan Alarm Pro badge",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(175.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                        Text(
                            text = "Master Every Morning",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Unlock Photo Match, Memory Matrix, Pro Cosmic Themes, Deep Sleep Analytics, and Ambient Soundscapes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Plan Comparison
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Free vs Pro", style = MaterialTheme.typography.titleLarge)
                        FeatureCompareRow("Unlimited Smart Alarms + Strict Ringing", free = true, pro = true)
                        FeatureCompareRow("Camera Push-ups, Sapata, Running & Squats", free = true, pro = true)
                        FeatureCompareRow("Barcode, Math, Typing, Walking & Shake", free = true, pro = true)
                        FeatureCompareRow("Photo Match & Memory Matrix Missions", free = false, pro = true)
                        FeatureCompareRow("Pro Neon, Emerald, Solar & Gold Themes", free = false, pro = true)
                        FeatureCompareRow("Deep Sleep Stats & Cosmic Soundscapes", free = false, pro = true)
                    }
                }
            }

            // Google Play Billing Actions
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Google Play Subscriptions", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = billingState.statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        GradientButton(
                            text = "Subscribe Yearly ($yearlyPrice • Best Value)",
                            icon = Icons.Rounded.AutoAwesome,
                            tag = "subscribe_yearly_btn",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { activity?.let(onSelectYearly) }
                        )

                        OutlinedButton(
                            onClick = { activity?.let(onSelectMonthly) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("subscribe_monthly_btn")
                        ) {
                            Text("Subscribe Monthly ($monthlyPrice)")
                        }

                        OutlinedButton(
                            onClick = onRestorePurchases,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("restore_purchases_btn")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Restore Purchases")
                        }
                    }
                }
            }

            // Pro Themes Picker
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = ext.accentSecondary)
                            Text("Accent Themes", style = MaterialTheme.typography.titleLarge)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AccentTheme.entries.take(2).forEach { theme ->
                                ThemeChip(
                                    theme = theme,
                                    selected = settings.accentTheme == theme,
                                    unlocked = !theme.isProOnly || settings.isProUnlocked,
                                    onClick = { onSelectAccentTheme(theme) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AccentTheme.entries.drop(2).forEach { theme ->
                                ThemeChip(
                                    theme = theme,
                                    selected = settings.accentTheme == theme,
                                    unlocked = !theme.isProOnly || settings.isProUnlocked,
                                    onClick = { onSelectAccentTheme(theme) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Development-Only Premium Testing Mode
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeveloperMode,
                                contentDescription = null,
                                tint = ext.warning
                            )
                            Column {
                                Text(
                                    text = "Developer Testing Mode",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Simulate Pro entitlement locally without Play Console billing",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.isProDevMode,
                            onCheckedChange = onToggleDevProMode,
                            modifier = Modifier.testTag("pro_dev_mode_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeChip(
    theme: AccentTheme,
    selected: Boolean,
    unlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = { if (unlocked) onClick() },
        enabled = unlocked,
        label = { Text(if (unlocked) theme.displayName else "${theme.displayName} (Pro)") },
        modifier = modifier
    )
}

@Composable
private fun FeatureCompareRow(title: String, free: Boolean, pro: Boolean) {
    val ext = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (free) "Free" else "—",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = if (pro) "Included in Pro" else "Not included",
                tint = ext.success,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
