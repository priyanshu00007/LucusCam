package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.state.ActivePanel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.ShutterGold
import com.example.ui.theme.SilverLabel

val CAMERA_SHEET_TABS: List<ActivePanel> = listOf(
    ActivePanel.FILTERS,
    ActivePanel.ADJUSTMENTS,
    ActivePanel.PRO_DIALS,
    ActivePanel.PORTRAIT,
    ActivePanel.SETTINGS,
    ActivePanel.EXPORT
)

private val TAB_LABELS: Map<ActivePanel, String> = mapOf(
    ActivePanel.FILTERS to "FILTERS",
    ActivePanel.ADJUSTMENTS to "TUNE",
    ActivePanel.PRO_DIALS to "MANUAL",
    ActivePanel.PORTRAIT to "PORTRAIT",
    ActivePanel.SETTINGS to "SETTINGS",
    ActivePanel.EXPORT to "EXPORT"
)

/** Single tabbed sheet that hosts all camera tool panels. */
@Composable
fun CameraToolSheet(
    selectedTab: ActivePanel,
    onSelectTab: (ActivePanel) -> Unit,
    onImportPhoto: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (ActivePanel) -> Unit
) {
    Surface(
        color = CharcoalSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(HairlineBorder)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(CAMERA_SHEET_TABS) { tab ->
                        val active = tab == selectedTab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectTab(tab) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("sheet_tab_${tab.name.lowercase()}")
                        ) {
                            Text(
                                text = TAB_LABELS[tab] ?: tab.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ShutterGold else SilverLabel,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .height(2.dp)
                                    .fillMaxWidth()
                                    .background(if (active) ShutterGold else Color.Transparent, CircleShape)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onImportPhoto,
                    modifier = Modifier.size(40.dp).testTag("import_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = "Import photo into editor",
                        tint = IvoryWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(40.dp).testTag("sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close tool panel",
                        tint = IvoryWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(thickness = 0.6.dp, color = HairlineBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    content(selectedTab)
                }
            }
        }
    }
}
