package com.example.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.settings.domain.AssetManagerLicenseReader
import com.example.settings.domain.LicenseReader
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    licenseReader: LicenseReader? = null
) {
    val context = LocalContext.current
    val reader = licenseReader ?: remember { AssetManagerLicenseReader(context) }
    val bodyHighlighterLicense = remember { reader.readLicenseText("licenses/body-highlighter-LICENSE.txt") ?: "" }
    val apacheLicense = remember { reader.readLicenseText("licenses/apache-2.0-LICENSE.txt") ?: "" }
    val spaceGroteskLicense = remember { reader.readLicenseText("licenses/OFL_SpaceGrotesk.txt") ?: "" }
    val commissionerLicense = remember { reader.readLicenseText("licenses/OFL_Commissioner.txt") ?: "" }
    val spaceMonoLicense = remember { reader.readLicenseText("licenses/OFL_SpaceMono.txt") ?: "" }
    val notoSansArabicLicense = remember { reader.readLicenseText("licenses/OFL_NotoSansArabic.txt") ?: "" }
    val personalUseContact = stringResource(R.string.personal_use_contact_info)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_licenses), style = leafPick(LocalTextStyle.current) { MaterialTheme.typography.headlineSmall }) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("licenses_back_button")
                    ) {
                        LeafNavIconBox {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                colors = leafPick(TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)) { leafTopBarColors() },
                modifier = Modifier.leafTopBarBorder()
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("licenses_screen")
        ) {
            // Personal-Use Notice Card (Top)
            Card(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation()) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_card_personal_use")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.title_personal_use_notice),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.personal_use_notice_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (personalUseContact.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = personalUseContact,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // USDA FoodData Central Card
            Card(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation()) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_card_usda")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.license_usda_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.license_usda_author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.license_usda_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // free-exercise-db Card
            Card(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation()) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_card_free_exercise")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.license_free_exercise_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.license_free_exercise_author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.license_free_exercise_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Exercise Media (GIF/MP4 set) Card
            Card(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation()) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_card_gym_visual")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.license_gym_visual_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.license_gym_visual_author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.exercise_detail_footer_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.license_gym_visual_attribution),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Open-Source Libraries Card (Apache 2.0)
            Card(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation()) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_card_libraries")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.license_libraries_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.license_libraries_author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.license_libraries_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (apacheLicense.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = apacheLicense,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) { MaterialTheme.colorScheme.surfaceContainerLow },
                                    leafPick(RoundedCornerShape(8.dp)) { leafButtonShape() }
                                )
                                .padding(12.dp)
                                .testTag("license_text_apache")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Body Highlighter Card
            Card(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation()) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_card_body_highlighter")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.license_body_highlighter_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.license_body_highlighter_author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = bodyHighlighterLicense,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) { MaterialTheme.colorScheme.surfaceContainerLow },
                                leafPick(RoundedCornerShape(8.dp)) { leafButtonShape() }
                            )
                            .padding(12.dp)
                            .testTag("license_text_body_highlighter")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Open Food Facts Card
            Card(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation()) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_card_open_food_facts")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.license_open_food_facts_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.license_open_food_facts_author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.license_open_food_facts_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) { MaterialTheme.colorScheme.surfaceContainerLow },
                                leafPick(RoundedCornerShape(8.dp)) { leafButtonShape() }
                            )
                            .padding(12.dp)
                            .testTag("license_text_open_food_facts")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Z-Anatomy Card
            Card(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                elevation = leafPick(CardDefaults.cardElevation()) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_card_muscles_3d")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.license_muscles_3d_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.license_muscles_3d_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) { MaterialTheme.colorScheme.surfaceContainerLow },
                                leafPick(RoundedCornerShape(8.dp)) { leafButtonShape() }
                            )
                            .padding(12.dp)
                            .testTag("license_text_muscles_3d")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.license_muscles_info_attribution),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("license_text_muscles_info_attribution")
                    )
                }
            }

            FontLicenseCard(
                fontName = stringResource(R.string.license_font_space_grotesk_name),
                licenseText = spaceGroteskLicense,
                cardTag = "license_card_font_space_grotesk",
                textTag = "license_text_font_space_grotesk"
            )
            FontLicenseCard(
                fontName = stringResource(R.string.license_font_commissioner_name),
                licenseText = commissionerLicense,
                cardTag = "license_card_font_commissioner",
                textTag = "license_text_font_commissioner"
            )
            FontLicenseCard(
                fontName = stringResource(R.string.license_font_space_mono_name),
                licenseText = spaceMonoLicense,
                cardTag = "license_card_font_space_mono",
                textTag = "license_text_font_space_mono"
            )
            FontLicenseCard(
                fontName = stringResource(R.string.license_font_noto_sans_arabic_name),
                licenseText = notoSansArabicLicense,
                cardTag = "license_card_font_noto_sans_arabic",
                textTag = "license_text_font_noto_sans_arabic"
            )
        }
    }
}

@Composable
private fun FontLicenseCard(fontName: String, licenseText: String, cardTag: String, textTag: String) {
    Spacer(modifier = Modifier.height(16.dp))
    Card(
        shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = leafPick<BorderStroke?>(null) { leafCardBorder() },
        elevation = leafPick(CardDefaults.cardElevation()) { CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation) },
        modifier = Modifier.fillMaxWidth().testTag(cardTag)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = fontName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.license_ofl_1_1),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (licenseText.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = licenseText,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) { MaterialTheme.colorScheme.surfaceContainerLow },
                            leafPick(RoundedCornerShape(8.dp)) { leafButtonShape() }
                        )
                        .padding(12.dp)
                        .testTag(textTag)
                )
            }
        }
    }
}
