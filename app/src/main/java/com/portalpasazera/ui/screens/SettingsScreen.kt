package com.portalpasazera.ui.screens

import com.portalpasazera.ui.components.PortalCard
import androidx.compose.material.icons.rounded.Settings as HeadingIcon
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.DirectionsRailway
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.annotation.StringRes
import androidx.core.content.pm.PackageInfoCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.portalpasazera.BuildConfig
import com.portalpasazera.R
import com.portalpasazera.data.AppLanguage
import com.portalpasazera.data.CompanyInfo
import com.portalpasazera.data.CompanyRules
import com.portalpasazera.data.MockData
import com.portalpasazera.data.DesignStyle
import com.portalpasazera.data.SettingsRepository
import com.portalpasazera.data.ThemeMode
import com.portalpasazera.ui.theme.PortalTheme
import com.portalpasazera.ui.theme.swatch

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: SettingsRepository,
    modifier: Modifier = Modifier
) {
    val themeMode by settings.themeMode.collectAsStateWithLifecycle()
    val accent by settings.accent.collectAsStateWithLifecycle()
    val designStyle by settings.designStyle.collectAsStateWithLifecycle()
    val language by settings.language.collectAsStateWithLifecycle()
    val nameFirst by settings.nameFirst.collectAsStateWithLifecycle()
    val groupIntercity by settings.groupIntercity.collectAsStateWithLifecycle()
    val splitIntercity by settings.splitIntercity.collectAsStateWithLifecycle()
    val visibleCompanies by settings.visibleCompanies.collectAsStateWithLifecycle()
    val companyLimit by settings.companyLimit.collectAsStateWithLifecycle()
    val companies = remember(groupIntercity, splitIntercity) {
        CompanyRules.knownCompanies(MockData.carriers, groupIntercity, splitIntercity)
    }
    val glassNotice by settings.glassCrashNotice.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val touch = com.portalpasazera.ui.rememberTouch()
    val vision = com.portalpasazera.ui.LocalVision.current
    val versionInfo = remember(context) { versionInfo(context) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = com.portalpasazera.ui.components.Grid.listEnd)
    ) {
        item {
            com.portalpasazera.ui.components.PageHeading(Icons.Rounded.HeadingIcon,
                R.string.settings_title, R.string.settings_headline, R.string.settings_subtitle)
        }

        if (glassNotice) {
            item {
                PortalCard(subdued = true,
                    modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    tint = PortalTheme.status.delayBg
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = PortalTheme.status.delay,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.settings_glass_notice_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = PortalTheme.status.delay
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.settings_glass_notice_message),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(onClick = { settings.dismissGlassCrashNotice() }) {
                            Text(stringResource(R.string.common_dismiss))
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionLabel(stringResource(R.string.settings_appearance))
            PortalCard(subdued = true,
                modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge),
                shape = RoundedCornerShape(20.dp)
            ) {
                SettingsOptionRow(
                    icon = Icons.Rounded.LightMode,
                    title = stringResource(R.string.settings_theme_light),
                    selected = themeMode == ThemeMode.LIGHT,
                    onClick = { settings.setThemeMode(ThemeMode.LIGHT) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsOptionRow(
                    icon = Icons.Rounded.DarkMode,
                    title = stringResource(R.string.settings_theme_dark),
                    selected = themeMode == ThemeMode.DARK,
                    onClick = { settings.setThemeMode(ThemeMode.DARK) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsOptionRow(
                    icon = Icons.Rounded.SettingsBrightness,
                    title = stringResource(R.string.settings_theme_system),
                    selected = themeMode == ThemeMode.SYSTEM,
                    onClick = { settings.setThemeMode(ThemeMode.SYSTEM) }
                )
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            com.portalpasazera.ui.VisionControls(settings, designStyle == DesignStyle.LIQUID_GLASS)
            Spacer(Modifier.height(20.dp))
            SettingsSectionLabel(stringResource(R.string.settings_accent))
            PortalCard(subdued = true,modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge)) {
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = com.portalpasazera.ui.components.Grid.edge, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    com.portalpasazera.data.AccentColor.entries.forEach { color ->
                        val label = stringResource(when (color) {
                            com.portalpasazera.data.AccentColor.CYAN -> R.string.accent_cyan
                            com.portalpasazera.data.AccentColor.GREEN -> R.string.accent_green
                            com.portalpasazera.data.AccentColor.VIOLET -> R.string.accent_violet
                            com.portalpasazera.data.AccentColor.BLUE -> R.string.accent_blue
                            com.portalpasazera.data.AccentColor.AMBER -> R.string.accent_amber
                            com.portalpasazera.data.AccentColor.ROSE -> R.string.accent_rose
                        })
                        androidx.compose.material3.FilterChip(
                            selected = vision.hex.isEmpty() && accent == color,
                            onClick = { touch(); vision.hex = ""; settings.setAccent(color) },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(label, modifier = Modifier.padding(start = 4.dp, end = 2.dp)) },
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                containerColor = if (com.portalpasazera.ui.theme.PortalTheme.isDark)
                                    androidx.compose.ui.graphics.Color(0xFF13191E)
                                else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.78f),
                                selectedContainerColor = color.swatch().copy(alpha =
                                    if (com.portalpasazera.ui.theme.PortalTheme.isDark) 0.32f else 0.27f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = if (vision.hex.isEmpty() && accent == color) null else androidx.compose.foundation.BorderStroke(
                                0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            ),
                            leadingIcon = {
                                Box(Modifier.size(18.dp).background(color.swatch(), androidx.compose.foundation.shape.CircleShape))
                            }
                        )
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(20.dp))
            SettingsSectionLabel(stringResource(R.string.settings_trains_section))
            PortalCard(subdued = true,
                modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge),
                shape = RoundedCornerShape(20.dp)
            ) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.SortByAlpha,
                    title = stringResource(R.string.settings_name_first),
                    subtitle = stringResource(R.string.settings_name_first_desc),
                    checked = nameFirst,
                    onCheckedChange = settings::setNameFirst
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    icon = Icons.Rounded.DirectionsRailway,
                    title = stringResource(R.string.settings_group_intercity),
                    subtitle = stringResource(R.string.settings_group_intercity_desc),
                    checked = groupIntercity,
                    onCheckedChange = settings::setGroupIntercity
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    icon = Icons.Rounded.Category,
                    title = stringResource(R.string.settings_split_intercity),
                    subtitle = stringResource(R.string.settings_split_intercity_desc),
                    checked = splitIntercity,
                    enabled = groupIntercity,
                    onCheckedChange = settings::setSplitIntercity
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CompanyLimitSelector(
                    limit = companyLimit,
                    onLimitChange = { touch(); settings.setCompanyLimit(it) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                VisibleCompaniesSelector(
                    companies = companies,
                    visible = visibleCompanies,
                    onToggle = { company ->
                        touch()
                        val all = companies.map { it.id }.toSet()
                        val current = visibleCompanies.ifEmpty { all }
                        val next = if (company.id in current) current - company.id else current + company.id
                        settings.setVisibleCompanies(if (next == all) emptySet() else next)
                    },
                    onShowAll = { settings.setVisibleCompanies(emptySet()) },
                    onReset = {
                        settings.setCompanyLimit(0)
                        settings.setVisibleCompanies(emptySet())
                    }
                )
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            SettingsSectionLabel(stringResource(R.string.settings_language))
            PortalCard(subdued = true,
                modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge),
                shape = RoundedCornerShape(20.dp)
            ) {
                SettingsOptionRow(
                    title = stringResource(R.string.settings_language_en),
                    selected = language == AppLanguage.EN,
                    onClick = { applyLanguage(settings, AppLanguage.EN, context) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsOptionRow(
                    title = stringResource(R.string.settings_language_pl),
                    selected = language == AppLanguage.PL,
                    onClick = { applyLanguage(settings, AppLanguage.PL, context) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsOptionRow(
                    title = stringResource(R.string.settings_language_ru),
                    selected = language == AppLanguage.RU,
                    onClick = { applyLanguage(settings, AppLanguage.RU, context) }
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settings_saved_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }

        item {
            Spacer(Modifier.height(20.dp))
            SettingsSectionLabel(stringResource(R.string.settings_data_source))
            PortalCard(subdued = true,
                modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Cloud,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.settings_data_source),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (BuildConfig.SCHEDULE_API_BASE_URL.isBlank()) {
                            stringResource(R.string.settings_data_source_not_configured)
                        } else {
                            stringResource(R.string.settings_data_source_configured, BuildConfig.SCHEDULE_API_BASE_URL)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.settings_data_source_adapter, BuildConfig.SCHEDULE_API_ADAPTER),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.settings_data_source_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            SettingsSectionLabel(stringResource(R.string.settings_about))
            PortalCard(subdued = true,
                modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.DirectionsRailway,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.settings_about_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton({
                        val report="Portal 4u "+versionInfo.first+" ("+versionInfo.second+")"+
                            "\nAndroid API "+android.os.Build.VERSION.SDK_INT+" · "+android.os.Build.SUPPORTED_ABIS.firstOrNull()+
                            "\nLocale "+context.resources.configuration.locales[0].language+
                            "\nDisplay "+context.resources.configuration.screenWidthDp+" × "+context.resources.configuration.screenHeightDp+" dp"
                        runCatching { context.startActivity(android.content.Intent.createChooser(
                            android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(android.content.Intent.EXTRA_TEXT,report),null)) }
                    }) { Text(stringResource(R.string.pulse_report)) }
                    TextButton({
                        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://github.com/smothhg-ux/Portal_4u_android/releases/latest"))) }
                    }) { Text(stringResource(R.string.pulse_updates)) }
                    Text(
                        stringResource(R.string.settings_version, versionInfo.first, versionInfo.second),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            SettingsSectionLabel(stringResource(R.string.settings_changelog))
            PortalCard(subdued = true,
                modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    changelog.forEachIndexed { index, entry ->
                        if (index > 0) {
                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(14.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "v${entry.version}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(entry.title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        entry.items.forEach { itemRes ->
                            Row(modifier = Modifier.padding(vertical = 1.dp)) {
                                Text(
                                    "•",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stringResource(itemRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge, vertical = 8.dp)
    )
}

@Composable
private fun SettingsOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    subtitle: String? = null
) {
    val touch = com.portalpasazera.ui.rememberTouch()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.09f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable { touch(); onClick() }
            .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        RadioButton(selected = selected, onClick = null)
    }
}

private fun applyLanguage(settings: SettingsRepository, language: AppLanguage, context: Context) {
    settings.setLanguage(language)

}

private data class ChangelogEntry(
    val version: String,
    @StringRes val title: Int,
    val items: List<Int>
)

private val changelog = listOf(
    ChangelogEntry("3.0.0", R.string.vision_news, listOf(R.string.pulse_news)),
    ChangelogEntry("2.2.0", R.string.vision_news, listOf(R.string.ex_news)),
    ChangelogEntry("2.1.1", R.string.vision_haptic, listOf(R.string.patch_211)),
    ChangelogEntry("2.1.0", R.string.vision_news, listOf(R.string.vision_note)),
    ChangelogEntry("2.0.0", R.string.radar_title, listOf(
        R.string.v2_layers, R.string.v2_radar, R.string.v2_collection
    )),
    ChangelogEntry(
        "1.2.0",
        R.string.changelog_120_title,
        listOf(
            R.string.changelog_120_item_1,
            R.string.changelog_120_item_2,
            R.string.changelog_120_item_3,
            R.string.changelog_120_item_4
        )
    ),
    ChangelogEntry(
        "1.1.0",
        R.string.changelog_110_title,
        listOf(
            R.string.changelog_110_item_1,
            R.string.changelog_110_item_2,
            R.string.changelog_110_item_3
        )
    ),
    ChangelogEntry(
        "1.0.0",
        R.string.changelog_100_title,
        listOf(
            R.string.changelog_100_item_1,
            R.string.changelog_100_item_2
        )
    )
)

/** Version name and code straight from the installed package, never hardcoded. */
@Suppress("DEPRECATION")
private fun versionInfo(context: Context): Pair<String, Long> =
    runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        (info.versionName ?: "1.0.0") to PackageInfoCompat.getLongVersionCode(info)
    }.getOrDefault("1.0.0" to 0L)

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val touch = com.portalpasazera.ui.rememberTouch()
    val change: (Boolean) -> Unit = { touch(); onCheckedChange(it) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { change(!checked) }
            .padding(horizontal = com.portalpasazera.ui.components.Grid.edge, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) {
                if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            },
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.5f)
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f)
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = if (enabled) change else null, enabled = enabled)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CompanyLimitSelector(limit: Int, onLimitChange: (Int) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.FilterList,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.settings_company_limit), style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(0, 3, 5, 10, 20).forEach { value ->
                FilterChip(
                    selected = limit == value,
                    onClick = { onLimitChange(value) },
                    label = {
                        Text(
                            if (value == 0) {
                                stringResource(R.string.settings_company_limit_none)
                            } else {
                                value.toString()
                            }
                        )
                    },
                    shape = RoundedCornerShape(999.dp)
                )
            }
        }
    }
}

@Composable
private fun VisibleCompaniesSelector(
    companies: List<CompanyInfo>,
    visible: Set<String>,
    onToggle: (CompanyInfo) -> Unit,
    onShowAll: () -> Unit,
    onReset: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Business,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.settings_visible_companies),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onShowAll) { Text(stringResource(R.string.common_all)) }
            TextButton(onClick = onReset) { Text(stringResource(R.string.settings_companies_reset)) }
        }
        companies.forEach { company ->
            val checked = visible.isEmpty() || company.id in visible
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(company) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = checked, onCheckedChange = { onToggle(company) })
                Spacer(Modifier.width(4.dp))
                Text(company.label, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
