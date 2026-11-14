package com.moviznow.admin.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.IncomeRecord
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizSearchBar
import com.moviznow.admin.ui.components.MovizStatCard
import com.moviznow.admin.ui.components.MovizTextField
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.formatShortDate
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IncomeScreen(
    state: AdminUiState,
    onAddIncome: (amount: Double, description: String, userName: String, dateIso: String) -> Unit,
    onUpdateIncome: (IncomeRecord) -> Unit,
    onDeleteIncome: (id: String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<IncomeRecord?>(null) }
    var deletingRecord by remember { mutableStateOf<IncomeRecord?>(null) }

    val nf = NumberFormat.getNumberInstance(Locale.US)
    val monthPrefix = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    val totalRevenue = state.incomeRecords.sumOf { it.amount }
    val monthRevenue = state.incomeRecords.filter { it.date.startsWith(monthPrefix) }.sumOf { it.amount }

    val filtered = remember(state.incomeRecords, search) {
        val q = search.trim().lowercase(Locale.US)
        if (q.isEmpty()) state.incomeRecords
        else state.incomeRecords.filter {
            it.userName.lowercase(Locale.US).contains(q) ||
                it.description.lowercase(Locale.US).contains(q) ||
                it.date.lowercase(Locale.US).contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MovizStatCard(
                    title = "Total Income",
                    value = "Rs ${nf.format(totalRevenue.toLong())}",
                    subtitle = "${state.incomeRecords.size} entries",
                    icon = Icons.Default.MonetizationOn,
                    accent = MovizColors.Emerald,
                    modifier = Modifier.weight(1f)
                )
                MovizStatCard(
                    title = "This Month ($monthPrefix)",
                    value = "Rs ${nf.format(monthRevenue.toLong())}",
                    subtitle = "Current month",
                    icon = Icons.Default.TrendingUp,
                    accent = MovizColors.Purple,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MovizSearchBar(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Search payer, note, date...",
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Add", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.MonetizationOn,
                    title = "No income entries found",
                    subtitle = "Approved orders are automatically logged, or tap Add to record manually.",
                    actionLabel = "Record Income",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { rec ->
                MovizCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    rec.userName,
                                    color = MovizColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                StatusBadge("Rs ${nf.format(rec.amount.toLong())}", MovizColors.Emerald)
                            }
                            if (rec.description.isNotBlank()) {
                                Text(rec.description, color = MovizColors.TextSecondary, fontSize = 12.sp)
                            }
                            Text(formatShortDate(rec.date), color = MovizColors.TextMuted, fontSize = 11.sp)
                        }
                        Row {
                            IconButton(onClick = { editingRecord = rec }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Sky)
                            }
                            IconButton(onClick = { deletingRecord = rec }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        IncomeFormDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { amt, desc, payer, dateIso ->
                onAddIncome(amt, desc, payer, dateIso)
                showAddDialog = false
            }
        )
    }

    editingRecord?.let { rec ->
        IncomeFormDialog(
            initial = rec,
            onDismiss = { editingRecord = null },
            onSave = { amt, desc, payer, dateIso ->
                onUpdateIncome(rec.copy(amount = amt, description = desc, userName = payer, date = dateIso))
                editingRecord = null
            }
        )
    }

    deletingRecord?.let { rec ->
        MovizConfirmDialog(
            title = "Delete Income Entry?",
            message = "Remove Rs ${rec.amount.toInt()} (${rec.userName}) from income logs?",
            confirmLabel = "Delete",
            onConfirm = { onDeleteIncome(rec.id) },
            onDismiss = { deletingRecord = null }
        )
    }
}

@Composable
private fun IncomeFormDialog(
    initial: IncomeRecord?,
    onDismiss: () -> Unit,
    onSave: (amount: Double, description: String, userName: String, dateIso: String) -> Unit
) {
    var amountStr by remember { mutableStateOf(initial?.amount?.toInt()?.toString().orEmpty()) }
    var userName by remember { mutableStateOf(initial?.userName.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var dateIso by remember {
        mutableStateOf(
            initial?.date?.ifBlank { ChunkCodec.getNowUtcIso().substringBefore("T") }
                ?: ChunkCodec.getNowUtcIso().substringBefore("T")
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text(if (initial == null) "Record Income" else "Edit Income Entry", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MovizTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = "Amount (Rs)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                MovizTextField(
                    value = userName,
                    onValueChange = { userName = it },
                    label = "Payer / User Name"
                )
                MovizTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description",
                    singleLine = false
                )
                MovizTextField(
                    value = dateIso,
                    onValueChange = { dateIso = it },
                    label = "Date (YYYY-MM-DD)"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        val fullDate = if (dateIso.contains("T")) dateIso else "${dateIso.trim()}T12:00:00.000Z"
                        onSave(amt, description.trim(), userName.trim().ifBlank { "Anonymous" }, fullDate)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel", color = MovizColors.TextSecondary)
            }
        }
    )
}
