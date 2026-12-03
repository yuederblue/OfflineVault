package com.example.passwordmanager.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "custom_field_values",
    foreignKeys = [
        ForeignKey(
            entity = VaultItem::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ItemFieldDef::class,
            parentColumns = ["id"],
            childColumns = ["fieldDefId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("itemId"), Index("fieldDefId")]
)
data class CustomFieldValue(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val fieldDefId: Long,
    val value: String
)
