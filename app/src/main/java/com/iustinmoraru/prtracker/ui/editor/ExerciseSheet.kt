package com.iustinmoraru.prtracker.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.library.LibraryExercise
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.ExerciseCategory
import com.iustinmoraru.prtracker.domain.validation.WorkoutValidator
import com.iustinmoraru.prtracker.ui.common.Format
import com.iustinmoraru.prtracker.ui.components.AppTextField
import com.iustinmoraru.prtracker.ui.components.Counter
import com.iustinmoraru.prtracker.ui.components.ErrorMessage
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.IconSquareButton
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.components.PrimaryButton
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.workout.style
import java.util.Locale

private const val WEIGHT_STEP = 2.5
private const val MAX_WEIGHT = 500.0

/** How many exercises of a category are listed before the "Show more" button. */
private const val COLLAPSED_COUNT = 4

/**
 * Bottom sheet for adding an exercise (or editing one, when [initial] is set).
 *
 * Exercises are grouped by category (Forță, Priză, Cardio). Typing a new name creates a custom
 * exercise in the selected category, with that category's icon; the caller stores it so it
 * appears in the list (under the same tab) next time.
 * Cardio exercises have no sets or weight (duration and distance are logged in the workout).
 * A long press on a custom exercise offers to remove it from the list ([onDeleteCustom]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseSheet(
    initial: Exercise?,
    library: List<LibraryExercise>,
    onDismiss: () -> Unit,
    onSave: (Exercise) -> Unit,
    onDeleteCustom: ((LibraryExercise) -> Unit)? = null,
) {
    val colors = PrTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val categories = ExerciseCategory.selectable

    val initialKey = initial?.name?.trim()?.lowercase(Locale.ROOT)
    val initialInLibrary = initialKey != null && library.any { it.key == initialKey }
    var categoryIndex by rememberSaveable {
        mutableIntStateOf(initial?.category?.let { categories.indexOf(it) }?.takeIf { it >= 0 } ?: 0)
    }
    var selectedName by rememberSaveable { mutableStateOf(if (initialInLibrary) initial?.name else null) }
    var customName by rememberSaveable { mutableStateOf(if (initial != null && !initialInLibrary) initial.name else "") }
    var sets by rememberSaveable { mutableIntStateOf(initial?.sets?.coerceAtLeast(1) ?: 3) }
    var weight by rememberSaveable { mutableDoubleStateOf(initial?.weightKg ?: 0.0) }
    var showError by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<LibraryExercise?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }

    val category = categories[categoryIndex]
    val allItems = library.filter { it.category == category }
    // Only the first few exercises are listed until "Show more" is pressed. The selected one is
    // always kept visible, even when it sits further down the list.
    val items = if (showAll || allItems.size <= COLLAPSED_COUNT) {
        allItems
    } else {
        val head = allItems.take(COLLAPSED_COUNT)
        val selected = allItems.firstOrNull { it.name == selectedName }
        if (selected == null || selected in head) head else head + selected
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheet,
        contentColor = colors.textPrimary,
    ) {
        // Full height: switching to a category with fewer exercises must not make the sheet
        // shrink and jump down; it always stays anchored at the top.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Eyebrow(stringResource(R.string.sheet_eyebrow))
                    Text(
                        stringResource(if (initial == null) R.string.sheet_title_add else R.string.sheet_title_edit),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                }
                IconSquareButton(Icons.Rounded.Close, stringResource(R.string.action_close), onDismiss)
            }

            // Category tabs.
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEachIndexed { index, item ->
                    CategoryChip(
                        category = item,
                        selected = index == categoryIndex,
                        onClick = {
                            categoryIndex = index
                            selectedName = null
                            showAll = false
                            showError = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Two-column grid of the category's exercises (plain Rows: the sheet already scrolls).
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { item ->
                            LibraryCard(
                                item = item,
                                selected = item.name == selectedName && customName.isBlank(),
                                onClick = {
                                    selectedName = item.name
                                    customName = ""
                                    if (item.defaultWeightKg > 0 && initial == null) weight = item.defaultWeightKg
                                    showError = false
                                },
                                onLongClick = if (item.isCustom && onDeleteCustom != null) {
                                    { pendingDelete = item }
                                } else {
                                    null
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (allItems.size > COLLAPSED_COUNT) {
                TextButton(
                    onClick = { showAll = !showAll },
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                ) {
                    Text(
                        text = if (showAll) {
                            stringResource(R.string.home_history_show_less)
                        } else {
                            stringResource(R.string.home_history_show_more, allItems.size - items.size)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentText,
                    )
                    Icon(
                        imageVector = if (showAll) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = colors.accentText,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            AppTextField(
                label = stringResource(R.string.sheet_custom_name, stringResource(category.style.label)),
                value = customName,
                onValueChange = {
                    customName = it.take(40)
                    showError = false
                },
                placeholder = stringResource(R.string.sheet_custom_placeholder),
                // The new exercise gets the icon of the selected tab; it changes with the tab.
                leadingIcon = {
                    IconTile(
                        icon = category.style.icon,
                        background = category.style.background,
                        tint = category.style.content,
                        size = 30.dp,
                        iconSize = 16.dp,
                        cornerRadius = 9.dp,
                    )
                },
            )

            Spacer(Modifier.height(14.dp))
            if (category == ExerciseCategory.CARDIO) {
                Text(stringResource(R.string.sheet_cardio_hint), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            } else {
                // Only the number of sets and the weight are chosen here; the reps of every set
                // are typed in during the workout.
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Counter(
                        label = stringResource(R.string.sheet_sets),
                        value = sets.toString(),
                        icon = Icons.Rounded.Layers,
                        onDecrement = { sets = (sets - 1).coerceAtLeast(1) },
                        onIncrement = { sets = (sets + 1).coerceAtMost(20) },
                        modifier = Modifier.weight(1f),
                    )
                    Counter(
                        label = stringResource(R.string.sheet_weight),
                        value = stringResource(R.string.weight_kg, Format.weight(weight)),
                        icon = Icons.Rounded.Scale,
                        onDecrement = { weight = (weight - WEIGHT_STEP).coerceAtLeast(0.0) },
                        onIncrement = { weight = (weight + WEIGHT_STEP).coerceAtMost(MAX_WEIGHT) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    stringResource(R.string.sheet_reps_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            if (showError) {
                Spacer(Modifier.height(12.dp))
                ErrorMessage(stringResource(R.string.error_exercise_name))
            }

            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = stringResource(if (initial == null) R.string.sheet_submit_add else R.string.sheet_submit_edit),
                trailingIcon = if (initial == null) Icons.Rounded.Add else Icons.Rounded.Check,
                onClick = {
                    val name = customName.trim().ifEmpty { selectedName.orEmpty() }
                    if (!WorkoutValidator.isValidExerciseName(name)) {
                        showError = true
                    } else {
                        val isCardio = category == ExerciseCategory.CARDIO
                        val finalSets = if (isCardio) 1 else sets
                        val finalWeight = if (isCardio) 0.0 else weight
                        val base = initial ?: Exercise(name = name, category = category, sets = finalSets, reps = 0, weightKg = finalWeight)
                        // A new target weight replaces the weights remembered from the last session.
                        val entries = if (finalWeight == base.weightKg) base.setEntries else emptyList()
                        onSave(base.copy(name = name, category = category, sets = finalSets, weightKg = finalWeight, setEntries = entries))
                    }
                },
            )
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.sheet_delete_custom_title)) },
            text = { Text(stringResource(R.string.sheet_delete_custom_message, item.name)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    if (selectedName == item.name) selectedName = null
                    onDeleteCustom?.invoke(item)
                }) { Text(stringResource(R.string.action_delete), color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.action_cancel), color = colors.textPrimary) }
            },
            containerColor = colors.sheet,
        )
    }
}

@Composable
private fun CategoryChip(category: ExerciseCategory, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PrTheme.colors
    val style = category.style
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) style.background else colors.card)
            .border(1.dp, if (selected) style.background else colors.border, shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (selected) style.content else colors.textSecondary
        Icon(style.icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(stringResource(style.label), style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryCard(
    item: LibraryExercise,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = PrTheme.colors
    val style = item.category.style
    val shape = RoundedCornerShape(17.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.accent.copy(alpha = 0.06f) else colors.card)
            .border(1.dp, if (selected) colors.accentText.copy(alpha = 0.6f) else colors.border, shape)
            .combinedClickable(role = Role.RadioButton, onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconTile(style.icon, background = style.background, tint = style.content, size = 40.dp, iconSize = 22.dp)
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(if (item.isCustom) R.string.sheet_custom_badge else style.label),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
            )
        }
    }
}
