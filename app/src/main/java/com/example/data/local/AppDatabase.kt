package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [WifiEntity::class, LotEntity::class, TicketEntity::class, PrintHistoryEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun ticketDao(): TicketDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `print_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `lotId` INTEGER NOT NULL,
                        `printedAt` INTEGER NOT NULL,
                        `ticketCount` INTEGER NOT NULL,
                        `isDuplicata` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `ticketNumbersSummary` TEXT NOT NULL,
                        FOREIGN KEY(`lotId`) REFERENCES `lots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_print_history_lotId` ON `print_history` (`lotId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_print_history_printedAt` ON `print_history` (`printedAt`)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Wi-Fi customization fields
                db.execSQL("ALTER TABLE `wifis` ADD COLUMN `contactPhone` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `wifis` ADD COLUMN `instructions` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `wifis` ADD COLUMN `hotspotUrl` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `wifis` ADD COLUMN `logoPath` TEXT NOT NULL DEFAULT ''")

                // Track lots trashed specifically as part of a folder trash (Fix 10)
                db.execSQL("ALTER TABLE `lots` ADD COLUMN `trashedWithWifi` INTEGER NOT NULL DEFAULT 0")

                // Quick sale metadata on tickets
                db.execSQL("ALTER TABLE `tickets` ADD COLUMN `soldAt` INTEGER")
                db.execSQL("ALTER TABLE `tickets` ADD COLUMN `soldBy` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ticket_offline.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
