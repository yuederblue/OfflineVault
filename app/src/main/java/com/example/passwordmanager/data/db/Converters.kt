package com.example.passwordmanager.data.db

import androidx.room.TypeConverter
import com.example.passwordmanager.data.model.FieldType

class Converters {
    @TypeConverter
    fun fromFieldType(value: FieldType): String = value.name

    @TypeConverter
    fun toFieldType(value: String): FieldType = runCatching { FieldType.valueOf(value) }
        .getOrDefault(FieldType.TEXT)
}
