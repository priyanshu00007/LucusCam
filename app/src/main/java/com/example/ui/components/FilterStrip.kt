package com.example.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.filters.CameraFilter
import com.example.data.filters.FilterCatalog
import com.example.data.model.CustomRecipe
import com.example.data.model.FilterCategory
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShutterGold
import com.example.ui.theme.SilverLabel
import kotlin.math.roundToInt

/**
 * Zero-lag category-tabbed filter carousel with live thumbnail previews, intensity slider,
 * Auto-HDR toggle, and custom recipe saving.
 */
@Composable
fun FilterStripPanel(
    selectedCategory: FilterCategory,
    activeFilter: CameraFilter,
    intensity: Float,
    autoEnhanceHdr: Boolean,
    customRecipes: List<CustomRecipe>,
    onSelectCategory: (FilterCategory) -> Unit,
    onSelectFilter: (CameraFilter) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onToggleAutoHdr: (() -> Unit)? = null,
    onSaveRecipe: ((String) -> Unit)? = null,
    onApplyRecipe: ((CustomRecipe) -> Unit)? = null,
    onDeleteRecipe: ((CustomRecipe) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showSaveDialog by remember { mutableStateOf(false) }

    val displayedFilters = remember(selectedCategory) {
        when (selectedCategory) {
            FilterCategory.ALL -> FilterCatalog.allFilters
            FilterCategory.CUSTOM -> emptyList()
            else -> FilterCatalog.allFilters.filter { it.category == selectedCategory }
        }
    }

    Surface(
        color = CharcoalSurface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
    ) {
        Column(modifier = Modifier.padding(top = 10.dp, bottom = 10.dp)) {
            // Header: HDR+ shortcut + Intensity + Save Recipe
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                if (onToggleAutoHdr != null) {
                    Surface(
                        color = if (autoEnhanceHdr) ShutterGold else GraphiteElevated,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onToggleAutoHdr)
                            .testTag("auto_hdr_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Smart HDR",
                                tint = if (autoEnhanceHdr) ObsidianBlack else ShutterGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "HDR+",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (autoEnhanceHdr) ObsidianBlack else IvoryWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                }

                // Intensity Slider
                Text(
                    text = "${(intensity * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = ShutterGold,
                    modifier = Modifier.width(34.dp)
                )
                Slider(
                    value = intensity,
                    onValueChange = onIntensityChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = ShutterGold,
                        activeTrackColor = ShutterGold,
                        inactiveTrackColor = HairlineBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("filter_intensity_slider")
                )

                if (onSaveRecipe != null) {
                    IconButton(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.testTag("save_recipe_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Save custom filter recipe",
                            tint = ShutterGold
                        )
                    }
                }
            }

            // Category Tabs
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                items(FilterCategory.entries) { cat ->
                    val selected = cat == selectedCategory
                    Surface(
                        color = if (selected) IvoryWhite else Color.Transparent,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .border(
                                width = 0.7.dp,
                                color = if (selected) IvoryWhite else HairlineBorder,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .clickable { onSelectCategory(cat) }
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ObsidianBlack else SilverLabel,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Filter Thumbnails or Custom Recipes
            if (selectedCategory == FilterCategory.CUSTOM) {
                if (customRecipes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tap + above to save your filter & tone mix as a reusable recipe.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSteel
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(customRecipes, key = { it.id }) { recipe ->
                            val baseFilter = FilterCatalog.findById(recipe.baseFilterId)
                            FilterThumbnailCard(
                                name = recipe.name,
                                tag = "MIX",
                                matrixValues = baseFilter.matrix,
                                isSelected = activeFilter.id == recipe.baseFilterId,
                                onClick = { onApplyRecipe?.invoke(recipe) },
                                onDelete = if (onDeleteRecipe != null) {
                                    { onDeleteRecipe(recipe) }
                                } else null
                            )
                        }
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayedFilters, key = { it.id }) { filter ->
                        FilterThumbnailCard(
                            name = filter.name,
                            tag = filter.tag,
                            matrixValues = filter.matrix,
                            isSelected = activeFilter.id == filter.id,
                            onClick = { onSelectFilter(filter) }
                        )
                    }
                }
            }
        }
    }

    if (showSaveDialog && onSaveRecipe != null) {
        var recipeName by remember { mutableStateOf("${activeFilter.name} Look") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = GraphiteElevated,
            title = { Text("Save Filter Recipe", color = IvoryWhite) },
            text = {
                OutlinedTextField(
                    value = recipeName,
                    onValueChange = { recipeName = it },
                    label = { Text("Recipe Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("recipe_name_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveRecipe(recipeName)
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("confirm_save_recipe_button")
                ) {
                    Text("Save", color = ShutterGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel", color = SilverLabel)
                }
            }
        )
    }
}

@Composable
private fun FilterThumbnailCard(
    name: String,
    tag: String,
    matrixValues: FloatArray,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colorFilter = remember(matrixValues) {
        ColorFilter.colorMatrix(ComposeColorMatrix(matrixValues))
    }
    val context = LocalContext.current
    val thumbRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_filter_sample_1798139342628)
            .size(160, 160)
            .crossfade(false)
            .build()
    }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_filter_sample_1798139342628)
    } else null

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .clickable(onClick = onClick)
            .testTag("filter_card_${name.lowercase().replace(" ", "_")}")
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (isSelected) 2.dp else 0.7.dp,
                    color = if (isSelected) ShutterGold else HairlineBorder,
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            AsyncImage(
                model = thumbRequest,
                contentDescription = "$name filter preview",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
            // Corner tag badge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .background(ObsidianBlack.copy(alpha = 0.72f), RoundedCornerShape(topEnd = 6.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) ShutterGold else IvoryWhite,
                    fontWeight = FontWeight.Bold
                )
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Delete recipe",
                        tint = IvoryWhite,
                        modifier = Modifier
                            .size(16.dp)
                            .background(ObsidianBlack.copy(alpha = 0.75f), RoundedCornerShape(999.dp))
                            .padding(2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) ShutterGold else SilverLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
