package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.FinanceViewModel
import com.example.PersonEntity
import com.example.TransactionEntity
import com.example.convertToBengaliNumber
import com.example.parseRepayments
import com.example.ui.components.heroWaveBackground
import com.example.ui.theme.CardBorderSky
import com.example.ui.theme.HeroCardBorder
import com.example.ui.theme.HeroCardTrack
import com.example.ui.theme.HeroExpenseAccent
import com.example.ui.theme.HeroGlassBg
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroIncomeAccent
import com.example.ui.theme.HeroOnSurface
import com.example.ui.theme.HeroOnSurfaceMuted
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SurfaceLight
import java.util.Locale

private data class PersonDuesModel(
    val person: PersonEntity,
    val netBalance: Double
)

private data class DuesLedgerSummary(
    val personDuesList: List<PersonDuesModel>,
    val totalReceivable: Double,
    val totalPayable: Double
) {
    val netStanding: Double get() = totalReceivable - totalPayable
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DuesLedgerSessionView(
    viewModel: FinanceViewModel,
    transactions: List<TransactionEntity>,
    persons: List<PersonEntity>,
    showSnackbarWithUndo: (String, () -> Unit) -> Unit
) {
    val context = LocalContext.current

    var showEditPersonDialog by remember { mutableStateOf(false) }
    var personToEdit by remember { mutableStateOf<PersonEntity?>(null) }

    val ledgerSummary = remember(persons, transactions) {
        val personalByPerson = transactions
            .asSequence()
            .filter { it.isPersonal }
            .groupBy { it.personName.trim().lowercase() }

        var totalReceivable = 0.0
        var totalPayable = 0.0

        val duesList = persons.map { person ->
            val personTx = personalByPerson[person.name.trim().lowercase()].orEmpty()
            var incomeFromPerson = 0.0
            var expenseToPerson = 0.0
            personTx.forEach { tx ->
                val paid = maxOf(tx.paidAmount, parseRepayments(tx.repaymentsCsv).sumOf { r -> r.amount })
                val remaining = maxOf(0.0, tx.amount - paid)
                if (tx.type == "INCOME") {
                    incomeFromPerson += remaining
                } else if (tx.type == "EXPENSE") {
                    expenseToPerson += remaining
                }
            }
            totalReceivable += expenseToPerson
            totalPayable += incomeFromPerson

            PersonDuesModel(
                person = person,
                netBalance = expenseToPerson - incomeFromPerson
            )
        }

        DuesLedgerSummary(
            personDuesList = duesList,
            totalReceivable = totalReceivable,
            totalPayable = totalPayable
        )
    }

    val totalReceivable = ledgerSummary.totalReceivable
    val totalPayable = ledgerSummary.totalPayable
    val netStanding = ledgerSummary.netStanding
    val personDuesList = ledgerSummary.personDuesList

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val netStandingAbs = if (netStanding >= 0.0) netStanding else -netStanding
        val netPrefix = if (netStanding >= 0.0) "৳ " else "-৳ "
        val totalDuesVolume = (totalReceivable + totalPayable).coerceAtLeast(1.0)
        val receivableProgress = (totalReceivable / totalDuesVolume).toFloat().coerceIn(0f, 1f)

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(1.dp, HeroCardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heroWaveBackground()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Net Status",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = HeroOnSurfaceMuted
                        )
                        Text(
                            text = netPrefix + convertToBengaliNumber(String.format(Locale.US, "%,.0f", netStandingAbs)),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (netStanding < 0.0) HeroExpenseAccent else HeroOnSurface
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(HeroGlassBg)
                            .border(1.dp, HeroGlassBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("👥", fontSize = 18.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Receivable",
                            style = MaterialTheme.typography.labelMedium,
                            color = HeroOnSurfaceMuted
                        )
                        Text(
                            text = "৳ " + String.format(Locale.US, "%,.0f", totalReceivable),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = HeroIncomeAccent
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Payable",
                            style = MaterialTheme.typography.labelMedium,
                            color = HeroOnSurfaceMuted
                        )
                        Text(
                            text = "৳ " + String.format(Locale.US, "%,.0f", totalPayable),
                            style = MaterialTheme.typography.titleMedium,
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
                        Text(
                            text = "Receivable Ratio",
                            style = MaterialTheme.typography.labelSmall,
                            color = HeroOnSurfaceMuted
                        )
                        Text(
                            text = "${(receivableProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = HeroOnSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { receivableProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = HeroIncomeAccent,
                        trackColor = HeroCardTrack
                    )
                }
            }
        }

        Text(
            text = "📋 People Dues List",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            modifier = Modifier.padding(top = 4.dp)
        )

        if (persons.isEmpty()) {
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
                    Text("👥", fontSize = 32.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No people found!",
                        color = Color(0xFF475569),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Click the floating action button (+) at the bottom right corner to add a new person to start tracking individual debts and dues.",
                        color = Color(0xFF64748B),
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                personDuesList.forEach { model ->
                    val person = model.person
                    val netBalance = model.netBalance

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("person_card_${person.id}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (netBalance > 0) Color(0xFF2E7D32).copy(alpha = 0.28f) else if (netBalance < 0) Color(0xFFC62828).copy(alpha = 0.28f) else CardBorderSky
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { viewModel.selectedAccountPersonId = person.id },
                                    onLongClick = {
                                        viewModel.confirmDelete(
                                            title = "Delete Person Confirmation",
                                            message = "Do you want to delete ${person.name} and all of their transactions?",
                                            action = {
                                                viewModel.deletePersonWithUndo(person, showSnackbarWithUndo)
                                            }
                                        )
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                val avatarChar = if (person.name.trim().isNotEmpty()) person.name.trim()[0].toString() else "?"
                                val avatarBgColor = if (netBalance > 0) Color(0xFF2E7D32).copy(alpha = 0.12f) else if (netBalance < 0) Color(0xFFC62828).copy(alpha = 0.12f) else Color(0xFFF1F5F9)
                                val avatarTextColor = if (netBalance > 0) Color(0xFF2E7D32) else if (netBalance < 0) Color(0xFFC62828) else Color(0xFF0F172A)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(avatarBgColor)
                                ) {
                                    Text(
                                        text = avatarChar,
                                        color = avatarTextColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = person.name,
                                        color = Color(0xFF0F172A),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    val netText = if (netBalance > 0) {
                                        "Receivable: " + convertToBengaliNumber(String.format(Locale.US, "%,.0f", netBalance)) + "tk"
                                    } else if (netBalance < 0) {
                                        "Payable: " + convertToBengaliNumber(String.format(Locale.US, "%,.0f", -netBalance)) + "tk"
                                    } else {
                                        "Balanced"
                                    }
                                    val netColor = if (netBalance > 0) Color(0xFF2E7D32) else if (netBalance < 0) Color(0xFFC62828) else Color(0xFF64748B)
                                    Text(
                                        text = netText,
                                        color = netColor,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!person.name.trim().equals("general", ignoreCase = true)) {
                                    IconButton(
                                        onClick = {
                                            personToEdit = person
                                            showEditPersonDialog = true
                                        },
                                        modifier = Modifier.testTag("edit_person_name_${person.id}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryBlue.copy(alpha = 0.08f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit Person Name",
                                                tint = PrimaryBlue,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Open Person Account",
                                    tint = PrimaryBlue.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (viewModel.showAddPersonDialog) {
        Dialog(onDismissRequest = { viewModel.showAddPersonDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "👥 Add New Person",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    OutlinedTextField(
                        value = viewModel.newPersonNameInput,
                        onValueChange = { viewModel.newPersonNameInput = it },
                        placeholder = { Text("Enter name...", fontSize = 14.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF0F172A),
                            unfocusedTextColor = Color(0xFF0F172A),
                            focusedBorderColor = Color(0xFF2E7D32),
                            unfocusedBorderColor = Color(0xFFCBD5E1)
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { viewModel.showAddPersonDialog = false }) {
                            Text("Cancel", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                if (viewModel.newPersonNameInput.trim().isNotEmpty()) {
                                    viewModel.addPerson()
                                    viewModel.showAddPersonDialog = false
                                    Toast.makeText(context, "New person added successfully!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Please enter a valid name!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Save 💾", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showEditPersonDialog && personToEdit != null) {
        EditPersonNameDialog(
            person = personToEdit!!,
            onDismiss = {
                showEditPersonDialog = false
                personToEdit = null
            },
            onSave = { newName ->
                viewModel.updatePersonName(personToEdit!!, newName)
                showEditPersonDialog = false
                personToEdit = null
            }
        )
    }
}
