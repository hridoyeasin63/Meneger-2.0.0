package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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
import com.example.FinanceViewModel
import com.example.PersonEntity
import com.example.R
import com.example.TransactionEntity
import com.example.convertToBengaliNumber
import com.example.parseRepayments
import com.example.ui.components.MiniCalculatorDialog
import com.example.ui.components.heroWaveBackground
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonAccountDetailScreen(
    person: PersonEntity,
    viewModel: FinanceViewModel,
    transactions: List<TransactionEntity>,
    onBack: () -> Unit,
    showSnackbarWithUndo: (String, () -> Unit) -> Unit
) {
    BackHandler { onBack() }

    val detailSnackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val showLocalUndoSnackbar: (String, () -> Unit) -> Unit = { message, undoAction ->
        coroutineScope.launch {
            detailSnackbarHostState.currentSnackbarData?.dismiss()
            val result = detailSnackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Undo ↩️",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                undoAction()
            }
        }
    }

    var showAddTxDialog by remember { mutableStateOf(false) }
    var selectedDetailTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }

    val personTransactions = remember(transactions, person.name) {
        transactions
            .filter {
                it.isPersonal && it.personName.trim().equals(person.name.trim(), ignoreCase = true)
            }
            .sortedByDescending { it.dateTime }
    }

    val netBalance = remember(personTransactions) {
        val incomeFromPerson = personTransactions
            .filter { it.type == "INCOME" }
            .sumOf {
                val paid = maxOf(it.paidAmount, parseRepayments(it.repaymentsCsv).sumOf { r -> r.amount })
                maxOf(0.0, it.amount - paid)
            }
        val expenseToPerson = personTransactions
            .filter { it.type == "EXPENSE" }
            .sumOf {
                val paid = maxOf(it.paidAmount, parseRepayments(it.repaymentsCsv).sumOf { r -> r.amount })
                maxOf(0.0, it.amount - paid)
            }
        expenseToPerson - incomeFromPerson
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = PrimaryBlue,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("person_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Account List",
                            tint = Color.White
                        )
                    }

                    val avatarLetter = person.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(HeroGlassBg)
                            .border(1.dp, HeroGlassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = avatarLetter,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = person.name,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (!person.name.trim().equals("general", ignoreCase = true)) {
                        IconButton(
                            onClick = { showEditNameDialog = true },
                            modifier = Modifier.testTag("person_detail_edit_name_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Person Name",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = {
                                viewModel.confirmDelete(
                                    title = "Delete Person",
                                    message = "Do you want to delete ${person.name} and all transactions?",
                                    action = {
                                        onBack()
                                        viewModel.deletePersonWithUndo(person, showSnackbarWithUndo)
                                    }
                                )
                            },
                            modifier = Modifier.testTag("person_detail_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete Person",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddTxDialog = true },
                containerColor = FabContainerColor,
                contentColor = FabContentColor,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .border(1.dp, FabBorderColor, RoundedCornerShape(16.dp))
                    .testTag("person_add_transaction_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add New Transaction"
                )
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = detailSnackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
                snackbar = { snackbarData ->
                    Snackbar(
                        snackbarData = snackbarData,
                        containerColor = Color(0xFF1E1E24),
                        contentColor = Color.White,
                        actionColor = Color(0xFF2ECC71),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppCanvasBrush)
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("person_transactions_lazy_list"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = 104.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. TOP SUMMARY CARD: ONLY RECEIVABLE / PAYABLE
                item(key = "person_summary_card") {
                    PersonNetStandingCard(netBalance = netBalance)
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // 2. CLEAN TRANSACTIONS LIST
                if (personTransactions.isEmpty()) {
                    item(key = "person_empty_tx") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                            border = BorderStroke(1.dp, CardBorderSky)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryContainerSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Text(
                                    text = "No transactions yet",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Tap the + button below to add Give or Receive entries.",
                                    fontSize = 12.sp,
                                    color = MutedTextLight,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = personTransactions,
                        key = { _, tx -> tx.id }
                    ) { _, tx ->
                        PersonTransactionListRow(
                            tx = tx,
                            onClick = { selectedDetailTx = tx }
                        )
                    }
                }
            }
        }
    }

    if (showAddTxDialog) {
        AddTransactionForPersonDialog(
            person = person,
            viewModel = viewModel,
            onDismiss = { showAddTxDialog = false }
        )
    }

    selectedDetailTx?.let { tx ->
        PersonTransactionDetailsDialog(
            tx = tx,
            onDismiss = { selectedDetailTx = null },
            onEdit = {
                selectedDetailTx = null
                editingTx = tx
            },
            onDelete = {
                selectedDetailTx = null
                viewModel.confirmDelete(
                    title = "Delete Transaction",
                    message = "Are you sure you want to delete this transaction?",
                    action = {
                        viewModel.deleteTransactionWithUndo(tx, showLocalUndoSnackbar)
                    }
                )
            }
        )
    }

    editingTx?.let { tx ->
        EditPersonTransactionDialog(
            tx = tx,
            viewModel = viewModel,
            onDismiss = { editingTx = null }
        )
    }

    if (showEditNameDialog) {
        EditPersonNameDialog(
            person = person,
            onDismiss = { showEditNameDialog = false },
            onSave = { newName ->
                viewModel.updatePersonName(person, newName)
                showEditNameDialog = false
            }
        )
    }
}

@Composable
private fun PersonNetStandingCard(netBalance: Double) {
    val netAbs = kotlin.math.abs(netBalance)
    val labelText = when {
        netBalance > 0.001 -> "Receivable"
        netBalance < -0.001 -> "Payable"
        else -> "Balanced"
    }
    val amountText = "${formatAmountCompact(netAbs)} tk"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("person_summary_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, HeroCardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heroWaveBackground()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$labelText  :",
                style = MaterialTheme.typography.titleLarge,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = HeroOnSurface
            )

            Text(
                text = amountText,
                style = MaterialTheme.typography.headlineSmall,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = when {
                    netBalance > 0.001 -> HeroIncomeAccent
                    netBalance < -0.001 -> HeroExpenseAccent
                    else -> HeroOnSurface
                }
            )
        }
    }
}

@Composable
private fun PersonTransactionListRow(
    tx: TransactionEntity,
    onClick: () -> Unit
) {
    val dateStr = remember(tx.dateTime) {
        SimpleDateFormat("d MMM yy  hh:mm a", Locale.US).format(Date(tx.dateTime))
    }
    val isInc = tx.type == "INCOME"
    val actionLabel = if (isInc) "Receive" else "Give"
    val amountColor = if (isInc) IncomeGreen else ExpenseRed

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("person_tx_card_${tx.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceLight),
        border = BorderStroke(
            width = 1.dp,
            color = if (isInc) IncomeGreen.copy(alpha = 0.28f) else ExpenseRed.copy(alpha = 0.25f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = amountColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = convertToBengaliNumber(dateStr),
                    color = MutedTextLight,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "${formatAmountCompact(tx.amount)}tk",
                color = amountColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PersonTransactionDetailsDialog(
    tx: TransactionEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isInc = tx.type == "INCOME"
    val actionLabel = if (isInc) "Receive" else "Give"
    val amountColor = if (isInc) IncomeGreen else ExpenseRed
    val badgeBg = if (isInc) IncomeSoftBg else ExpenseSoftBg
    val dateStr = remember(tx.dateTime) {
        SimpleDateFormat("d MMM yy  hh:mm a", Locale.US).format(Date(tx.dateTime))
    }
    val customNote = remember(tx.note) {
        val cleanedNote = tx.note.trim()
        val ignoredDefaults = setOf(
            "give", "receive", "gave money", "received money",
            "টাকা দিয়েছি", "টাকা নিয়েছি", "account"
        )
        when {
            cleanedNote.isNotEmpty() &&
                !cleanedNote.startsWith("From/To ") &&
                cleanedNote.lowercase() !in ignoredDefaults -> cleanedNote
            else -> ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 12.dp)
                .testTag("person_tx_details_dialog"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceLight),
            border = BorderStroke(1.dp, CardBorderSky),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeBg)
                                .border(1.dp, amountColor.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = actionLabel,
                                color = amountColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Transaction Details",
                            color = Color(0xFF0F172A),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("person_tx_detail_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Details",
                            tint = MutedTextLight
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${formatAmountCompact(tx.amount)} tk",
                        color = amountColor,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = convertToBengaliNumber(dateStr),
                        color = MutedTextLight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PrimaryContainerSoft.copy(alpha = 0.45f))
                        .border(1.dp, CardBorderSky, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Details",
                            color = MutedTextLight,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = customNote.ifEmpty { "No details added" },
                            color = if (customNote.isNotEmpty()) Color(0xFF0F172A) else MutedTextLight,
                            fontSize = 14.sp,
                            fontWeight = if (customNote.isNotEmpty()) FontWeight.Medium else FontWeight.Normal
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onEdit,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("person_tx_detail_edit_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Edit",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Button(
                        onClick = onDelete,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("person_tx_detail_delete_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Delete",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

private fun formatAmountCompact(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        convertToBengaliNumber(String.format(Locale.US, "%,.0f", amount))
    } else {
        convertToBengaliNumber(String.format(Locale.US, "%,.2f", amount))
    }
}

@Composable
fun AddTransactionForPersonDialog(
    person: PersonEntity,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var quickAmountInput by remember { mutableStateOf("") }
    var quickDescriptionInput by remember { mutableStateOf("") }
    var quickDateTime by remember { mutableStateOf(System.currentTimeMillis()) }
    var isAmountFocused by remember { mutableStateOf(false) }
    var showMiniCalculator by remember { mutableStateOf(false) }

    val calendar = remember { Calendar.getInstance() }
    val dateSdf = remember { SimpleDateFormat("d MMM yy  hh:mm a", Locale.US) }
    var dateTimeString by remember { mutableStateOf(dateSdf.format(Date(quickDateTime))) }

    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            calendar.timeInMillis = quickDateTime
            calendar.set(Calendar.YEAR, year)
            calendar.set(Calendar.MONTH, month)
            calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)

            TimePickerDialog(
                context,
                { _, hourOfDay, minute ->
                    calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                    calendar.set(Calendar.MINUTE, minute)
                    quickDateTime = calendar.timeInMillis
                    dateTimeString = dateSdf.format(Date(quickDateTime))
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp)
                .padding(vertical = 12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceLight),
            border = BorderStroke(1.dp, CardBorderSky)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "➕ New Entry (${person.name})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )

                OutlinedTextField(
                    value = quickAmountInput,
                    onValueChange = { quickAmountInput = it },
                    label = { Text("Amount (tk)", fontSize = 12.sp) },
                    placeholder = { Text("0", fontSize = 14.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    trailingIcon = {
                        if (isAmountFocused || quickAmountInput.isNotEmpty()) {
                            IconButton(
                                onClick = { showMiniCalculator = true },
                                modifier = Modifier.testTag("person_amount_calc_icon")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Calculate,
                                    contentDescription = stringResource(R.string.cd_open_calculator),
                                    tint = PrimaryBlue
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .onFocusChanged { isAmountFocused = it.isFocused }
                        .testTag("person_tx_amount_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF0F172A),
                        unfocusedTextColor = Color(0xFF0F172A),
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = OutlineLight
                    ),
                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                )

                OutlinedTextField(
                    value = quickDescriptionInput,
                    onValueChange = { quickDescriptionInput = it },
                    label = { Text("Note (Optional)", fontSize = 12.sp) },
                    placeholder = { Text("e.g. lunch, loan", fontSize = 14.sp) },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("person_tx_desc_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF0F172A),
                        unfocusedTextColor = Color(0xFF0F172A),
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = OutlineLight
                    ),
                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            calendar.timeInMillis = quickDateTime
                            datePickerDialog.show()
                        }
                ) {
                    OutlinedTextField(
                        value = convertToBengaliNumber(dateTimeString),
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        label = { Text("Date & Time", fontSize = 11.sp) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = "Select Date & Time",
                                tint = PrimaryBlue
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = Color(0xFF0F172A),
                            disabledBorderColor = OutlineLight,
                            disabledLabelColor = MutedTextLight
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val amt = quickAmountInput.toDoubleOrNull() ?: 0.0
                            if (amt > 0.0) {
                                val desc = quickDescriptionInput.trim().ifEmpty { "Give" }
                                viewModel.savePersonalTransaction(
                                    TransactionEntity(
                                        amount = amt,
                                        type = "EXPENSE",
                                        category = "Account",
                                        dateTime = quickDateTime,
                                        note = desc,
                                        personName = person.name,
                                        isPersonal = true
                                    )
                                )
                                onDismiss()
                                Toast.makeText(context, "Saved!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Please enter a valid amount!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("person_save_gave_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Give", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Button(
                        onClick = {
                            val amt = quickAmountInput.toDoubleOrNull() ?: 0.0
                            if (amt > 0.0) {
                                val desc = quickDescriptionInput.trim().ifEmpty { "Receive" }
                                viewModel.savePersonalTransaction(
                                    TransactionEntity(
                                        amount = amt,
                                        type = "INCOME",
                                        category = "Account",
                                        dateTime = quickDateTime,
                                        note = desc,
                                        personName = person.name,
                                        isPersonal = true
                                    )
                                )
                                onDismiss()
                                Toast.makeText(context, "Saved!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Please enter a valid amount!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("person_save_got_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Receive", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (showMiniCalculator) {
        MiniCalculatorDialog(
            initialAmount = quickAmountInput,
            accentColor = PrimaryBlue,
            onDismiss = { showMiniCalculator = false },
            onApplyResult = { calculated ->
                quickAmountInput = calculated
                showMiniCalculator = false
            }
        )
    }
}

@Composable
fun EditPersonTransactionDialog(
    tx: TransactionEntity,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val initialDescription = remember(tx.note, tx.category) {
        val cleanedNote = tx.note.trim()
        val ignoredDefaults = setOf(
            "give", "receive", "gave money", "received money",
            "টাকা দিয়েছি", "টাকা নিয়েছি", "account"
        )
        when {
            cleanedNote.isNotEmpty() &&
                !cleanedNote.startsWith("From/To ") &&
                cleanedNote.lowercase() !in ignoredDefaults -> cleanedNote
            else -> ""
        }
    }

    var descriptionInput by remember { mutableStateOf(initialDescription) }
    var amountInput by remember {
        mutableStateOf(if (tx.amount % 1.0 == 0.0) tx.amount.toInt().toString() else tx.amount.toString())
    }
    var dateTimeInput by remember { mutableStateOf(viewModel.formatDateTime(tx.dateTime)) }
    var typeInput by remember { mutableStateOf(tx.type) }
    var isAmountFocused by remember { mutableStateOf(false) }
    var showMiniCalculator by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp)
                .padding(vertical = 12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceLight),
            border = BorderStroke(1.dp, CardBorderSky)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "✏️ Edit Entry",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { typeInput = "EXPENSE" },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (typeInput == "EXPENSE") ExpenseRed else PrimaryContainerSoft,
                                contentColor = if (typeInput == "EXPENSE") Color.White else Color(0xFF0F172A)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Give", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        Button(
                            onClick = { typeInput = "INCOME" },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (typeInput == "INCOME") IncomeGreen else PrimaryContainerSoft,
                                contentColor = if (typeInput == "INCOME") Color.White else Color(0xFF0F172A)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Receive", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount (tk)", fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        trailingIcon = {
                            if (isAmountFocused || amountInput.isNotEmpty()) {
                                IconButton(
                                    onClick = { showMiniCalculator = true },
                                    modifier = Modifier.testTag("edit_person_amount_calc_icon")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Calculate,
                                        contentDescription = stringResource(R.string.cd_open_calculator),
                                        tint = PrimaryBlue
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .onFocusChanged { isAmountFocused = it.isFocused },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF0F172A),
                            unfocusedTextColor = Color(0xFF0F172A),
                            focusedBorderColor = PrimaryBlue,
                            unfocusedBorderColor = OutlineLight
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                    )

                    OutlinedTextField(
                        value = descriptionInput,
                        onValueChange = { descriptionInput = it },
                        label = { Text("Note (Optional)", fontSize = 11.sp) },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF0F172A),
                            unfocusedTextColor = Color(0xFF0F172A),
                            focusedBorderColor = PrimaryBlue,
                            unfocusedBorderColor = OutlineLight
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                    )

                    val calendar = Calendar.getInstance()
                    if (dateTimeInput.isNotEmpty()) {
                        try {
                            calendar.timeInMillis = viewModel.parseDateTime(dateTimeInput)
                        } catch (_: Exception) {}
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
                                    val sdf = SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault())
                                    dateTimeInput = sdf.format(calendar.time)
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

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { datePickerDialog.show() }
                    ) {
                        OutlinedTextField(
                            value = dateTimeInput,
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            label = { Text("Date & Time", fontSize = 11.sp) },
                            trailingIcon = {
                                Icon(Icons.Default.DateRange, contentDescription = "Select Date", tint = PrimaryBlue)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                disabledTextColor = Color(0xFF0F172A),
                                disabledBorderColor = OutlineLight,
                                disabledLabelColor = MutedTextLight
                            ),
                            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", fontSize = 12.sp, color = MutedTextLight)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val finalAmt = amountInput.toDoubleOrNull() ?: tx.amount
                            if (finalAmt <= 0.0) {
                                Toast.makeText(context, "Please enter a valid amount!", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val finalDesc = descriptionInput.trim().ifEmpty {
                                if (typeInput == "INCOME") "Receive" else "Give"
                            }
                            val finalTime = viewModel.parseDateTime(dateTimeInput)

                            viewModel.updatePersonalTransaction(
                                tx.copy(
                                    amount = finalAmt,
                                    type = typeInput,
                                    category = "Account",
                                    note = finalDesc,
                                    dateTime = finalTime
                                )
                            )
                            onDismiss()
                            Toast.makeText(context, "Updated!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Save", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showMiniCalculator) {
        MiniCalculatorDialog(
            initialAmount = amountInput,
            accentColor = PrimaryBlue,
            onDismiss = { showMiniCalculator = false },
            onApplyResult = { calculated ->
                amountInput = calculated
                showMiniCalculator = false
            }
        )
    }
}

@Composable
fun EditPersonNameDialog(
    person: PersonEntity,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var editPersonNameInput by remember(person.id, person.name) { mutableStateOf(person.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Edit Name",
                color = Color(0xFF0F172A),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        },
        text = {
            OutlinedTextField(
                value = editPersonNameInput,
                onValueChange = { editPersonNameInput = it },
                placeholder = { Text("Enter new name", fontSize = 14.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF0F172A),
                    unfocusedTextColor = Color(0xFF0F172A),
                    focusedBorderColor = PrimaryBlue,
                    unfocusedBorderColor = OutlineLight
                ),
                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val newName = editPersonNameInput.trim()
                    if (newName.isNotEmpty()) {
                        onSave(newName)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Save", color = Color.White, fontSize = 12.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedTextLight, fontSize = 12.sp)
            }
        },
        containerColor = SurfaceLight,
        shape = RoundedCornerShape(16.dp)
    )
}
