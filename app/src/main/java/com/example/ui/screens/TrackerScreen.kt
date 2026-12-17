package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.FinanceViewModel
import com.example.ProfileEntity
import com.example.R
import com.example.TransactionEntity
import com.example.convertToBengaliNumber
import com.example.expandTransactions
import com.example.ui.components.MiniCalculatorDialog
import com.example.ui.components.heroWaveBackground
import com.example.ui.theme.CardBorderSky
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.FabBorderColor
import com.example.ui.theme.HeroCardBorder
import com.example.ui.theme.HeroCardTrack
import com.example.ui.theme.HeroExpenseAccent
import com.example.ui.theme.HeroGlassBg
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroIncomeAccent
import com.example.ui.theme.HeroOnSurface
import com.example.ui.theme.HeroOnSurfaceMuted
import com.example.ui.theme.OnPrimaryContainerSoft
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerSoft
import com.example.ui.theme.SoftFabBorder
import com.example.ui.theme.SoftFabContainer
import com.example.ui.theme.SurfaceLight
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailySummaryModel(
    val dateString: String,
    val timestamp: Long,
    var income: Double = 0.0,
    var expense: Double = 0.0,
    var balanceAtEnd: Double = 0.0
)

@Composable
fun TrackerSessionView(
    viewModel: FinanceViewModel,
    transactions: List<TransactionEntity>,
    showSnackbarWithUndo: (String, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.profile.collectAsStateWithLifecycle()
    val profile = profileState ?: ProfileEntity()
    val personsState by viewModel.persons.collectAsStateWithLifecycle(initialValue = emptyList())

    val generalTransactions = remember(transactions) { expandTransactions(transactions) }

    val allCategories = remember(generalTransactions) {
        generalTransactions.map { (it.category ?: "").trim() }.filter { it.isNotEmpty() }.distinct()
    }

    val allGroups = remember(generalTransactions, personsState) {
        val fromTxs = generalTransactions.map { (it.personName ?: "").trim() }
        val fromPersons = (personsState ?: emptyList()).map { (it.name ?: "").trim() }
        (fromTxs + fromPersons + listOf("General")).filter { it.isNotEmpty() && !it.equals("General", ignoreCase = true) }.distinct()
    }

    val filteredCategorySuggestions = remember(allCategories, viewModel.categoryInput) {
        val catInput = (viewModel.categoryInput ?: "").trim()
        if (catInput.isEmpty()) {
            allCategories.take(5)
        } else {
            allCategories.filter { it.contains(catInput, ignoreCase = true) && !it.equals(catInput, ignoreCase = true) }.take(5)
        }
    }

    val filteredGroupSuggestions = remember(allGroups, viewModel.selectedPersonName) {
        val groupInput = (viewModel.selectedPersonName ?: "").trim()
        if (groupInput.isEmpty()) {
            allGroups.take(5)
        } else {
            allGroups.filter { it.contains(groupInput, ignoreCase = true) && !it.equals(groupInput, ignoreCase = true) }.take(5)
        }
    }

    var dialogType by remember { mutableStateOf("EXPENSE") }

    LaunchedEffect(viewModel.showAddTransactionDialog) {
        if (viewModel.showAddTransactionDialog) {
            dialogType = viewModel.activeFormType
        }
    }

    LaunchedEffect(viewModel.editingTransactionId) {
        if (viewModel.editingTransactionId != null) {
            dialogType = viewModel.activeFormType
            viewModel.showAddTransactionDialog = true
        }
    }

    val isMonthFiltered = viewModel.filterStartDate == null && viewModel.filterYear != "ALL" && viewModel.filterMonth != "ALL"
    val carryOverFromPrevMonths = remember(
        generalTransactions,
        viewModel.filterYear,
        viewModel.filterMonth,
        viewModel.filterStartDate,
        viewModel.filterEndDate,
        profile
    ) {
        if (viewModel.filterStartDate != null) {
            val startMillis = viewModel.filterStartDate ?: 0L
            val prevTxs = generalTransactions.filter { it.dateTime < startMillis }
            val prevInc = prevTxs.filter { (it.type ?: "") == "INCOME" }.sumOf { it.amount }
            val prevExp = prevTxs.filter { (it.type ?: "") == "EXPENSE" }.sumOf { it.amount }
            val sal = if (profile.isSalaryIncluded) profile.monthlySalary else 0.0
            val res = profile.openingBalance + sal + prevInc - prevExp
            if (res.isNaN() || res.isInfinite()) 0.0 else res
        } else if (isMonthFiltered) {
            val selYear = viewModel.filterYear.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
            val selMonth = viewModel.filterMonth.toIntOrNull() ?: Calendar.getInstance().get(Calendar.MONTH)

            val startOfSelectedMonth = Calendar.getInstance().apply {
                set(Calendar.YEAR, selYear)
                set(Calendar.MONTH, selMonth)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val prevTxs = generalTransactions.filter { it.dateTime < startOfSelectedMonth }
            val prevInc = prevTxs.filter { (it.type ?: "") == "INCOME" }.sumOf { it.amount }
            val prevExp = prevTxs.filter { (it.type ?: "") == "EXPENSE" }.sumOf { it.amount }

            val sal = if (profile.isSalaryIncluded) profile.monthlySalary else 0.0
            val res = profile.openingBalance + sal + prevInc - prevExp
            if (res.isNaN() || res.isInfinite()) 0.0 else res
        } else {
            0.0
        }
    }

    val keyFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val labelFormat = remember { SimpleDateFormat("d MMMM yy", Locale.US) }
    val inputDateTimeFormat = remember { SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.US) }

    val activeDailySummaries = remember(
        generalTransactions,
        viewModel.filterYear,
        viewModel.filterMonth,
        viewModel.filterDay,
        viewModel.filterStartDate,
        viewModel.filterEndDate,
        profile
    ) {
        val allTransactionsSorted = generalTransactions.sortedBy { it.dateTime }
        val dailyStatsMap = LinkedHashMap<String, DailySummaryModel>()
        var runningBalance = profile.openingBalance + (if (profile.isSalaryIncluded) profile.monthlySalary else 0.0)

        allTransactionsSorted.forEach { tx ->
            val txDate = Date(tx.dateTime)
            val key = keyFormat.format(txDate)

            if ((tx.type ?: "") == "INCOME") {
                runningBalance += tx.amount
            } else {
                runningBalance -= tx.amount
            }

            val stats = dailyStatsMap.getOrPut(key) {
                DailySummaryModel(
                    dateString = convertToBengaliNumber(labelFormat.format(txDate)),
                    timestamp = tx.dateTime,
                    income = 0.0,
                    expense = 0.0,
                    balanceAtEnd = 0.0
                )
            }

            if ((tx.type ?: "") == "INCOME") {
                stats.income += tx.amount
            } else {
                stats.expense += tx.amount
            }
            stats.balanceAtEnd = runningBalance
        }

        val cal = Calendar.getInstance()
        dailyStatsMap.values.toList().filter { summary ->
            if (viewModel.filterStartDate != null && viewModel.filterEndDate != null) {
                summary.timestamp in (viewModel.filterStartDate!!..viewModel.filterEndDate!!)
            } else {
                cal.timeInMillis = summary.timestamp
                val matchYear = viewModel.filterYear == "ALL" || cal.get(Calendar.YEAR).toString() == viewModel.filterYear
                val matchMonth = viewModel.filterMonth == "ALL" || cal.get(Calendar.MONTH).toString() == viewModel.filterMonth
                val matchDay = viewModel.filterDay == "ALL" || cal.get(Calendar.DAY_OF_MONTH).toString() == viewModel.filterDay
                matchYear && matchMonth && matchDay
            }
        }.sortedByDescending { it.timestamp }
    }

    val dateFilteredTxList = remember(
        generalTransactions,
        viewModel.filterYear,
        viewModel.filterMonth,
        viewModel.filterDay,
        viewModel.filterStartDate,
        viewModel.filterEndDate
    ) {
        val calTx = Calendar.getInstance()
        generalTransactions.filter { tx ->
            if (viewModel.filterStartDate != null && viewModel.filterEndDate != null) {
                tx.dateTime in (viewModel.filterStartDate!!..viewModel.filterEndDate!!)
            } else {
                calTx.timeInMillis = tx.dateTime
                val matchYear = viewModel.filterYear == "ALL" || calTx.get(Calendar.YEAR).toString() == viewModel.filterYear
                val matchMonth = viewModel.filterMonth == "ALL" || calTx.get(Calendar.MONTH).toString() == viewModel.filterMonth
                val matchDay = viewModel.filterDay == "ALL" || calTx.get(Calendar.DAY_OF_MONTH).toString() == viewModel.filterDay
                matchYear && matchMonth && matchDay
            }
        }
    }

    val filteredTxList = remember(dateFilteredTxList, viewModel.filterCategoryQuery, viewModel.filterType) {
        val catQuery = (viewModel.filterCategoryQuery ?: "").trim()
        dateFilteredTxList.filter { tx ->
            val txCat = (tx.category ?: "")
            val matchCategory = catQuery.isEmpty() || txCat.contains(catQuery, ignoreCase = true)
            val matchType = viewModel.filterType == "ALL" || (tx.type ?: "") == viewModel.filterType
            matchCategory && matchType
        }.sortedByDescending { it.dateTime }
    }

    val filteredIncomeSum = remember(dateFilteredTxList) { dateFilteredTxList.filter { (it.type ?: "") == "INCOME" }.sumOf { it.amount } }
    val filteredExpenseSum = remember(dateFilteredTxList) { dateFilteredTxList.filter { (it.type ?: "") == "EXPENSE" }.sumOf { it.amount } }
    val filteredBalance = remember(filteredIncomeSum, filteredExpenseSum, carryOverFromPrevMonths) {
        val b = filteredIncomeSum - filteredExpenseSum + carryOverFromPrevMonths
        if (b.isNaN() || b.isInfinite()) 0.0 else b
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val effectiveTotalIncome = filteredIncomeSum + carryOverFromPrevMonths
        val expenseRatio = if (effectiveTotalIncome > 0) {
            (filteredExpenseSum / effectiveTotalIncome).toFloat().coerceIn(0f, 1f)
        } else if (filteredExpenseSum > 0) {
            1f
        } else {
            0f
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(1.dp, HeroCardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heroWaveBackground()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (viewModel.filterStartDate != null) "Range Balance" else if (isMonthFiltered) "Monthly Balance" else "Current Balance",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = HeroOnSurfaceMuted
                        )
                        Text(
                            text = "৳ " + convertToBengaliNumber(String.format(Locale.US, "%,.0f", filteredBalance)),
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (filteredBalance < 0.0) HeroExpenseAccent else HeroOnSurface
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (viewModel.filterType == "INCOME") Color(0xFF10B981).copy(alpha = 0.38f) else HeroGlassBg)
                            .border(
                                1.dp,
                                if (viewModel.filterType == "INCOME") HeroIncomeAccent else HeroGlassBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                viewModel.filterType = if (viewModel.filterType == "INCOME") "ALL" else "INCOME"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("💸", fontSize = 15.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Total Income",
                            fontSize = 10.5.sp,
                            color = HeroOnSurfaceMuted
                        )
                        Text(
                            text = "৳ " + convertToBengaliNumber(String.format(Locale.US, "%,.0f", filteredIncomeSum)),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = HeroIncomeAccent
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Total Expense",
                            fontSize = 10.5.sp,
                            color = HeroOnSurfaceMuted
                        )
                        Text(
                            text = "৳ " + convertToBengaliNumber(String.format(Locale.US, "%,.0f", filteredExpenseSum)),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = HeroExpenseAccent
                        )
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (viewModel.filterStartDate != null) "Prev. Bal:" else if (isMonthFiltered) "Prev. Month:" else "Expense Ratio",
                                fontSize = 10.5.sp,
                                color = HeroOnSurfaceMuted
                            )
                            if (isMonthFiltered || viewModel.filterStartDate != null) {
                                Text(
                                    text = "৳ " + convertToBengaliNumber(String.format(Locale.US, "%,.0f", carryOverFromPrevMonths)),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HeroIncomeAccent
                                )
                            }
                        }
                        Text(
                            text = "${(expenseRatio * 100).toInt()}%",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (expenseRatio > 0.85f) HeroExpenseAccent else HeroOnSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { expenseRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (expenseRatio > 0.85f) HeroExpenseAccent else HeroOnSurface,
                        trackColor = HeroCardTrack
                    )
                }
            }
        }

        if (viewModel.showAddTransactionDialog) {
            val titleText = if (viewModel.editingTransactionId != null) {
                "Edit Transaction ✏️"
            } else if (dialogType == "INCOME") {
                "Add Income 📈"
            } else {
                "Add Expense 📉"
            }

            Dialog(
                onDismissRequest = {
                    viewModel.showAddTransactionDialog = false
                    viewModel.cancelEditing()
                },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 440.dp)
                        .padding(vertical = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = titleText,
                                color = Color(0xFF0F172A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            IconButton(
                                onClick = {
                                    viewModel.showAddTransactionDialog = false
                                    viewModel.cancelEditing()
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = Color(0xFF64748B),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val scrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                                .verticalScroll(scrollState),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        dialogType = "INCOME"
                                        viewModel.activeFormType = "INCOME"
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (dialogType == "INCOME") Color(0xFF2E7D32) else Color(0xFFF1F5F9),
                                        contentColor = if (dialogType == "INCOME") Color.White else Color(0xFF0F172A)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Income 📈", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }

                                Button(
                                    onClick = {
                                        dialogType = "EXPENSE"
                                        viewModel.activeFormType = "EXPENSE"
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (dialogType == "EXPENSE") Color(0xFFC62828) else Color(0xFFF1F5F9),
                                        contentColor = if (dialogType == "EXPENSE") Color.White else Color(0xFF0F172A)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Expense 📉", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }

                            val calendar = Calendar.getInstance()
                            if (viewModel.dateTimeInput.isNotEmpty()) {
                                try {
                                    calendar.timeInMillis = viewModel.parseDateTime(viewModel.dateTimeInput)
                                } catch (_: Exception) {
                                }
                            } else {
                                viewModel.dateTimeInput = inputDateTimeFormat.format(calendar.time)
                            }

                            val datePickerDialog = DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    calendar.set(Calendar.YEAR, year)
                                    calendar.set(Calendar.MONTH, month)
                                    calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)

                                    TimePickerDialog(
                                        context,
                                        { _, hourOfDay, minute ->
                                            calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                                            calendar.set(Calendar.MINUTE, minute)
                                            viewModel.dateTimeInput = inputDateTimeFormat.format(calendar.time)
                                        },
                                        calendar.get(Calendar.HOUR_OF_DAY),
                                        calendar.get(Calendar.MINUTE),
                                        false
                                    ).show()
                                },
                                calendar.get(Calendar.YEAR),
                                calendar.get(Calendar.MONTH),
                                calendar.get(Calendar.DAY_OF_MONTH)
                            )

                            var isAmountFocused by remember(viewModel.showAddTransactionDialog) { mutableStateOf(false) }
                            var showMiniCalculator by remember(viewModel.showAddTransactionDialog) { mutableStateOf(false) }
                            val fieldAccentColor = if (dialogType == "INCOME") Color(0xFF2E7D32) else Color(0xFFC62828)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = viewModel.categoryInput,
                                    onValueChange = { viewModel.categoryInput = it },
                                    placeholder = { Text("Title", fontSize = 14.sp, maxLines = 1, softWrap = false) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFF0F172A),
                                        unfocusedTextColor = Color(0xFF0F172A),
                                        focusedBorderColor = fieldAccentColor,
                                        unfocusedBorderColor = Color(0xFFCBD5E1)
                                    ),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .defaultMinSize(minHeight = 52.dp)
                                )

                                OutlinedTextField(
                                    value = viewModel.amountInput,
                                    onValueChange = { viewModel.amountInput = it },
                                    placeholder = { Text("Amount (৳)", fontSize = 14.sp, maxLines = 1, softWrap = false) },
                                    trailingIcon = if (isAmountFocused) {
                                        {
                                            IconButton(
                                                onClick = { showMiniCalculator = true },
                                                modifier = Modifier.testTag("amount_calculator_button")
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(fieldAccentColor.copy(alpha = 0.12f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Calculate,
                                                        contentDescription = stringResource(R.string.cd_open_calculator),
                                                        tint = fieldAccentColor,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFF0F172A),
                                        unfocusedTextColor = Color(0xFF0F172A),
                                        focusedBorderColor = fieldAccentColor,
                                        unfocusedBorderColor = Color(0xFFCBD5E1)
                                    ),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .onFocusChanged { focusState ->
                                            isAmountFocused = focusState.isFocused
                                        }
                                        .testTag("tracker_amount_input")
                                )
                            }

                            if (showMiniCalculator) {
                                MiniCalculatorDialog(
                                    initialAmount = viewModel.amountInput,
                                    accentColor = fieldAccentColor,
                                    onDismiss = { showMiniCalculator = false },
                                    onApplyResult = { calculatedAmount ->
                                        viewModel.amountInput = calculatedAmount
                                        showMiniCalculator = false
                                    }
                                )
                            }

                            if (filteredCategorySuggestions.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(filteredCategorySuggestions) { suggestion ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFFF1F5F9))
                                                .border(BorderStroke(0.5.dp, Color(0xFFE2E8F0)), RoundedCornerShape(6.dp))
                                                .clickable { viewModel.categoryInput = suggestion }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(text = suggestion, fontSize = 11.sp, color = Color(0xFF475569), fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { datePickerDialog.show() }
                            ) {
                                OutlinedTextField(
                                    value = viewModel.dateTimeInput,
                                    onValueChange = { },
                                    readOnly = true,
                                    enabled = false,
                                    placeholder = { Text("Date & Time", fontSize = 14.sp, maxLines = 1, softWrap = false) },
                                    trailingIcon = {
                                        IconButton(onClick = { datePickerDialog.show() }) {
                                            Text("🕒", fontSize = 13.sp)
                                        }
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        disabledTextColor = Color(0xFF0F172A),
                                        disabledBorderColor = if (dialogType == "INCOME") Color(0xFF2E7D32) else Color(0xFFC62828),
                                        disabledPlaceholderColor = Color(0xFF64748B)
                                    ),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                )
                            }

                            OutlinedTextField(
                                value = viewModel.selectedPersonName,
                                onValueChange = { viewModel.selectedPersonName = it },
                                placeholder = { Text("Category", fontSize = 14.sp, maxLines = 1, softWrap = false) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFF0F172A),
                                    unfocusedTextColor = Color(0xFF0F172A),
                                    focusedBorderColor = if (dialogType == "INCOME") Color(0xFF2E7D32) else Color(0xFFC62828),
                                    unfocusedBorderColor = Color(0xFFCBD5E1)
                                ),
                                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                            )

                            if (filteredGroupSuggestions.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(filteredGroupSuggestions) { suggestion ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFFF1F5F9))
                                                .border(BorderStroke(0.5.dp, Color(0xFFE2E8F0)), RoundedCornerShape(6.dp))
                                                .clickable { viewModel.selectedPersonName = suggestion }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(text = suggestion, fontSize = 11.sp, color = Color(0xFF475569), fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = viewModel.noteInput,
                                onValueChange = { viewModel.noteInput = it },
                                placeholder = { Text("Enter details (optional)...", fontSize = 14.sp) },
                                singleLine = false,
                                maxLines = 3,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFF0F172A),
                                    unfocusedTextColor = Color(0xFF0F172A),
                                    focusedBorderColor = if (dialogType == "INCOME") Color(0xFF2E7D32) else Color(0xFFC62828),
                                    unfocusedBorderColor = Color(0xFFCBD5E1)
                                ),
                                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    viewModel.showAddTransactionDialog = false
                                    viewModel.cancelEditing()
                                }
                            ) {
                                Text("Cancel", color = Color(0xFF64748B), fontSize = 12.sp)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val amount = viewModel.amountInput.toDoubleOrNull()
                                    if (amount == null || amount <= 0.0) {
                                        Toast.makeText(context, "Please enter a valid amount!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.saveTransaction()
                                        viewModel.showAddTransactionDialog = false
                                        Toast.makeText(context, "Record saved successfully!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (dialogType == "INCOME") Color(0xFF2E7D32) else Color(0xFFC62828)
                                ),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                val btnText = if (viewModel.editingTransactionId != null) "Update" else "Save"
                                Text(text = btnText, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "🔍 Filter & Search Records",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )

                var isSearchVisible by remember { mutableStateOf(false) }
                var showDateRangeDialog by remember { mutableStateOf(false) }
                var searchViewMode by remember { mutableStateOf("CATEGORY") }
                var yearMenuExpanded by remember { mutableStateOf(false) }
                var monthMenuExpanded by remember { mutableStateOf(false) }
                var dayMenuExpanded by remember { mutableStateOf(false) }

                val monthNames = remember {
                    listOf(
                        "January", "February", "March", "April", "May", "June",
                        "July", "August", "September", "October", "November", "December"
                    )
                }

                val selectedYearText = viewModel.filterYear
                val availableMonths = remember(viewModel.filterYear) {
                    if (viewModel.filterYear == "ALL") emptyList() else (0..11).toList()
                }
                val selectedMonthText = if (viewModel.filterMonth == "ALL") {
                    "All Months"
                } else {
                    monthNames.getOrNull(viewModel.filterMonth.toIntOrNull() ?: -1) ?: "All Months"
                }

                val availableDays = remember(viewModel.filterYear, viewModel.filterMonth) {
                    if (viewModel.filterYear == "ALL" || viewModel.filterMonth == "ALL") {
                        emptyList()
                    } else {
                        val yearVal = viewModel.filterYear.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
                        val monthVal = viewModel.filterMonth.toIntOrNull() ?: Calendar.getInstance().get(Calendar.MONTH)
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.YEAR, yearVal)
                            set(Calendar.MONTH, monthVal)
                            set(Calendar.DAY_OF_MONTH, 1)
                        }
                        (1..cal.getActualMaximum(Calendar.DAY_OF_MONTH)).toList()
                    }
                }

                val selectedDayText = if (viewModel.filterDay == "ALL") "All Days" else "Day ${viewModel.filterDay}"
                val isRangeActive = viewModel.filterStartDate != null && viewModel.filterEndDate != null
                val rangeDisplayFormat = remember { SimpleDateFormat("dd/MM/yy", Locale.US) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1.0f)) {
                        Button(
                            onClick = {
                                viewModel.clearDateRange()
                                yearMenuExpanded = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (isRangeActive) PrimaryContainerSoft.copy(alpha = 0.55f) else PrimaryContainerSoft),
                            border = BorderStroke(1.dp, if (isRangeActive) CardBorderSky.copy(alpha = 0.55f) else SoftFabBorder),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (isRangeActive) "Year" else if (viewModel.filterYear == "ALL") "All Years" else selectedYearText,
                                    color = if (isRangeActive) Color(0xFF7B93BA) else OnPrimaryContainerSoft,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("▼", color = PrimaryBlue, fontSize = 6.sp)
                            }
                        }

                        DropdownMenu(
                            expanded = yearMenuExpanded,
                            onDismissRequest = { yearMenuExpanded = false },
                            modifier = Modifier
                                .background(Color.White)
                                .heightIn(max = 240.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Years", color = Color(0xFF0F172A), fontSize = 11.sp) },
                                onClick = {
                                    viewModel.filterYear = "ALL"
                                    viewModel.filterMonth = "ALL"
                                    viewModel.filterDay = "ALL"
                                    yearMenuExpanded = false
                                }
                            )
                            (2026..2099).forEach { y ->
                                DropdownMenuItem(
                                    text = { Text(y.toString(), color = Color(0xFF0F172A), fontSize = 11.sp) },
                                    onClick = {
                                        viewModel.filterYear = y.toString()
                                        viewModel.filterMonth = "ALL"
                                        viewModel.filterDay = "ALL"
                                        yearMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1.0f)) {
                        Button(
                            onClick = {
                                viewModel.clearDateRange()
                                if (viewModel.filterYear == "ALL") {
                                    Toast.makeText(context, "Please select year first!", Toast.LENGTH_SHORT).show()
                                } else {
                                    monthMenuExpanded = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRangeActive || viewModel.filterYear == "ALL") PrimaryContainerSoft.copy(alpha = 0.55f) else PrimaryContainerSoft
                            ),
                            border = BorderStroke(1.dp, if (isRangeActive || viewModel.filterYear == "ALL") CardBorderSky.copy(alpha = 0.55f) else SoftFabBorder),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (isRangeActive) "Month" else if (viewModel.filterMonth == "ALL") "All Months" else selectedMonthText,
                                    color = if (isRangeActive || viewModel.filterYear == "ALL") Color(0xFF7B93BA) else OnPrimaryContainerSoft,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("▼", color = PrimaryBlue, fontSize = 6.sp)
                            }
                        }

                        DropdownMenu(
                            expanded = monthMenuExpanded,
                            onDismissRequest = { monthMenuExpanded = false },
                            modifier = Modifier
                                .background(Color.White)
                                .heightIn(max = 240.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Months", color = Color(0xFF0F172A), fontSize = 11.sp) },
                                onClick = {
                                    viewModel.filterMonth = "ALL"
                                    viewModel.filterDay = "ALL"
                                    monthMenuExpanded = false
                                }
                            )
                            availableMonths.forEach { mIdx ->
                                DropdownMenuItem(
                                    text = { Text(monthNames[mIdx], color = Color(0xFF0F172A), fontSize = 11.sp) },
                                    onClick = {
                                        viewModel.filterMonth = mIdx.toString()
                                        viewModel.filterDay = "ALL"
                                        monthMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(0.95f)) {
                        Button(
                            onClick = {
                                viewModel.clearDateRange()
                                if (viewModel.filterYear == "ALL" || viewModel.filterMonth == "ALL") {
                                    Toast.makeText(context, "Please select year and month first!", Toast.LENGTH_SHORT).show()
                                } else {
                                    dayMenuExpanded = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRangeActive || viewModel.filterYear == "ALL" || viewModel.filterMonth == "ALL") PrimaryContainerSoft.copy(alpha = 0.55f) else PrimaryContainerSoft
                            ),
                            border = BorderStroke(1.dp, if (isRangeActive || viewModel.filterYear == "ALL" || viewModel.filterMonth == "ALL") CardBorderSky.copy(alpha = 0.55f) else SoftFabBorder),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (isRangeActive) "Day" else if (viewModel.filterDay == "ALL") "All Days" else selectedDayText,
                                    color = if (isRangeActive || viewModel.filterYear == "ALL" || viewModel.filterMonth == "ALL") Color(0xFF7B93BA) else OnPrimaryContainerSoft,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("▼", color = PrimaryBlue, fontSize = 6.sp)
                            }
                        }

                        DropdownMenu(
                            expanded = dayMenuExpanded,
                            onDismissRequest = { dayMenuExpanded = false },
                            modifier = Modifier
                                .background(Color.White)
                                .heightIn(max = 240.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Days", color = Color(0xFF0F172A), fontSize = 11.sp) },
                                onClick = {
                                    viewModel.filterDay = "ALL"
                                    dayMenuExpanded = false
                                }
                            )
                            availableDays.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text("Day $d", color = Color(0xFF0F172A), fontSize = 11.sp) },
                                    onClick = {
                                        viewModel.filterDay = d.toString()
                                        dayMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { showDateRangeDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRangeActive) PrimaryBlue else PrimaryContainerSoft
                        ),
                        border = BorderStroke(1.dp, if (isRangeActive) FabBorderColor else SoftFabBorder),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(34.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("📅", fontSize = 8.5.sp)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "Range",
                                color = if (isRangeActive) Color.White else OnPrimaryContainerSoft,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isSearchVisible) {
                                viewModel.filterCategoryQuery = ""
                                isSearchVisible = false
                            } else {
                                isSearchVisible = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSearchVisible) PrimaryBlue else PrimaryContainerSoft
                        ),
                        border = BorderStroke(1.dp, if (isSearchVisible) FabBorderColor else SoftFabBorder),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(34.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("🔍", fontSize = 8.5.sp)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = if (isSearchVisible) "Hide" else "Search",
                                color = if (isSearchVisible) Color.White else OnPrimaryContainerSoft,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (isRangeActive) {
                    val startStr = rangeDisplayFormat.format(Date(viewModel.filterStartDate ?: 0L))
                    val endStr = rangeDisplayFormat.format(Date(viewModel.filterEndDate ?: 0L))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(PrimaryContainerSoft)
                            .border(1.dp, SoftFabBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("📅", fontSize = 11.sp)
                            Text(
                                text = "Range: $startStr - $endStr",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnPrimaryContainerSoft
                            )
                        }
                        Text(
                            text = "✕ Clear",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ExpenseRed,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { viewModel.clearDateRange() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (showDateRangeDialog) {
                    var fromCal by remember {
                        val c = Calendar.getInstance()
                        viewModel.filterStartDate?.let { c.timeInMillis = it }
                        mutableStateOf(c)
                    }
                    var toCal by remember {
                        val c = Calendar.getInstance()
                        viewModel.filterEndDate?.let { c.timeInMillis = it }
                        mutableStateOf(c)
                    }

                    val dateBtnFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

                    AlertDialog(
                        onDismissRequest = { showDateRangeDialog = false },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("📅", fontSize = 18.sp)
                                Text(
                                    text = "Select Date Range",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                            }
                        },
                        text = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Choose start and end dates to filter records and summary:",
                                    fontSize = 12.sp,
                                    color = Color(0xFF475569)
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "From:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val y = fromCal.get(Calendar.YEAR)
                                            val m = fromCal.get(Calendar.MONTH)
                                            val d = fromCal.get(Calendar.DAY_OF_MONTH)
                                            DatePickerDialog(
                                                context,
                                                { _, year, month, dayOfMonth ->
                                                    val newCal = Calendar.getInstance().apply {
                                                        set(Calendar.YEAR, year)
                                                        set(Calendar.MONTH, month)
                                                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                                    }
                                                    fromCal = newCal
                                                    if (fromCal.after(toCal)) {
                                                        toCal = Calendar.getInstance().apply {
                                                            set(Calendar.YEAR, year)
                                                            set(Calendar.MONTH, month)
                                                            set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                                        }
                                                    }
                                                },
                                                y, m, d
                                            ).show()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFF8FAFC)),
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = dateBtnFormatter.format(fromCal.time),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFF0F172A)
                                            )
                                            Text("📅", fontSize = 14.sp)
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "To:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val y = toCal.get(Calendar.YEAR)
                                            val m = toCal.get(Calendar.MONTH)
                                            val d = toCal.get(Calendar.DAY_OF_MONTH)
                                            DatePickerDialog(
                                                context,
                                                { _, year, month, dayOfMonth ->
                                                    val newCal = Calendar.getInstance().apply {
                                                        set(Calendar.YEAR, year)
                                                        set(Calendar.MONTH, month)
                                                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                                    }
                                                    toCal = newCal
                                                    if (toCal.before(fromCal)) {
                                                        fromCal = Calendar.getInstance().apply {
                                                            set(Calendar.YEAR, year)
                                                            set(Calendar.MONTH, month)
                                                            set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                                        }
                                                    }
                                                },
                                                y, m, d
                                            ).show()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFF8FAFC)),
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = dateBtnFormatter.format(toCal.time),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFF0F172A)
                                            )
                                            Text("📅", fontSize = 14.sp)
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val startCal = Calendar.getInstance().apply {
                                        timeInMillis = fromCal.timeInMillis
                                        set(Calendar.HOUR_OF_DAY, 0)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    val endCal = Calendar.getInstance().apply {
                                        timeInMillis = toCal.timeInMillis
                                        set(Calendar.HOUR_OF_DAY, 23)
                                        set(Calendar.MINUTE, 59)
                                        set(Calendar.SECOND, 59)
                                        set(Calendar.MILLISECOND, 999)
                                    }
                                    viewModel.filterStartDate = startCal.timeInMillis
                                    viewModel.filterEndDate = endCal.timeInMillis
                                    showDateRangeDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Apply Range", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { showDateRangeDialog = false },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Cancel", color = Color(0xFF64748B), fontSize = 12.sp)
                            }
                        },
                        containerColor = Color.White,
                        shape = RoundedCornerShape(16.dp)
                    )
                }

                AnimatedVisibility(
                    visible = isSearchVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = viewModel.filterCategoryQuery,
                            onValueChange = { viewModel.filterCategoryQuery = it },
                            placeholder = { Text("e.g. food", fontSize = 14.sp) },
                            trailingIcon = { Text("🔍", modifier = Modifier.padding(end = 8.dp), fontSize = 14.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(0xFF0F172A),
                                unfocusedTextColor = Color(0xFF0F172A),
                                focusedBorderColor = PrimaryBlue,
                                unfocusedBorderColor = Color(0xFFCBD5E1)
                            )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "View Type:",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )
                            listOf(
                                "CATEGORY" to "📂 Title List",
                                "GROUP" to "🏷️ Category List"
                            ).forEach { (mode, label) ->
                                val isSelected = searchViewMode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) SoftFabContainer else Color(0xFFF1F5F9))
                                        .border(
                                            1.dp,
                                            if (isSelected) SoftFabBorder else Color(0xFFE2E8F0),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable { searchViewMode = mode }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) PrimaryBlue else Color(0xFF475569),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        val expenseCategoryTotals = remember(dateFilteredTxList, viewModel.filterCategoryQuery) {
                            val q = (viewModel.filterCategoryQuery ?: "").trim()
                            dateFilteredTxList
                                .filter { (it.type ?: "") == "EXPENSE" }
                                .groupBy { (it.category ?: "").trim() }
                                .mapValues { entry -> entry.value.sumOf { it.amount } }
                                .filter { (cat, _) -> q.isEmpty() || cat.contains(q, ignoreCase = true) }
                                .toList()
                                .sortedByDescending { it.second }
                        }

                        val expenseGroupTotals = remember(dateFilteredTxList, viewModel.filterCategoryQuery) {
                            val q = (viewModel.filterCategoryQuery ?: "").trim()
                            dateFilteredTxList
                                .filter { (it.type ?: "") == "EXPENSE" }
                                .groupBy { (it.personName ?: "").trim() }
                                .mapValues { entry -> entry.value.sumOf { it.amount } }
                                .filter { (person, _) ->
                                    val displayPerson = if (person.isEmpty() || person.equals("General", ignoreCase = true)) "General" else person
                                    q.isEmpty() || displayPerson.contains(q, ignoreCase = true)
                                }
                                .toList()
                                .sortedByDescending { it.second }
                        }

                        if (searchViewMode == "CATEGORY") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                                border = BorderStroke(1.dp, CardBorderSky),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "📂 Title Expenses:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF475569)
                                    )

                                    if (expenseCategoryTotals.isEmpty()) {
                                        Text(
                                            text = "No titles found",
                                            fontSize = 9.sp,
                                            color = Color(0xFF64748B),
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    } else {
                                        expenseCategoryTotals.forEach { (category, total) ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color.White, shape = RoundedCornerShape(6.dp))
                                                    .border(BorderStroke(0.5.dp, Color(0xFFE2E8F0)), shape = RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.List,
                                                        contentDescription = null,
                                                        tint = PrimaryBlue,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = category.ifEmpty { "Others" },
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = Color(0xFF0F172A),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = "৳${String.format(Locale.US, "%,.0f", total)}",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFC62828)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                                border = BorderStroke(1.dp, CardBorderSky),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "🏷️ Category Expenses:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF475569)
                                    )

                                    if (expenseGroupTotals.isEmpty()) {
                                        Text(
                                            text = "No categories found",
                                            fontSize = 9.sp,
                                            color = Color(0xFF64748B),
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    } else {
                                        expenseGroupTotals.forEach { (person, total) ->
                                            val displayName = if (person.isEmpty() || person.equals("General", ignoreCase = true)) "General" else person
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color.White, shape = RoundedCornerShape(6.dp))
                                                    .border(BorderStroke(0.5.dp, Color(0xFFE2E8F0)), shape = RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Person,
                                                        contentDescription = null,
                                                        tint = PrimaryBlue,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = displayName,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = Color(0xFF0F172A),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = "৳${String.format(Locale.US, "%,.0f", total)}",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFC62828)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (viewModel.filterType == "INCOME") "📈 Records List (Income Only)" else "📋 Records List",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
        }

        if (filteredTxList.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CardBorderSky)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("💸", fontSize = 32.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No records found!",
                        color = Color(0xFF475569),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Add new income or expense entries or change your filters.",
                        color = Color(0xFF64748B),
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        } else {
            val itemsToShow = if (viewModel.showAllTransactions) filteredTxList else filteredTxList.take(5)

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                border = BorderStroke(1.dp, CardBorderSky)
            ) {
                Column {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsToShow.forEach { tx ->
                                TransactionItemRow(
                                    transaction = tx,
                                    onEdit = {
                                        if (tx.isPersonal) {
                                            Toast.makeText(context, "Please go to Accounts tab to edit personal transactions.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            viewModel.startEditingTransaction(tx)
                                        }
                                    },
                                    onDelete = {
                                        if (tx.isPersonal) {
                                            Toast.makeText(context, "Please go to Accounts tab to delete personal transactions.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            viewModel.confirmDelete(
                                                title = "Delete Transaction",
                                                message = "Are you sure you want to delete this transaction?",
                                                action = { viewModel.deleteTransactionWithUndo(tx, showSnackbarWithUndo) }
                                            )
                                        }
                                    },
                                    onDoubleClick = { viewModel.selectedTransactionForDetails = tx }
                                )
                            }
                        }

                        if (!viewModel.showAllTransactions && filteredTxList.size > 5) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                                    .height(40.dp)
                                    .background(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.95f))
                                        )
                                    )
                            )
                        }
                    }

                    if (filteredTxList.size > 5) {
                        HorizontalDivider(color = CardBorderSky, thickness = 1.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.showAllTransactions = !viewModel.showAllTransactions }
                                .background(PrimaryContainerSoft.copy(alpha = 0.7f))
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (viewModel.showAllTransactions) "Show Less 🔼" else "Show All 🔽",
                                    color = PrimaryBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        var showAllDailySummaries by remember { mutableStateOf(false) }
        val dailySummariesToShow = if (showAllDailySummaries) activeDailySummaries else activeDailySummaries.take(7)

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceLight),
            border = BorderStroke(1.dp, CardBorderSky)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = "📅 Daily Summary",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
                Spacer(modifier = Modifier.height(6.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Date", fontSize = 10.sp, color = Color(0xFF64748B), modifier = Modifier.weight(1.2f), fontWeight = FontWeight.Bold)
                        Text(text = "Income", fontSize = 10.sp, color = Color(0xFF2E7D32), modifier = Modifier.weight(1.0f), textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
                        Text(text = "Expense", fontSize = 10.sp, color = Color(0xFFC62828), modifier = Modifier.weight(1.0f), textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
                        Text(text = "Balance", fontSize = 10.sp, color = Color(0xFF0F172A), modifier = Modifier.weight(1.2f), textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
                    }

                    HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

                    dailySummariesToShow.forEach { summary ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 0.5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = summary.dateString,
                                fontSize = 10.sp,
                                color = Color(0xFF334155),
                                modifier = Modifier.weight(1.2f),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (summary.income > 0.0) "৳" + convertToBengaliNumber(String.format(Locale.US, "%,.0f", summary.income)) else "0",
                                fontSize = 10.sp,
                                color = if (summary.income > 0.0) Color(0xFF2E7D32) else Color(0xFF94A3B8),
                                modifier = Modifier.weight(1.0f),
                                textAlign = TextAlign.End,
                                fontWeight = if (summary.income > 0.0) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                text = if (summary.expense > 0.0) "৳" + convertToBengaliNumber(String.format(Locale.US, "%,.0f", summary.expense)) else "0",
                                fontSize = 10.sp,
                                color = if (summary.expense > 0.0) Color(0xFFC62828) else Color(0xFF94A3B8),
                                modifier = Modifier.weight(1.0f),
                                textAlign = TextAlign.End,
                                fontWeight = if (summary.expense > 0.0) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                text = "৳" + convertToBengaliNumber(String.format(Locale.US, "%,.0f", summary.balanceAtEnd)),
                                fontSize = 10.sp,
                                color = if (summary.balanceAtEnd >= 0.0) Color(0xFF2E7D32) else Color(0xFFC62828),
                                modifier = Modifier.weight(1.2f),
                                textAlign = TextAlign.End,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 0.5.dp)
                    }

                    if (activeDailySummaries.size > 7) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { showAllDailySummaries = !showAllDailySummaries },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryContainerSoft),
                            border = BorderStroke(1.dp, SoftFabBorder),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (showAllDailySummaries) "Show Less 🔼" else "Show All 🔽",
                                color = PrimaryBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionItemRow(
    transaction: TransactionEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDoubleClick: () -> Unit
) {
    val dateString = remember(transaction.dateTime) {
        try {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(transaction.dateTime))
        } catch (_: Exception) {
            ""
        }
    }
    val isIncome = (transaction.type ?: "EXPENSE") == "INCOME"
    val pName = (transaction.personName ?: "").trim()
    val catName = (transaction.category ?: "").trim()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onDoubleClick,
                onDoubleClick = onDoubleClick,
                onLongClick = onDelete
            ),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(
            width = 1.dp,
            color = if (isIncome) Color(0xFF2E7D32).copy(alpha = 0.12f) else Color(0xFFC62828).copy(alpha = 0.12f)
        )
    ) {
        val startColor = if (isIncome) Color(0xFF2E7D32).copy(alpha = 0.15f) else Color(0xFFC62828).copy(alpha = 0.15f)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(
                    brush = Brush.horizontalGradient(
                        0.0f to startColor,
                        0.8f to startColor.copy(alpha = 0.03f),
                        1.0f to Color.Transparent
                    )
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(if (isIncome) Color(0xFF2E7D32) else Color(0xFFC62828))
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Column {
                        val hasGroup = pName.isNotEmpty() && !pName.equals("general", ignoreCase = true)
                        val dispCategory = if (transaction.isPersonal) pName else catName.ifEmpty { "General" }

                        Text(
                            text = dispCategory,
                            color = Color(0xFF0F172A),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = dateString,
                                color = Color(0xFF64748B),
                                fontSize = 9.sp
                            )
                            if (!transaction.isPersonal && hasGroup) {
                                Text(
                                    text = "•",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 9.sp
                                )
                                Text(
                                    text = "🏷️ $pName",
                                    color = PrimaryBlue,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val formattedAmt = if (transaction.amount.isNaN() || transaction.amount.isInfinite()) "0" else String.format(Locale.US, "%,.0f", transaction.amount)
                    Text(
                        text = "৳" + convertToBengaliNumber(formattedAmt),
                        color = if (isIncome) Color(0xFF2E7D32) else Color(0xFFC62828),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(PrimaryBlue.copy(alpha = 0.08f))
                            .clickable { onEdit() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✏️", fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun DoubleTapDetailsDialog(transaction: TransactionEntity, onDismiss: () -> Unit) {
    val formattedDate = remember(transaction.dateTime) {
        SimpleDateFormat("dd MMMM yyyy, hh:mm a", Locale.US).format(Date(transaction.dateTime))
    }
    val isIncome = transaction.type == "INCOME"
    val isPersonal = transaction.isPersonal

    val displayDetails = if (isPersonal) {
        if (transaction.note.isNotBlank() && !transaction.note.startsWith("From/To ")) {
            transaction.note
        } else {
            transaction.category
        }
    } else {
        transaction.note.ifBlank { "No details provided." }
    }

    val displayCategory = if (isPersonal) "Account" else transaction.category

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(
                width = 1.dp,
                color = if (isIncome) Color(0xFF2E7D32).copy(alpha = 0.5f) else Color(0xFFC62828).copy(alpha = 0.5f)
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(24.dp)
                ) {
                    Text("❌", fontSize = 11.sp)
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Transaction Details 🔎",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF64748B)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAFC), RoundedCornerShape(10.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "Details:",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF64748B)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = displayDetails,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F172A),
                            lineHeight = 18.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "Title",
                                fontSize = 8.sp,
                                color = Color(0xFF94A3B8)
                            )
                            Text(
                                text = displayCategory,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF334155)
                            )
                            if (isPersonal) {
                                Text(
                                    text = "👤 Person: ${transaction.personName}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFC62828)
                                )
                            } else if (transaction.personName.isNotEmpty() &&
                                !transaction.personName.trim().equals("general", ignoreCase = true)
                            ) {
                                Text(
                                    text = "🏷️ Category: ${transaction.personName}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = PrimaryBlue
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Amount: " + (if (isIncome) "+" else "-") + "৳" + convertToBengaliNumber(String.format(Locale.US, "%,.0f", transaction.amount)),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isIncome) Color(0xFF2E7D32) else Color(0xFFC62828)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = convertToBengaliNumber(formattedDate),
                                fontSize = 9.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Close", color = Color(0xFF0F172A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
