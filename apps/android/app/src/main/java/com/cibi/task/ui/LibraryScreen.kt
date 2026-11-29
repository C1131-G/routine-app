@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.data.BookEntity
import com.cibi.task.data.ReadingEntry
import com.cibi.task.data.ReadingRepository
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun LibraryScreen(
    ownerId: String,
    repository: ReadingRepository,
) {
    val bookFlow = remember(ownerId, repository) { repository.observeBooks(ownerId) }
    val entryFlow = remember(ownerId, repository) { repository.observeEntries(ownerId) }
    val books by bookFlow.collectAsState(initial = emptyList())
    val entries by entryFlow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var selectedId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BookEntity?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val selected = books.firstOrNull { it.id == selectedId }

    if (selected == null) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(28.dp))
            Text("Library", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            Text("Keep a record of what you read and learned.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(18.dp))
            Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("Add a book") }
            if (message != null) Text(requireNotNull(message), color = MaterialTheme.colorScheme.primary)
            if (books.isEmpty()) {
                Spacer(Modifier.height(20.dp))
                Text("No books yet. Add the one you're reading now.")
            }
            listOf("reading", "paused", "finished").forEach { status ->
                val group = books.filter { it.status == status }
                if (group.isNotEmpty()) {
                    Spacer(Modifier.height(22.dp))
                    Text(status.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                    group.forEach { book ->
                        BookRow(book, entries.filter { it.bookId == book.id }, onOpen = { selectedId = book.id })
                        HorizontalDivider()
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    } else {
        BookDetail(
            book = selected,
            entries = entries.filter { it.bookId == selected.id },
            message = message,
            onBack = {
                selectedId = null
                message = null
            },
            onEdit = { editing = selected },
            onLog = { day, pages, learned ->
                scope.launch {
                    repository.logReading(selected, day, pages, learned)
                    message = "Reading saved on phone"
                }
            },
            onResolveBook = { keepLocal ->
                scope.launch {
                    try {
                        repository.resolveBookConflict(selected, keepLocal)
                        message = null
                    } catch (_: Exception) {
                        message = "Connect to resolve this book."
                    }
                }
            },
            onResolveEntry = { entry, keepLocal ->
                scope.launch {
                    try {
                        repository.resolveEntryConflict(entry, keepLocal)
                        message = null
                    } catch (_: Exception) {
                        message = "Connect to resolve this reading entry."
                    }
                }
            },
        )
    }

    if (creating || editing != null) {
        BookEditorDialog(
            book = editing,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { title, author, totalPages, status ->
                scope.launch {
                    if (editing == null) {
                        repository.addBook(ownerId, title, author, totalPages)
                    } else {
                        repository.editBook(requireNotNull(editing), title, author, totalPages, status)
                    }
                    message = "Book saved on phone"
                }
                creating = false
                editing = null
            },
        )
    }
}

@Composable
private fun BookRow(
    book: BookEntity,
    entries: List<ReadingEntry>,
    onOpen: () -> Unit,
) {
    val pages = entries.sumOf { it.pagesRead }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            if (book.author.isNotBlank()) Text(book.author, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (book.totalPages == null) "$pages pages logged" else "$pages / ${book.totalPages} pages logged",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (book.pending) Text("Saved on phone", style = MaterialTheme.typography.labelSmall)
        }
        TextButton(onClick = onOpen) { Text("Open") }
    }
}

@Composable
private fun BookDetail(
    book: BookEntity,
    entries: List<ReadingEntry>,
    message: String?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onLog: (String, Int, String) -> Unit,
    onResolveBook: (Boolean) -> Unit,
    onResolveEntry: (ReadingEntry, Boolean) -> Unit,
) {
    val today by rememberLocalDate()
    var day by remember(book.id) { mutableStateOf(today) }
    val entry = entries.firstOrNull { it.entryDate == day.toString() }
    var pages by remember(book.id, day, entry?.updatedAt) { mutableStateOf(entry?.pagesRead?.toString().orEmpty()) }
    var learned by remember(book.id, day, entry?.updatedAt) { mutableStateOf(entry?.learned.orEmpty()) }
    val pageCount = pages.toIntOrNull()
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onBack) { Text("← Library") }
        Text(book.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
        if (book.author.isNotBlank()) Text(book.author, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("${entries.sumOf { it.pagesRead }} pages logged", color = MaterialTheme.colorScheme.primary)
        TextButton(onClick = onEdit) { Text("Edit book") }
        if (book.conflict) {
            Text("Book needs sync review", color = MaterialTheme.colorScheme.error)
            Row {
                TextButton(onClick = { onResolveBook(true) }) { Text("Keep mine") }
                TextButton(onClick = { onResolveBook(false) }) { Text("Use cloud") }
            }
        }
        if (message != null) Text(message, color = MaterialTheme.colorScheme.primary)
        HorizontalDivider()
        Spacer(Modifier.height(18.dp))
        Text("Daily reading", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { day = day.minusDays(1) }) { Text("Previous") }
            CalendarPickerButton(
                date = day,
                onDateSelected = { day = it },
                label = day.format(DateTimeFormatter.ofPattern("d MMM")),
                maxDate = today,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { day = day.plusDays(1) }, enabled = day < today) { Text("Next") }
        }
        OutlinedTextField(
            pages,
            { pages = it.filter { char -> char.isDigit() }.take(5) },
            label = { Text("Pages read this day") },
            isError = pages.isNotBlank() && (pageCount == null || pageCount !in 1..10000),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            learned,
            { learned = it.take(2000) },
            label = { Text("What did you learn? (optional)") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { pageCount?.let { onLog(day.toString(), it, learned) } },
            enabled = pageCount != null && pageCount in 1..10000 && day <= today,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (entry == null) "Save reading" else "Update reading") }
        if (entry?.pending == true) Text("Saved on phone", style = MaterialTheme.typography.labelSmall)
        if (entry?.conflict == true) {
            Text("Reading entry needs sync review", color = MaterialTheme.colorScheme.error)
            Row {
                TextButton(onClick = { onResolveEntry(entry, true) }) { Text("Keep mine") }
                TextButton(onClick = { onResolveEntry(entry, false) }) { Text("Use cloud") }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Reading history", style = MaterialTheme.typography.titleMedium)
        if (entries.isEmpty()) Text("Your reading days will appear here.")
        entries.sortedByDescending { it.entryDate }.forEach { history ->
            TextButton(onClick = { day = LocalDate.parse(history.entryDate) }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "${history.entryDate} · ${history.pagesRead} pages${if (history.learned.isBlank()) {
                        ""
                    } else {
                        " · ${history.learned.take(
                            50,
                        )}"
                    }}",
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
