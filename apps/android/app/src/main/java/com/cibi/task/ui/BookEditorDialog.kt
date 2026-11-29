@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cibi.task.data.BookEntity

@Composable
fun BookEditorDialog(
    book: BookEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, Int?, String) -> Unit,
) {
    val key = book?.id ?: "new"
    var title by remember(key) { mutableStateOf(book?.title.orEmpty()) }
    var author by remember(key) { mutableStateOf(book?.author.orEmpty()) }
    var totalPages by remember(key) { mutableStateOf(book?.totalPages?.toString().orEmpty()) }
    var status by remember(key) { mutableStateOf(book?.status ?: "reading") }
    val parsedPages = totalPages.toIntOrNull()
    val pagesValid = totalPages.isBlank() || (parsedPages != null && parsedPages > 0)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (book == null) "Add a book" else "Edit book") },
        text = {
            Column {
                OutlinedTextField(
                    title,
                    { title = it.take(200) },
                    label = { Text("Book title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    author,
                    { author = it.take(160) },
                    label = { Text("Author (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    totalPages,
                    { totalPages = it.filter { char -> char.isDigit() }.take(6) },
                    label = { Text("Total pages (optional)") },
                    isError = !pagesValid,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (book != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("reading", "paused", "finished").forEach { choice ->
                            FilterChip(selected = status == choice, onClick = { status = choice }, label = { Text(choice) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title.trim(), author.trim(), parsedPages, status) },
                enabled = title.isNotBlank() && pagesValid,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
