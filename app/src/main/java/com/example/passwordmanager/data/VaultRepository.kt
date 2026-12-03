package com.example.passwordmanager.data

import androidx.room.withTransaction
import com.example.passwordmanager.data.db.AppDatabase
import com.example.passwordmanager.data.model.CustomFieldValue
import com.example.passwordmanager.data.model.FieldType
import com.example.passwordmanager.data.model.ItemFieldDef
import com.example.passwordmanager.data.model.VaultItem
import com.example.passwordmanager.export.ExportFieldDef
import com.example.passwordmanager.export.ExportPayloadV1
import com.example.passwordmanager.export.ExportPayloadV2
import com.example.passwordmanager.export.ExportItemV2
import kotlinx.coroutines.flow.Flow

class VaultRepository(private val db: AppDatabase) {
    fun observeItems(): Flow<List<VaultItem>> = db.vaultDao().observeAll()

    suspend fun saveItem(
        itemId: Long?,
        title: String,
        account: String,
        password: String,
        note: String,
        accentColorArgb: Int,
        customFields: List<CustomFieldDraft>
    ) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val id = if (itemId == null) {
                db.vaultDao().insert(
                    VaultItem(
                        title = title,
                        account = account,
                        password = password,
                        note = note,
                        accentColorArgb = accentColorArgb,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                val old = db.vaultDao().getById(itemId) ?: return@withTransaction
                db.vaultDao().update(
                    old.copy(
                        title = title,
                        account = account,
                        password = password,
                        note = note,
                        accentColorArgb = accentColorArgb,
                        updatedAt = now
                    )
                )
                itemId
            }

            db.itemFieldDao().deleteDefsForItem(id)

            val valueRows = mutableListOf<CustomFieldValue>()
            customFields.forEachIndexed { index, draft ->
                val name = draft.name.trim()
                if (name.isEmpty()) return@forEachIndexed
                val defId = db.itemFieldDao().insertDef(
                    ItemFieldDef(
                        itemId = id,
                        name = name,
                        type = FieldType.TEXT,
                        required = draft.required,
                        sortOrder = index
                    )
                )
                if (draft.value.isNotBlank()) {
                    valueRows.add(
                        CustomFieldValue(itemId = id, fieldDefId = defId, value = draft.value)
                    )
                }
            }
            if (valueRows.isNotEmpty()) {
                db.itemFieldDao().insertValues(valueRows)
            }
        }
    }

    suspend fun deleteItem(item: VaultItem) {
        db.vaultDao().delete(item)
    }

    suspend fun getEditorDrafts(itemId: Long): List<CustomFieldDraft> {
        val defs = db.itemFieldDao().getDefsForItem(itemId)
        val values = db.itemFieldDao().getValuesByItem(itemId).associateBy { it.fieldDefId }
        return defs.map { d ->
            CustomFieldDraft(
                name = d.name,
                required = d.required,
                value = values[d.id]?.value.orEmpty()
            )
        }
    }

    suspend fun getAllItemsForExport(): List<VaultItem> = db.vaultDao().observeAllSnapshot()

    suspend fun buildExportPayloadV2(): ExportPayloadV2 {
        val items = db.vaultDao().observeAllSnapshot()
        val exportItems = items.map { item ->
            val defs = db.itemFieldDao().getDefsForItem(item.id)
            val vals = db.itemFieldDao().getValuesByItem(item.id).associateBy { it.fieldDefId }
            ExportItemV2(
                title = item.title,
                account = item.account,
                password = item.password,
                note = item.note,
                createdAt = item.createdAt,
                updatedAt = item.updatedAt,
                accentColorArgb = item.accentColorArgb,
                fieldDefinitions = defs.map {
                    ExportFieldDef(
                        id = it.id,
                        name = it.name,
                        type = it.type.name,
                        required = it.required,
                        sortOrder = it.sortOrder
                    )
                },
                customFields = defs.associate { it.id.toString() to vals[it.id]?.value.orEmpty() }
            )
        }
        return ExportPayloadV2(
            schemaVersion = 2,
            exportedAt = System.currentTimeMillis(),
            items = exportItems
        )
    }

    suspend fun importFromPayloadV1(payload: ExportPayloadV1) {
        db.withTransaction {
            db.itemFieldDao().clearAllValues()
            db.itemFieldDao().clearAllDefs()
            db.vaultDao().clearAll()

            val globalDefs = payload.fieldDefinitions.sortedBy { it.sortOrder }

            payload.items.forEach { item ->
                val newItemId = db.vaultDao().insert(
                    VaultItem(
                        title = item.title,
                        account = item.account,
                        password = item.password,
                        note = item.note,
                        accentColorArgb = 0,
                        createdAt = item.createdAt,
                        updatedAt = item.updatedAt
                    )
                )
                val idMap = mutableMapOf<Long, Long>()
                globalDefs.forEach { def ->
                    val newDefId = db.itemFieldDao().insertDef(
                        ItemFieldDef(
                            itemId = newItemId,
                            name = def.name,
                            type = parseFieldType(def.type),
                            required = def.required,
                            sortOrder = def.sortOrder
                        )
                    )
                    idMap[def.id] = newDefId
                }
                val valueRows = item.customFields.mapNotNull { (oldKey, value) ->
                    if (value.isBlank()) return@mapNotNull null
                    val oldId = oldKey.toLongOrNull() ?: return@mapNotNull null
                    val mapped = idMap[oldId] ?: return@mapNotNull null
                    CustomFieldValue(itemId = newItemId, fieldDefId = mapped, value = value)
                }
                if (valueRows.isNotEmpty()) {
                    db.itemFieldDao().insertValues(valueRows)
                }
            }
        }
    }

    suspend fun importFromPayloadV2(payload: ExportPayloadV2) {
        db.withTransaction {
            db.itemFieldDao().clearAllValues()
            db.itemFieldDao().clearAllDefs()
            db.vaultDao().clearAll()

            payload.items.forEach { item ->
                val newItemId = db.vaultDao().insert(
                    VaultItem(
                        title = item.title,
                        account = item.account,
                        password = item.password,
                        note = item.note,
                        accentColorArgb = item.accentColorArgb,
                        createdAt = item.createdAt,
                        updatedAt = item.updatedAt
                    )
                )
                val idMap = mutableMapOf<Long, Long>()
                item.fieldDefinitions.sortedBy { it.sortOrder }.forEach { def ->
                    val newDefId = db.itemFieldDao().insertDef(
                        ItemFieldDef(
                            itemId = newItemId,
                            name = def.name,
                            type = parseFieldType(def.type),
                            required = def.required,
                            sortOrder = def.sortOrder
                        )
                    )
                    idMap[def.id] = newDefId
                }
                val valueRows = item.customFields.mapNotNull { (oldKey, value) ->
                    if (value.isBlank()) return@mapNotNull null
                    val oldId = oldKey.toLongOrNull() ?: return@mapNotNull null
                    val mapped = idMap[oldId] ?: return@mapNotNull null
                    CustomFieldValue(itemId = newItemId, fieldDefId = mapped, value = value)
                }
                if (valueRows.isNotEmpty()) {
                    db.itemFieldDao().insertValues(valueRows)
                }
            }
        }
    }

    private fun parseFieldType(raw: String): FieldType {
        return runCatching { FieldType.valueOf(raw.uppercase()) }.getOrDefault(FieldType.TEXT)
    }
}
