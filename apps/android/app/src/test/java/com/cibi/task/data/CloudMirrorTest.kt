package com.cibi.task.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CloudMirrorTest {
    private data class Row(
        val id: String,
        val pending: Boolean,
        val lastSyncedAt: String?,
    )

    private fun gone(
        local: List<Row>,
        remote: List<String>,
    ) = goneFromCloud(local, remote, { it.id }, { it.pending }, { it.lastSyncedAt }).map { it.id }

    @Test
    fun dropsSyncedRowsTheCloudNoLongerHas() {
        val local = listOf(Row("kept", false, "t1"), Row("deleted-elsewhere", false, "t1"))
        assertEquals(listOf("deleted-elsewhere"), gone(local, listOf("kept")))
    }

    @Test
    fun keepsUnsyncedAndNeverSyncedRows() {
        val local = listOf(Row("edited-offline", true, "t1"), Row("made-offline", true, null), Row("old-local", false, null))
        assertEquals(emptyList<String>(), gone(local, emptyList()))
    }
}
