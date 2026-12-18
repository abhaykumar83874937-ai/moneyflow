package com.pushkar.moneyflow.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        RecurringTransactionEntity::class,
        FinancialGoalEntity::class,
        UserSettingsEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class MoneyFlowDatabase : RoomDatabase() {
    abstract fun moneyFlowDao(): MoneyFlowDao

    companion object {
        @Volatile
        private var INSTANCE: MoneyFlowDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_settings ADD COLUMN draftProfileName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_settings ADD COLUMN onboardingCompleted INTEGER NOT NULL DEFAULT 0")
                // Clear legacy hardcoded placeholder name so unconfigured installs show onboarding while preserving all financial data
                db.execSQL(
                    "UPDATE user_settings SET profileName = '', currencyCode = 'INR', onboardingCompleted = 0 WHERE profileName = 'Alex Rivera'"
                )
                // Existing users who already configured a real profile name and currency skip onboarding
                db.execSQL(
                    "UPDATE user_settings SET onboardingCompleted = 1 WHERE LENGTH(TRIM(profileName)) >= 2 AND LENGTH(TRIM(currencyCode)) > 0"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_settings ADD COLUMN rewardedAdsWatchedCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_settings ADD COLUMN temporaryProExpiresAtMillis INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN reminderDaysBefore INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN autoRecordEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_settings ADD COLUMN dynamicColorEnabled INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): MoneyFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MoneyFlowDatabase::class.java,
                    "moneyflow_db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
