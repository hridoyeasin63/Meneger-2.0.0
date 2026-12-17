package com.example.ui.components

import android.icu.text.SimpleDateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.ui.theme.*
import java.util.*

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmButtonText: String = "Yes, Confirm",
    dismissButtonText: String = "Cancel",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Warning",
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(text = title, fontWeight = FontWeight.Bold) },
        text = { Text(text = message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier.testTag("confirm_dialog_action")
            ) {
                Text(confirmButtonText)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("confirm_dialog_dismiss")
            ) {
                Text(dismissButtonText)
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryFilterDropdown(
    categories: List<CategoryEntity>,
    selectedCategoryId: Long,
    onCategorySelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val selectedName = if (selectedCategoryId == -1L) {
        "All Categories"
    } else {
        categories.find { it.id == selectedCategoryId }?.name ?: "All Categories"
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.testTag("category_filter_dropdown")
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            label = { Text("Filter") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = "Filter"
                )
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .menuAnchor(type = MenuAnchorType.PrimaryNotEditable, enabled = true)
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("All Categories (ALL)", fontWeight = FontWeight.Medium)
                    }
                },
                onClick = {
                    onCategorySelected(-1L)
                    expanded = false
                },
                modifier = Modifier.testTag("filter_option_all")
            )

            HorizontalDivider()

            categories.forEachIndexed { index, category ->
                val color = CategoryColors[index % CategoryColors.size]
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(category.name)
                        }
                    },
                    onClick = {
                        onCategorySelected(category.id)
                        expanded = false
                    },
                    modifier = Modifier.testTag("filter_option_${category.id}")
                )
            }
        }
    }
}

@Composable
fun AnimatedBudgetProgressBar(
    percentage: Float,
    modifier: Modifier = Modifier
) {
    val clampedPercentage = percentage.coerceIn(0f, 100f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedPercentage / 100f,
        animationSpec = tween(durationMillis = 800),
        label = "progress"
    )

    // Progress colors: 0–30% Green, 31–80% Blue, Above 80% Red
    val targetColor = when {
        clampedPercentage <= 30f -> ProgressGreen
        clampedPercentage <= 80f -> ProgressBlue
        else -> ExpenseRed
    }

    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 500),
        label = "color"
    )

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Used Percentage",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "%.1f%%".format(percentage),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = animatedColor
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp)),
            color = animatedColor,
            trackColor = animatedColor.copy(alpha = 0.2f)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpenseItemCard(
    expense: ExpenseEntity,
    categoryName: String,
    currencySymbol: String,
    categoryIndex: Int = 0,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    isReorderMode: Boolean = false,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val (bgColor, iconColor, icon) = when {
        categoryName.lowercase().contains("food") -> Triple(PastelFoodBg, PastelFoodIcon, Icons.Default.Restaurant)
        categoryName.lowercase().contains("transport") -> Triple(PastelTransportBg, PastelTransportIcon, Icons.Default.DirectionsCar)
        categoryName.lowercase().contains("shopping") -> Triple(PastelShoppingBg, PastelShoppingIcon, Icons.Default.ShoppingBag)
        categoryName.lowercase().contains("bills") -> Triple(PastelBillsBg, PastelBillsIcon, Icons.Default.Receipt)
        else -> {
            val color = CategoryColors[categoryIndex % CategoryColors.size]
            Triple(color.copy(alpha = 0.15f), color, Icons.Default.Receipt)
        }
    }

    val formattedAmount = remember(expense.amount) {
        val longVal = expense.amount.toLong()
        if (expense.amount == longVal.toDouble()) {
            "৳ %,d".format(longVal)
        } else {
            "৳ %,.2f".format(expense.amount)
        }
    }

    val formattedDate = remember(expense.date) {
        val now = Calendar.getInstance()
        val expenseCal = Calendar.getInstance().apply { timeInMillis = expense.date }

        val isToday = now.get(Calendar.YEAR) == expenseCal.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == expenseCal.get(Calendar.DAY_OF_YEAR)

        val isYesterday = now.get(Calendar.YEAR) == expenseCal.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - expenseCal.get(Calendar.DAY_OF_YEAR) == 1

        when {
            isToday -> "Today"
            isYesterday -> "Yesterday"
            else -> SimpleDateFormat("dd MMM", Locale.US).format(Date(expense.date))
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("expense_item_${expense.id}")
            .combinedClickable(
                onClick = { onEdit() },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete()
                }
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = SurfaceLight
        ),
        border = BorderStroke(1.dp, CardBorderSky),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = categoryName,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.description,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = categoryName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = iconColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "•  $formattedDate",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B),
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "- $formattedAmount",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ExpenseRed
                    )
                }

                IconButton(
                    onClick = { onEdit() },
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(32.dp)
                        .testTag("edit_expense_${expense.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit",
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            if (isReorderMode) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (canMoveUp) SoftFabContainer else Color(0xFFE6EFFC))
                            .clickable(enabled = canMoveUp) { onMoveUp() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "Move Up",
                            tint = if (canMoveUp) PrimaryBlue else Color(0xFF94A3B8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (canMoveDown) SoftFabContainer else Color(0xFFE6EFFC))
                            .clickable(enabled = canMoveDown) { onMoveDown() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Move Down",
                            tint = if (canMoveDown) PrimaryBlue else Color(0xFF94A3B8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditExpenseDialog(
    initialExpense: ExpenseEntity? = null,
    categories: List<CategoryEntity>,
    currencySymbol: String,
    defaultDate: Long = System.currentTimeMillis(),
    onDismiss: () -> Unit,
    onSave: (description: String, amount: Double, date: Long, categoryId: Long) -> Unit
) {
    var description by remember { mutableStateOf(initialExpense?.description ?: "") }
    var amountText by remember { mutableStateOf(initialExpense?.amount?.let { if (it > 0) it.toString() else "" } ?: "") }
    var selectedCategoryId by remember { mutableStateOf(initialExpense?.categoryId ?: -1L) }
    var dateMillis by remember { mutableStateOf(initialExpense?.date ?: defaultDate) }

    var descriptionError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var categoryError by remember { mutableStateOf<String?>(null) }

    var expandedCatDropdown by remember { mutableStateOf(false) }

    val sdf = remember { SimpleDateFormat("dd MMM, yyyy", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialExpense == null) "Add New Expense" else "Edit Expense",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        if (it.trim().isNotEmpty()) descriptionError = null
                    },
                    label = { Text("Description *") },
                    placeholder = { Text("e.g. Grocery Shopping") },
                    isError = descriptionError != null,
                    supportingText = descriptionError?.let { { Text(it) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_desc_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        if (it.toDoubleOrNull()?.let { amt -> amt > 0 } == true) amountError = null
                    },
                    label = { Text("Amount ($currencySymbol) *") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = amountError != null,
                    supportingText = amountError?.let { { Text(it) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                // Category Selection Dropdown
                val currentCategoryName = categories.find { it.id == selectedCategoryId }?.name ?: "Select Category"

                ExposedDropdownMenuBox(
                    expanded = expandedCatDropdown,
                    onExpandedChange = { expandedCatDropdown = !expandedCatDropdown }
                ) {
                    OutlinedTextField(
                        value = currentCategoryName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCatDropdown) },
                        isError = categoryError != null,
                        supportingText = categoryError?.let { { Text(it) } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(type = MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                            .testTag("expense_category_selector")
                    )

                    ExposedDropdownMenu(
                        expanded = expandedCatDropdown,
                        onDismissRequest = { expandedCatDropdown = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedCategoryId = cat.id
                                    categoryError = null
                                    expandedCatDropdown = false
                                }
                            )
                        }
                    }
                }

                // Date Display with Calendar Picker
                val context = LocalContext.current
                val calendar = remember(dateMillis) {
                    Calendar.getInstance().apply { timeInMillis = dateMillis }
                }

                val datePickerDialog = remember(context, dateMillis) {
                    android.app.DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            val cal = Calendar.getInstance().apply {
                                timeInMillis = dateMillis
                                set(Calendar.YEAR, year)
                                set(Calendar.MONTH, month)
                                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                            }
                            dateMillis = cal.timeInMillis
                        },
                        calendar.get(Calendar.YEAR),
                        calendar.get(Calendar.MONTH),
                        calendar.get(Calendar.DAY_OF_MONTH)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { datePickerDialog.show() }
                ) {
                    OutlinedTextField(
                        value = sdf.format(Date(dateMillis)),
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        label = { Text("Date (Select Calendar)") },
                        leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = "Date") },
                        trailingIcon = {
                            IconButton(onClick = { datePickerDialog.show() }) {
                                Icon(Icons.Default.DateRange, contentDescription = "Select Date", tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledTrailingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    var isValid = true
                    if (description.trim().isEmpty()) {
                        descriptionError = "Description cannot be empty"
                        isValid = false
                    }
                    val parsedAmt = amountText.toDoubleOrNull()
                    if (parsedAmt == null || parsedAmt <= 0) {
                        amountError = "Amount must be greater than 0"
                        isValid = false
                    }
                    if (selectedCategoryId <= 0) {
                        categoryError = "Please select a category"
                        isValid = false
                    }

                    if (isValid && parsedAmt != null) {
                        onSave(description.trim(), parsedAmt, dateMillis, selectedCategoryId)
                    }
                },
                modifier = Modifier.testTag("save_expense_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun AddEditCategoryDialog(
    initialCategory: CategoryEntity? = null,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (name: String, budget: Double) -> Unit
) {
    var name by remember { mutableStateOf(initialCategory?.name ?: "") }
    var budgetText by remember { mutableStateOf(initialCategory?.budget?.let { if (it > 0) it.toString() else "" } ?: "") }

    var nameError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialCategory == null) "Create New Category" else "Edit Category",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.trim().isNotEmpty()) nameError = null
                    },
                    label = { Text("Category Name *") },
                    placeholder = { Text("e.g. Entertainment") },
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_name_input")
                )

                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Budget Amount ($currencySymbol) (Optional)") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_budget_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        nameError = "Category name cannot be empty"
                        return@Button
                    }
                    val budget = budgetText.toDoubleOrNull() ?: 0.0
                    onSave(name.trim(), budget)
                },
                modifier = Modifier.testTag("save_category_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveCategoryDialog(
    expense: ExpenseEntity,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onMove: (newCategoryId: Long) -> Unit
) {
    var selectedCatId by remember { mutableStateOf(expense.categoryId) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Category", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(
                    text = "Item: ${expense.description}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(12.dp))

                val selectedName = categories.find { it.id == selectedCatId }?.name ?: "Select Category"

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("New Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(type = MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedCatId = cat.id
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onMove(selectedCatId) },
                enabled = selectedCatId != expense.categoryId
            ) {
                Text("Move")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.ReceiptLong,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun Modifier.heroWaveBackground(scrimAlpha: Float = 0.15f): Modifier = this.drawWithCache {
    val w = size.width
    val h = size.height

    val baseBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF5695FF),
            Color(0xFF3978FA),
            Color(0xFF2866EC)
        ),
        start = Offset.Zero,
        end = Offset(w, h)
    )

    val ambientGlowBrush = Brush.radialGradient(
        colors = listOf(
            Color(0xFF9AC6FF).copy(alpha = 0.28f),
            Color.Transparent
        ),
        center = Offset(w * 0.14f, h * 0.12f),
        radius = maxOf(w, h) * 0.65f
    )

    val leftWavePath = Path().apply {
        moveTo(0f, 0f)
        lineTo(w * 0.11f, 0f)
        cubicTo(
            w * 0.24f, h * 0.23f,
            w * 0.39f, h * 0.66f,
            w * 0.74f, h
        )
        lineTo(0f, h)
        close()
    }
    val leftWaveBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFAAD1FF).copy(alpha = 0.34f),
            Color(0xFF5E9DFF).copy(alpha = 0.15f),
            Color(0xFF4284FC).copy(alpha = 0.04f)
        ),
        start = Offset(w * 0.28f, h * 0.18f),
        end = Offset(0f, h * 0.88f)
    )

    val lowerLeftSwellPath = Path().apply {
        moveTo(0f, h * 0.50f)
        cubicTo(
            w * 0.24f, h * 0.70f,
            w * 0.45f, h * 0.87f,
            w * 0.75f, h
        )
        lineTo(0f, h)
        close()
    }
    val lowerLeftSwellBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF83B8FF).copy(alpha = 0.22f),
            Color(0xFF4788FD).copy(alpha = 0.03f)
        ),
        start = Offset(0f, h * 0.50f),
        end = Offset(w * 0.65f, h)
    )

    val rightUpperArcPath = Path().apply {
        moveTo(w * 0.10f, h * 0.62f)
        cubicTo(
            w * 0.40f, h * 0.40f,
            w * 0.70f, h * 0.19f,
            w, h * 0.24f
        )
        lineTo(w, h)
        lineTo(w * 0.56f, h)
        close()
    }
    val rightUpperArcBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF1D52D8).copy(alpha = 0.18f),
            Color(0xFF3E7EFB).copy(alpha = 0.06f)
        ),
        start = Offset(w * 0.50f, h * 0.24f),
        end = Offset(w, h * 0.90f)
    )

    val rightInnerRibbonPath = Path().apply {
        moveTo(w * 0.43f, h * 0.87f)
        cubicTo(
            w * 0.56f, h * 0.55f,
            w * 0.78f, h * 0.28f,
            w * 0.96f, h * 0.26f
        )
        lineTo(w, h * 0.27f)
        cubicTo(
            w * 0.82f, h * 0.54f,
            w * 0.68f, h * 0.80f,
            w * 0.60f, h
        )
        lineTo(w * 0.43f, h * 0.87f)
        close()
    }
    val rightInnerRibbonBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF1A4FD4).copy(alpha = 0.24f),
            Color(0xFF2D6BF0).copy(alpha = 0.07f)
        ),
        start = Offset(w * 0.72f, h * 0.30f),
        end = Offset(w * 0.55f, h)
    )

    onDrawBehind {
        scale(scaleX = -1f, scaleY = 1f, pivot = center) {
            drawRect(brush = baseBrush)
            drawRect(brush = ambientGlowBrush)
            drawPath(path = rightUpperArcPath, brush = rightUpperArcBrush)
            drawPath(path = rightInnerRibbonPath, brush = rightInnerRibbonBrush)
            drawPath(path = leftWavePath, brush = leftWaveBrush)
            drawPath(path = lowerLeftSwellPath, brush = lowerLeftSwellBrush)
        }
        if (scrimAlpha > 0f) {
            drawRect(color = Color.Black.copy(alpha = scrimAlpha.coerceIn(0f, 1f)))
        }
    }
}

