package com.example.passwordmanager.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.passwordmanager.data.model.CustomFieldValue
import com.example.passwordmanager.data.model.ItemFieldDef
@Dao
interface ItemFieldDao {
    @Query("SELECT * FROM item_field_defs WHERE itemId = :itemId ORDER BY sortOrder ASC, id ASC")
    suspend fun getDefsForItem(itemId: Long): List<ItemFieldDef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDef(def: ItemFieldDef): Long

    @Query("DELETE FROM item_field_defs WHERE itemId = :itemId")
    suspend fun deleteDefsForItem(itemId: Long)

    @Query("SELECT * FROM item_field_defs")
    suspend fun getAllDefsSnapshot(): List<ItemFieldDef>

    @Query("SELECT * FROM custom_field_values WHERE itemId = :itemId")
    suspend fun getValuesByItem(itemId: Long): List<CustomFieldValue>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertValues(values: List<CustomFieldValue>)

    @Query("SELECT * FROM custom_field_values")
    suspend fun getAllValues(): List<CustomFieldValue>

    @Query("DELETE FROM custom_field_values")
    suspend fun clearAllValues()

    @Query("DELETE FROM item_field_defs")
    suspend fun clearAllDefs()
}
