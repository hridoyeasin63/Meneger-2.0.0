package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDatabase
import com.example.data.MarketItemRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.FirestoreSyncRepository
import com.example.ui.BudgetTabContent
import com.example.ui.MarketApp
import com.example.ui.MarketViewModel
import com.example.ui.components.AppHeader
import com.example.ui.components.TrashBinDialog
import com.example.ui.screens.DoubleTapDetailsDialog
import com.example.ui.screens.DuesLedgerSessionView
import com.example.ui.screens.NoticeSessionView
import com.example.ui.screens.PersonAccountDetailScreen
import com.example.ui.screens.TrackerSessionView
import com.example.ui.theme.AdvancedExpenseTrackerTheme
import com.example.ui.theme.AppCanvasBrush
import com.example.ui.theme.FabBorderColor
import com.example.ui.theme.FabContainerColor
import com.example.ui.theme.FabContentColor
import com.example.ui.theme.HeroCardBorder
import com.example.ui.theme.HeroOnSurface
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.OnPrimaryContainerSoft
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SoftFabBorder
import com.example.ui.theme.SoftFabContainer
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.ExpenseViewModelFactory
import kotlinx.coroutines.launch
import java.util.Locale

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun initFirebase(context: Context) {
    MenegerApplication.initFirebase(context)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        initFirebase(this)

        setContent {
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    try {
                        val activity = view.context.findActivity() ?: this@MainActivity
                        WindowCompat.getInsetsController(activity.window, view).isAppearanceLightStatusBars = false
                    } catch (e: Throwable) {
                        e.printStackTrace()
                    }
                }
            }

            val context = LocalContext.current
            val db = remember { FinanceDatabase.getDatabase(context, "Default") }
            val marketDb = remember { AppDatabase.getDatabase(context) }
            val localDb = remember { com.example.data.local.AppDatabase.getDatabase(context) }
            val userPrefsRepo = remember { UserPreferencesRepository(context) }
            val firestoreSyncRepo = remember { FirestoreSyncRepository(context) }
            val viewModelFactory = remember {
                FinanceViewModelFactory(
                    db.financeDao(),
                    marketDb.marketItemDao(),
                    localDb.categoryDao(),
                    localDb.expenseDao(),
                    userPrefsRepo,
                    firestoreSyncRepo,
                    context.applicationContext
                )
            }

            AdvancedExpenseTrackerTheme(
                darkTheme = false,
                dynamicColor = false
            ) {
                val viewModel: FinanceViewModel = viewModel(factory = viewModelFactory)
                FinanceApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun FinanceApp(viewModel: FinanceViewModel) {
    val context = LocalContext.current
    val marketViewModel: MarketViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val db = AppDatabase.getDatabase(context.applicationContext)
                return MarketViewModel(MarketItemRepository(db.marketItemDao())) as T
            }
        }
    )
    val expenseViewModel: ExpenseViewModel = viewModel(
        factory = ExpenseViewModelFactory(
            ExpenseRepository(
                com.example.data.local.AppDatabase.getDatabase(context).categoryDao(),
                com.example.data.local.AppDatabase.getDatabase(context).expenseDao()
            ),
            UserPreferencesRepository(context)
        )
    )

    val transactionsState by viewModel.transactions.collectAsStateWithLifecycle()
    val noticesState by viewModel.notices.collectAsStateWithLifecycle()
    val personsState by viewModel.persons.collectAsStateWithLifecycle()

    var showDrawer by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showTrashBinDialog by remember { mutableStateOf(false) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(viewModel.backupJsonText.toByteArray(Charsets.UTF_8))
                    outputStream.flush()
                }
                Toast.makeText(context, "ব্যাকআপ ফাইল সফলভাবে সংরক্ষণ করা হয়েছে! 💾", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "ভুল হয়েছে: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val jsonText = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    coroutineScope.launch {
                        val success = viewModel.restoreFromJsonString(jsonText)
                        if (success) {
                            Toast.makeText(context, "ডাটা সফলভাবে রিস্টোর করা হয়েছে! 🔄", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "রিস্টোর করা যায়নি। দয়া করে সঠিক ব্যাকআপ ফাইল নির্বাচন করুন।", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "ফাইল পড়তে সমস্যা হয়েছে: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val showSnackbarWithUndo: (String, () -> Unit) -> Unit = { message, undoAction ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Undo ↩️",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                undoAction()
            }
        }
    }

    val cloudToastEvent = viewModel.cloudToastEvent
    LaunchedEffect(cloudToastEvent) {
        val msg = cloudToastEvent?.second
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.flushPendingCloudSync(fromBackground = false)
                Lifecycle.Event.ON_STOP -> viewModel.flushPendingCloudSync(fromBackground = true)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (viewModel.showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.showDeleteConfirmDialog = false },
            title = {
                Text(
                    text = viewModel.deleteConfirmTitle,
                    color = Color(0xFF0F172A),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = viewModel.deleteConfirmMessage,
                    color = Color(0xFF475569),
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.pendingDeleteAction?.invoke()
                        viewModel.showDeleteConfirmDialog = false
                        viewModel.pendingDeleteAction = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE74C3C))
                ) {
                    Text("Yes, Delete", color = Color(0xFF0F172A))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.showDeleteConfirmDialog = false
                        viewModel.pendingDeleteAction = null
                    }
                ) {
                    Text("Cancel", color = Color(0xFF64748B))
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp)
        )
    }

    val selectedAccountPerson = remember(viewModel.currentTab, viewModel.selectedAccountPersonId, personsState) {
        if (viewModel.currentTab == "ACCOUNT" && viewModel.selectedAccountPersonId != null) {
            personsState.find { it.id == viewModel.selectedAccountPersonId }
        } else {
            null
        }
    }

    LaunchedEffect(viewModel.currentTab) {
        if (viewModel.currentTab != "ACCOUNT") {
            viewModel.selectedAccountPersonId = null
        }
    }

    if (selectedAccountPerson != null) {
        PersonAccountDetailScreen(
            person = selectedAccountPerson,
            viewModel = viewModel,
            transactions = transactionsState,
            onBack = { viewModel.selectedAccountPersonId = null },
            showSnackbarWithUndo = showSnackbarWithUndo
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                BottomNavigationBar(
                    activeTab = viewModel.currentTab,
                    onTabSelected = {
                        viewModel.selectedAccountPersonId = null
                        viewModel.currentTab = it
                    }
                )
            },
            floatingActionButtonPosition = if (viewModel.currentTab == "BAZAR" && marketViewModel.isSelectionMode && marketViewModel.selectedItemIds.isNotEmpty()) {
                FabPosition.Center
            } else {
                FabPosition.End
            },
            floatingActionButton = {
                when (viewModel.currentTab) {
                    "NOTICE" -> {
                        FloatingActionButton(
                            onClick = { viewModel.showAddNoticeDialog = true },
                            containerColor = FabContainerColor,
                            contentColor = FabContentColor,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .border(1.dp, FabBorderColor, RoundedCornerShape(16.dp))
                                .testTag("add_note_fab")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add New Note")
                        }
                    }
                    "ACCOUNT" -> {
                        FloatingActionButton(
                            onClick = { viewModel.showAddPersonDialog = true },
                            containerColor = FabContainerColor,
                            contentColor = FabContentColor,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .border(1.dp, FabBorderColor, RoundedCornerShape(16.dp))
                                .testTag("add_person_fab")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add New Person")
                        }
                    }
                    "TRACKER" -> {
                        FloatingActionButton(
                            onClick = {
                                viewModel.cancelEditing()
                                viewModel.activeFormType = "EXPENSE"
                                viewModel.resetTrackerFormDateTime()
                                viewModel.showAddTransactionDialog = true
                            },
                            containerColor = FabContainerColor,
                            contentColor = FabContentColor,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .border(1.dp, FabBorderColor, RoundedCornerShape(16.dp))
                                .testTag("add_transaction_fab")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add Transaction")
                        }
                    }
                    "BAZAR" -> {
                        val items by marketViewModel.items.collectAsStateWithLifecycle()
                        val isSelectionMode = marketViewModel.isSelectionMode
                        val selectedItemIds = marketViewModel.selectedItemIds

                        if (isSelectionMode && selectedItemIds.isNotEmpty()) {
                            val selectedItems = items.filter { it.id in selectedItemIds }
                            val totalPushAmount = selectedItems
                                .filter { it.isActive }
                                .sumOf { if (it.actualPrice > 0.0) it.actualPrice else it.targetPrice }

                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FloatingActionButton(
                                    onClick = {
                                        selectedItems.forEach { item ->
                                            marketViewModel.updateItemActiveStatus(item, isActive = false)
                                        }
                                    },
                                    containerColor = SoftFabContainer,
                                    contentColor = OnPrimaryContainerSoft,
                                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .border(1.dp, SoftFabBorder, RoundedCornerShape(14.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(imageVector = Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(text = "অফ (Off)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                FloatingActionButton(
                                    onClick = {
                                        selectedItems.forEach { item ->
                                            marketViewModel.updateItemActiveStatus(item, isActive = true)
                                        }
                                    },
                                    containerColor = Color(0xFFDCFCE7),
                                    contentColor = IncomeGreen,
                                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .border(1.dp, Color(0xFFBBF7D0), RoundedCornerShape(14.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(text = "অন (On)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                FloatingActionButton(
                                    onClick = {
                                        val activeSelectedItems = selectedItems.filter { it.isActive }
                                        if (activeSelectedItems.isEmpty()) {
                                            Toast.makeText(context, "কোনো হিসাব অন থাকা আইটেম সিলেক্ট করা নেই!", Toast.LENGTH_SHORT).show()
                                        } else {
                                            val noteBuilder = activeSelectedItems.joinToString("") { item ->
                                                val price = if (item.actualPrice > 0.0) item.actualPrice else item.targetPrice
                                                "${item.description} (${item.quantity}) - ৳${if (price % 1.0 == 0.0) price.toInt() else price}\n"
                                            }

                                            try {
                                                viewModel.cancelEditing()
                                                viewModel.amountInput = if (totalPushAmount % 1.0 == 0.0) totalPushAmount.toInt().toString() else totalPushAmount.toString()
                                                viewModel.categoryInput = "বাজার"
                                                viewModel.noteInput = noteBuilder
                                                viewModel.activeFormType = "EXPENSE"
                                                viewModel.selectedPersonName = "General"
                                                viewModel.resetTrackerFormDateTime()

                                                activeSelectedItems.forEach { item ->
                                                    if (item.actualPrice == 0.0) {
                                                        marketViewModel.updateActualPrice(item, item.targetPrice)
                                                    }
                                                }

                                                viewModel.currentTab = "TRACKER"
                                                viewModel.showAddTransactionDialog = true

                                                Toast.makeText(context, "ট্রেকার ডায়লগে বাজার তালিকা যুক্ত করা হয়েছে! 🛒", Toast.LENGTH_LONG).show()

                                                marketViewModel.isSelectionMode = false
                                                marketViewModel.selectedItemIds = emptySet()
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "ত্রুটি: ${e.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    containerColor = FabContainerColor,
                                    contentColor = FabContentColor,
                                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .border(1.dp, FabBorderColor, RoundedCornerShape(14.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(imageVector = Icons.Default.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "ট্রেকারে যুক্ত (৳${convertToBengaliNumber(String.format(Locale.US, "%,.0f", totalPushAmount))})",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else {
                            FloatingActionButton(
                                onClick = { marketViewModel.showAddItemDialog = true },
                                containerColor = FabContainerColor,
                                contentColor = FabContentColor,
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .border(1.dp, FabBorderColor, RoundedCornerShape(16.dp))
                                    .testTag("add_bazar_item_fab")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Bazar Item")
                            }
                        }
                    }
                }
            },
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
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
            var mainDragX by remember { mutableStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppCanvasBrush)
                    .padding(innerPadding)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { mainDragX = 0f },
                            onDragEnd = {
                                if (mainDragX < -100f) {
                                    showDrawer = true
                                }
                            },
                            onDragCancel = { mainDragX = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                mainDragX += dragAmount
                                if (mainDragX < -100f) {
                                    showDrawer = true
                                }
                            }
                        )
                    }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppHeader(
                        viewModel = viewModel,
                        onBackupClick = {
                            viewModel.backupJsonText = viewModel.generateBackupJsonString()
                            createDocumentLauncher.launch("finance_backup.json")
                        },
                        onRestoreClick = {
                            openDocumentLauncher.launch(arrayOf("*/*"))
                        },
                        showDrawer = showDrawer,
                        onShowDrawerChange = { showDrawer = it },
                        onOpenTrashClick = { showTrashBinDialog = true }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        AnimatedContent(
                            targetState = viewModel.currentTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tabChange"
                        ) { targetTab ->
                            when (targetTab) {
                                "ACCOUNT" -> {
                                    val filteredPersons = remember(personsState) {
                                        personsState.filter {
                                            !it.name.trim().equals("সাধারণ", ignoreCase = true) &&
                                                !it.name.trim().equals("general", ignoreCase = true) &&
                                                it.name.trim().isNotEmpty()
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        DuesLedgerSessionView(
                                            viewModel = viewModel,
                                            transactions = transactionsState,
                                            persons = filteredPersons,
                                            showSnackbarWithUndo = showSnackbarWithUndo
                                        )
                                        Spacer(modifier = Modifier.height(40.dp))
                                    }
                                }
                                "TRACKER" -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        TrackerSessionView(
                                            viewModel = viewModel,
                                            transactions = transactionsState,
                                            showSnackbarWithUndo = showSnackbarWithUndo
                                        )
                                        Spacer(modifier = Modifier.height(40.dp))
                                    }
                                }
                                "NOTICE" -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        NoticeSessionView(
                                            viewModel = viewModel,
                                            notices = noticesState,
                                            showSnackbarWithUndo = showSnackbarWithUndo
                                        )
                                        Spacer(modifier = Modifier.height(40.dp))
                                    }
                                }
                                "BAZAR" -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        MarketApp(viewModel = marketViewModel, financeViewModel = viewModel)
                                    }
                                }
                                "BUDGET" -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        BudgetTabContent(viewModel = expenseViewModel)
                                    }
                                }
                            }
                        }
                    }
                }

                viewModel.selectedTransactionForDetails?.let { tx ->
                    DoubleTapDetailsDialog(
                        transaction = tx,
                        onDismiss = { viewModel.selectedTransactionForDetails = null }
                    )
                }

                if (showTrashBinDialog) {
                    TrashBinDialog(
                        viewModel = viewModel,
                        onDismiss = { showTrashBinDialog = false }
                    )
                }
            }
        }
    }
}

@Composable
fun BottomNavigationBar(activeTab: String, onTabSelected: (String) -> Unit) {
    Surface(
        color = PrimaryBlue,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = HeroCardBorder, thickness = 1.dp)
            NavigationBar(
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                val navItemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = HeroOnSurface,
                    unselectedIconColor = Color.White.copy(alpha = 0.72f),
                    selectedTextColor = HeroOnSurface,
                    unselectedTextColor = Color.White.copy(alpha = 0.78f),
                    indicatorColor = Color.White.copy(alpha = 0.26f)
                )

                NavigationBarItem(
                    selected = activeTab == "NOTICE",
                    onClick = { onTabSelected("NOTICE") },
                    icon = { Icon(imageVector = Icons.Default.EditNote, contentDescription = "Notebook", modifier = Modifier.size(23.dp)) },
                    label = { Text("Notebook", fontSize = 10.sp, fontWeight = if (activeTab == "NOTICE") FontWeight.Bold else FontWeight.Medium) },
                    colors = navItemColors
                )

                NavigationBarItem(
                    selected = activeTab == "ACCOUNT",
                    onClick = { onTabSelected("ACCOUNT") },
                    icon = { Icon(imageVector = Icons.Default.People, contentDescription = "Account", modifier = Modifier.size(22.dp)) },
                    label = { Text("Account", fontSize = 10.sp, fontWeight = if (activeTab == "ACCOUNT") FontWeight.Bold else FontWeight.Medium) },
                    colors = navItemColors
                )

                NavigationBarItem(
                    selected = activeTab == "TRACKER",
                    onClick = { onTabSelected("TRACKER") },
                    icon = { Icon(imageVector = Icons.Default.AccountBalanceWallet, contentDescription = "Tracker", modifier = Modifier.size(22.dp)) },
                    label = { Text("Tracker", fontSize = 10.sp, fontWeight = if (activeTab == "TRACKER") FontWeight.Bold else FontWeight.Medium) },
                    colors = navItemColors
                )

                NavigationBarItem(
                    selected = activeTab == "BAZAR",
                    onClick = { onTabSelected("BAZAR") },
                    icon = { Icon(imageVector = Icons.Default.ShoppingCart, contentDescription = "Bazar", modifier = Modifier.size(22.dp)) },
                    label = { Text("Bazar", fontSize = 10.sp, fontWeight = if (activeTab == "BAZAR") FontWeight.Bold else FontWeight.Medium) },
                    colors = navItemColors
                )

                NavigationBarItem(
                    selected = activeTab == "BUDGET",
                    onClick = { onTabSelected("BUDGET") },
                    icon = { Icon(imageVector = Icons.Default.PieChart, contentDescription = "Budget", modifier = Modifier.size(22.dp)) },
                    label = { Text("Budget", fontSize = 10.sp, fontWeight = if (activeTab == "BUDGET") FontWeight.Bold else FontWeight.Medium) },
                    colors = navItemColors
                )
            }
        }
    }
}
