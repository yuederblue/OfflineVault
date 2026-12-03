package com.example.passwordmanager.data.db

import android.database.Cursor
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1: global [custom_field_defs] + [custom_field_values] + [vault_items] without accent.
 * v2: per-item [item_field_defs], same value table shape, [vault_items.accentColorArgb].
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE vault_items ADD COLUMN accentColorArgb INTEGER NOT NULL DEFAULT 0")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `item_field_defs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `itemId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `required` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                FOREIGN KEY(`itemId`) REFERENCES `vault_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_field_defs_itemId` ON `item_field_defs` (`itemId`)")

        data class GlobalDef(
            val id: Long,
            val name: String,
            val type: String,
            val required: Long,
            val sortOrder: Long
        )

        val globalDefs = buildList {
            val c: Cursor = db.query("SELECT id, name, type, required, sortOrder FROM custom_field_defs ORDER BY sortOrder ASC, id ASC")
            try {
                while (c.moveToNext()) {
                    add(
                        GlobalDef(
                            id = c.getLong(0),
                            name = c.getString(1) ?: "",
                            type = c.getString(2) ?: "TEXT",
                            required = c.getLong(3),
                            sortOrder = c.getLong(4)
                        )
                    )
                }
            } finally {
                c.close()
            }
        }

        val remap = mutableMapOf<Pair<Long, Long>, Long>()

        run {
            val items: Cursor = db.query("SELECT id FROM vault_items")
            try {
                while (items.moveToNext()) {
                    val itemId = items.getLong(0)
                    for (g in globalDefs) {
                        db.execSQL(
                            "INSERT INTO item_field_defs (itemId, name, type, required, sortOrder) VALUES (?, ?, ?, ?, ?)",
                            arrayOf(itemId, g.name, g.type, g.required, g.sortOrder)
                        )
                        val rid: Cursor = db.query("SELECT last_insert_rowid()")
                        try {
                            rid.moveToFirst()
                            remap[itemId to g.id] = rid.getLong(0)
                        } finally {
                            rid.close()
                        }
                    }
                }
            } finally {
                items.close()
            }
        }

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `custom_field_values_new` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `itemId` INTEGER NOT NULL,
                `fieldDefId` INTEGER NOT NULL,
                `value` TEXT NOT NULL,
                FOREIGN KEY(`itemId`) REFERENCES `vault_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`fieldDefId`) REFERENCES `item_field_defs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_field_values_new_itemId` ON `custom_field_values_new` (`itemId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_field_values_new_fieldDefId` ON `custom_field_values_new` (`fieldDefId`)")

        run {
            val c: Cursor = db.query("SELECT itemId, fieldDefId, value FROM custom_field_values")
            try {
                while (c.moveToNext()) {
                    val itemId = c.getLong(0)
                    val oldDefId = c.getLong(1)
                    val value = c.getString(2) ?: ""
                    val newDefId = remap[itemId to oldDefId] ?: continue
                    db.execSQL(
                        "INSERT INTO custom_field_values_new (itemId, fieldDefId, value) VALUES (?, ?, ?)",
                        arrayOf(itemId, newDefId, value)
                    )
                }
            } finally {
                c.close()
            }
        }

        db.execSQL("DROP TABLE custom_field_values")
        db.execSQL("DROP TABLE custom_field_defs")
        db.execSQL("ALTER TABLE custom_field_values_new RENAME TO custom_field_values")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_field_values_itemId` ON `custom_field_values` (`itemId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_field_values_fieldDefId` ON `custom_field_values` (`fieldDefId`)")
    }
}
