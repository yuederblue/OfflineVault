package com.example.passwordmanager.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.passwordmanager.data.model.CustomFieldValue
import com.example.passwordmanager.data.model.ItemFieldDef
import com.example.passwordmanager.data.model.VaultItem
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory

@Database(
    entities = [VaultItem::class, ItemFieldDef::class, CustomFieldValue::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao
    abstract fun itemFieldDao(): ItemFieldDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getOrCreate(context: Context, passphrase: ByteArray): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context, passphrase).also { INSTANCE = it }
            }
        }

        fun resetInstance() {
            INSTANCE = null
        }

        private fun buildDatabase(context: Context, passphrase: ByteArray): AppDatabase {
            SQLiteDatabase.loadLibs(context)
            // Room/SQLCipher 会多次打开连接；默认 SupportFactory 会在首次打开后清零 passphrase，
            // 若与 ViewModel 中缓存为同一 byte[]，会导致后续查询失败（passphrase cleared / file is not a database）。
            val factory = SupportFactory(passphrase, null, false)
            return Room.databaseBuilder(context, AppDatabase::class.java, "vault.db")
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
