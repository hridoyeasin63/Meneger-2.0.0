package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.FinanceViewModel
import com.example.NoticeEntity
import com.example.convertToBengaliNumber
import com.example.ui.theme.CardBorderSky
import com.example.ui.theme.FabBorderColor
import com.example.ui.theme.FabContainerColor
import com.example.ui.theme.FabContentColor
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerSoft
import com.example.ui.theme.SoftFabContainer
import com.example.ui.theme.SurfaceLight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NoteChecklistItem(
    val isChecked: Boolean = false,
    val text: String = ""
)

private fun splitNoteContent(rawContent: String): Pair<String, String> {
    return if (rawContent.contains("===NOTE_TITLE===")) {
        rawContent.substringBefore("===NOTE_TITLE===") to rawContent.substringAfter("===NOTE_TITLE===")
    } else {
        "" to rawContent
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoticeSessionView(
    viewModel: FinanceViewModel,
    notices: List<NoticeEntity>,
    showSnackbarWithUndo: (String, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    var noticeContentInputState by remember(viewModel.showAddNoticeDialog, viewModel.editingNotice) {
        mutableStateOf(TextFieldValue(viewModel.noticeContentInput))
    }

    var isChecklistMode by remember(viewModel.showAddNoticeDialog, viewModel.editingNotice) {
        val raw = viewModel.noticeContentInput
        mutableStateOf(raw.contains("[ ]") || raw.contains("[x]") || raw.contains("[X]"))
    }

    val checklistItems = remember(viewModel.showAddNoticeDialog, viewModel.editingNotice) {
        val list = mutableStateListOf<NoteChecklistItem>()
        viewModel.noticeContentInput.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("[ ]")) {
                list.add(NoteChecklistItem(false, line.substringAfter("[ ]")))
            } else if (trimmed.startsWith("[x]") || trimmed.startsWith("[X]")) {
                list.add(NoteChecklistItem(true, line.substringAfter("[x]").substringAfter("[X]")))
            } else if (line.isNotEmpty()) {
                list.add(NoteChecklistItem(false, line))
            }
        }
        if (list.isEmpty()) {
            list.add(NoteChecklistItem(false, ""))
        }
        list
    }

    if (viewModel.showAddNoticeDialog) {
        Dialog(
            onDismissRequest = {
                viewModel.showAddNoticeDialog = false
                viewModel.editingNotice = null
                viewModel.noticeTitleInput = ""
                viewModel.noticeContentInput = ""
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 580.dp)
                    .padding(vertical = 12.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val dialogTitle = if (viewModel.editingNotice != null) "📓 Edit Note" else "📓 New Note & Checklist"
                        Text(
                            text = dialogTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        IconButton(
                            onClick = {
                                viewModel.showAddNoticeDialog = false
                                viewModel.editingNotice = null
                                viewModel.noticeTitleInput = ""
                                viewModel.noticeContentInput = ""
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Text("❌", fontSize = 12.sp)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF1F5F9))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (!isChecklistMode) Color.White else Color.Transparent)
                                .clickable {
                                    if (isChecklistMode) {
                                        val combined = checklistItems.joinToString("\n") { it.text }
                                        noticeContentInputState = TextFieldValue(combined)
                                        viewModel.noticeContentInput = combined
                                        isChecklistMode = false
                                    }
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Text",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!isChecklistMode) PrimaryBlue else Color(0xFF64748B)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isChecklistMode) Color.White else Color.Transparent)
                                .clickable {
                                    if (!isChecklistMode) {
                                        val lines = noticeContentInputState.text.lines()
                                        checklistItems.clear()
                                        lines.forEach { line ->
                                            val trimmed = line.trim()
                                            if (trimmed.startsWith("[ ]")) {
                                                checklistItems.add(NoteChecklistItem(false, line.substringAfter("[ ]")))
                                            } else if (trimmed.startsWith("[x]") || trimmed.startsWith("[X]")) {
                                                checklistItems.add(NoteChecklistItem(true, line.substringAfter("[x]").substringAfter("[X]")))
                                            } else {
                                                checklistItems.add(NoteChecklistItem(false, line))
                                            }
                                        }
                                        if (checklistItems.isEmpty()) {
                                            checklistItems.add(NoteChecklistItem(false, ""))
                                        }
                                        isChecklistMode = true
                                    }
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Checklist",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isChecklistMode) PrimaryBlue else Color(0xFF64748B)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = viewModel.noticeTitleInput,
                        onValueChange = { viewModel.noticeTitleInput = it },
                        placeholder = { Text("Note Title", fontSize = 13.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF0F172A),
                            unfocusedTextColor = Color(0xFF0F172A),
                            focusedBorderColor = PrimaryBlue,
                            unfocusedBorderColor = Color(0xFFCBD5E1)
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                    )

                    if (!isChecklistMode) {
                        OutlinedTextField(
                            value = noticeContentInputState,
                            onValueChange = {
                                noticeContentInputState = it
                                viewModel.noticeContentInput = it.text
                            },
                            placeholder = { Text("Enter note details here...", fontSize = 13.sp) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(0xFF0F172A),
                                unfocusedTextColor = Color(0xFF0F172A),
                                focusedBorderColor = PrimaryBlue,
                                unfocusedBorderColor = Color(0xFFCBD5E1)
                            ),
                            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Checklist Items:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )

                            checklistItems.forEachIndexed { index, item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = item.isChecked,
                                        onCheckedChange = { checked ->
                                            checklistItems[index] = item.copy(isChecked = checked)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = PrimaryBlue),
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    OutlinedTextField(
                                        value = item.text,
                                        onValueChange = { txt ->
                                            checklistItems[index] = item.copy(text = txt)
                                        },
                                        placeholder = { Text("Item name...", fontSize = 12.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        textStyle = LocalTextStyle.current.copy(
                                            fontSize = 13.sp,
                                            textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (item.isChecked) Color(0xFF94A3B8) else Color(0xFF0F172A)
                                        ),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        keyboardActions = KeyboardActions(onNext = {
                                            checklistItems.add(index + 1, NoteChecklistItem(false, ""))
                                        }),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = PrimaryBlue,
                                            unfocusedBorderColor = Color(0xFFE2E8F0)
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = {
                                            if (checklistItems.size > 1) {
                                                checklistItems.removeAt(index)
                                            } else {
                                                checklistItems[0] = NoteChecklistItem(false, "")
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Delete Item",
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { checklistItems.add(NoteChecklistItem(false, "")) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFEFF6FF))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Add Checklist Item",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (isChecklistMode) {
                                val validItems = checklistItems.filter { it.text.isNotBlank() }
                                viewModel.noticeContentInput = if (validItems.isNotEmpty()) {
                                    validItems.joinToString("\n") { (if (it.isChecked) "[x] " else "[ ] ") + it.text }
                                } else {
                                    ""
                                }
                            } else {
                                viewModel.noticeContentInput = noticeContentInputState.text
                            }

                            if (viewModel.noticeContentInput.trim().isEmpty() && viewModel.noticeTitleInput.trim().isEmpty()) {
                                Toast.makeText(context, "Please enter a title or note details!", Toast.LENGTH_SHORT).show()
                            } else {
                                val msg = if (viewModel.editingNotice != null) "Note updated! 📓" else "Note saved! 📓"
                                viewModel.saveNotice()
                                viewModel.showAddNoticeDialog = false
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FabContainerColor,
                            contentColor = FabContentColor
                        ),
                        border = BorderStroke(1.dp, FabBorderColor),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        val buttonText = if (viewModel.editingNotice != null) "Update Note 📓" else "Save Note 📓"
                        Text(buttonText, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    var selectedNoticeForDetail by remember { mutableStateOf<NoticeEntity?>(null) }
    var isReorderMode by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isReorderMode) "Reorder Mode (Move Up/Down)" else "📋 Saved Notes (${notices.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (isReorderMode) Color(0xFFD97706) else Color(0xFF0F172A),
                modifier = Modifier.weight(1f)
            )

            if (notices.isNotEmpty()) {
                TextButton(
                    onClick = { isReorderMode = !isReorderMode },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(
                        imageVector = if (isReorderMode) Icons.Default.Close else Icons.Default.SwapVert,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isReorderMode) Color(0xFFD97706) else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isReorderMode) "Cancel" else "Reorder",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isReorderMode) Color(0xFFD97706) else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (notices.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CardBorderSky)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("📓", fontSize = 36.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Your notebook is empty!",
                        color = Color(0xFF475569),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Save your notes, shopping lists, or targets here. Tap 'New Note' to start.",
                        color = Color(0xFF64748B),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                notices.forEachIndexed { index, notice ->
                    StickyNoteCard(
                        notice = notice,
                        onOpenDetail = { selectedNoticeForDetail = notice },
                        onDelete = {
                            viewModel.confirmDelete(
                                title = "Delete Note",
                                message = "Are you sure you want to delete this note?",
                                action = { viewModel.deleteNoticeWithUndo(notice, showSnackbarWithUndo) }
                            )
                        },
                        onEdit = {
                            viewModel.editingNotice = notice
                            val (parsedTitle, parsedContent) = splitNoteContent(notice.content)
                            viewModel.noticeTitleInput = parsedTitle
                            viewModel.noticeContentInput = parsedContent
                            viewModel.showAddNoticeDialog = true
                        },
                        isReorderMode = isReorderMode,
                        canMoveUp = index > 0,
                        canMoveDown = index < notices.size - 1,
                        onMoveUp = { viewModel.moveNoticeUp(notice, notices) },
                        onMoveDown = { viewModel.moveNoticeDown(notice, notices) }
                    )
                }
            }
        }
    }

    if (selectedNoticeForDetail != null) {
        val currentNotice = notices.find { it.id == selectedNoticeForDetail?.id } ?: selectedNoticeForDetail!!
        NoteDetailDialog(
            notice = currentNotice,
            onDismiss = { selectedNoticeForDetail = null },
            onEdit = {
                viewModel.editingNotice = currentNotice
                val (parsedTitle, parsedContent) = splitNoteContent(currentNotice.content)
                viewModel.noticeTitleInput = parsedTitle
                viewModel.noticeContentInput = parsedContent
                viewModel.showAddNoticeDialog = true
                selectedNoticeForDetail = null
            },
            onDelete = {
                val toDelete = currentNotice
                selectedNoticeForDetail = null
                viewModel.confirmDelete(
                    title = "Delete Note",
                    message = "Are you sure you want to delete this note?",
                    action = { viewModel.deleteNoticeWithUndo(toDelete, showSnackbarWithUndo) }
                )
            },
            onUpdate = { updated -> viewModel.updateNotice(updated) }
        )
    }
}

@Composable
fun StickyNoteCard(
    notice: NoticeEntity,
    onOpenDetail: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    isReorderMode: Boolean = false,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
) {
    val dateString = remember(notice.timestamp) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(notice.timestamp))
    }

    val (displayTitle, previewText, isChecklist) = remember(notice.content) {
        val (parsedTitle, parsedContent) = splitNoteContent(notice.content)
        val lines = parsedContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val checklistCount = lines.count { it.startsWith("[ ]") || it.startsWith("[x]") || it.startsWith("[X]") }
        val completedCount = lines.count { it.startsWith("[x]") || it.startsWith("[X]") }
        val checklist = checklistCount > 0

        val title = parsedTitle.ifBlank {
            val clean = parsedContent.replace(Regex("\\[[ xX]\\]"), "").trim()
            if (clean.isNotEmpty()) {
                if (clean.length > 28) clean.take(28) + "..." else clean
            } else {
                "Untitled Note 📝"
            }
        }
        val preview = if (checklist) {
            "☑️ $completedCount of $checklistCount items completed"
        } else {
            val clean = parsedContent.trim()
            if (clean.length > 50) clean.take(50) + "..." else clean
        }
        Triple(title, preview, checklist)
    }

    val cardBackgroundColor = if (isChecklist) Color(0xFFE7F0FF) else SurfaceLight
    val cardBorderColor = if (isChecklist) Color(0xFF9AC0FF) else CardBorderSky
    val iconBadgeColor = if (isChecklist) Color(0xFFCEE1FF) else PrimaryContainerSoft

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDetail() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBackgroundColor),
        border = BorderStroke(1.dp, cardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBadgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(if (isChecklist) "☑️" else "📝", fontSize = 20.sp)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (previewText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isChecklist) PrimaryBlue else Color(0xFF3B5580),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "📅 " + convertToBengaliNumber(dateString),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF64748B)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isReorderMode) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (canMoveUp) SoftFabContainer else Color(0xFFF1F5F9))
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
                            .background(if (canMoveDown) SoftFabContainer else Color(0xFFF1F5F9))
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
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Note",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Note",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailDialog(
    notice: NoticeEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUpdate: (NoticeEntity) -> Unit
) {
    val dateString = remember(notice.timestamp) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(notice.timestamp))
    }

    val (parsedTitle, parsedContent) = remember(notice.content) { splitNoteContent(notice.content) }
    val displayTitle = parsedTitle.ifBlank { "Untitled Note 📝" }
    val lines = remember(parsedContent) { parsedContent.lines() }
    val hasChecklist = remember(lines) {
        lines.any { it.trim().startsWith("[ ]") || it.trim().startsWith("[x]") || it.trim().startsWith("[X]") }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = displayTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close"
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit",
                                tint = PrimaryBlue
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = Color(0xFFDC2626)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.White,
                        titleContentColor = Color(0xFF0F172A)
                    )
                )
            },
            containerColor = Color(0xFFF8FAFC)
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("📅", fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = convertToBengaliNumber(dateString),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF475569)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (hasChecklist) Color(0xFFEFF6FF) else Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = if (hasChecklist) "☑️ Checklist" else "📝 Text Note",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (hasChecklist) Color(0xFF1D4ED8) else Color(0xFFD97706),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        if (parsedTitle.isNotBlank()) {
                            Text(
                                text = parsedTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = Color(0xFFF1F5F9))
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        SelectionContainer {
                            if (hasChecklist) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    lines.forEachIndexed { index, line ->
                                        val trimmed = line.trim()
                                        if (trimmed.startsWith("[ ]") || trimmed.startsWith("[x]") || trimmed.startsWith("[X]")) {
                                            val isChecked = trimmed.startsWith("[x]") || trimmed.startsWith("[X]")
                                            val text = trimmed.substring(3).trim()
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        val newLines = lines.toMutableList()
                                                        newLines[index] = if (isChecked) "[ ] $text" else "[x] $text"
                                                        val newCombined = if (parsedTitle.isNotEmpty()) "$parsedTitle===NOTE_TITLE===${newLines.joinToString("\n")}" else newLines.joinToString("\n")
                                                        onUpdate(notice.copy(content = newCombined))
                                                    }
                                                    .background(if (isChecked) Color(0xFFF8FAFC) else Color.Transparent)
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = isChecked,
                                                    onCheckedChange = { checked ->
                                                        val newLines = lines.toMutableList()
                                                        newLines[index] = if (checked) "[x] $text" else "[ ] $text"
                                                        val newCombined = if (parsedTitle.isNotEmpty()) "$parsedTitle===NOTE_TITLE===${newLines.joinToString("\n")}" else newLines.joinToString("\n")
                                                        onUpdate(notice.copy(content = newCombined))
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = PrimaryBlue),
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = text,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (isChecked) Color(0xFF94A3B8) else Color(0xFF1E293B),
                                                    textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                                                )
                                            }
                                        } else if (line.isNotEmpty()) {
                                            Text(
                                                text = line,
                                                fontSize = 15.sp,
                                                color = Color(0xFF334155),
                                                lineHeight = 22.sp,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = parsedContent,
                                    fontSize = 15.sp,
                                    color = Color(0xFF334155),
                                    lineHeight = 24.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
