package com.nanowallet.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A captured notification waiting to be parsed. Raw text is stored ONLY on the device.
 * Gemini Nano runs only while the app is in the foreground, so the listener service just queues
 * notifications here and the app parses the queue when it is opened ("collect at night, count later").
 */
@Entity(
    tableName = "pending_notifications",
    indices = [Index(value = ["packageName", "postedAt", "text"], unique = true)],
)
data class PendingNotification(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAt: Long,
    val simulated: Boolean = false,
)

/**
 * Where a result came from: shown as a badge on every transaction and on the insights card.
 * ON_DEVICE / IN_CLOUD / LOCAL_RULES are auto-parsed bank pushes; MANUAL is cash typed in by the user.
 */
enum class Origin { ON_DEVICE, IN_CLOUD, LOCAL_RULES, MANUAL }

enum class TxType { EXPENSE, INCOME }

@Entity(tableName = "transactions", indices = [Index("timestamp")])
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TxType,
    val amount: Double,
    val currency: String,
    val merchant: String,
    val category: String,
    val account: String,
    val bankApp: String,
    val timestamp: Long,
    val origin: Origin,
    /** Parse latency, for the demo / writeup. */
    val latencyMs: Long,
    val simulated: Boolean,
)
