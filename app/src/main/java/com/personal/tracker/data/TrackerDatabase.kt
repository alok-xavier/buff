package com.personal.tracker.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Exercise::class, SplitDay::class, SplitExercise::class,
        Workout::class, WorkoutExercise::class, SetEntry::class,
        SkinProduct::class, SkinStep::class, SkinLog::class, SkinUse::class, SkinCheck::class, HairLog::class, PlanItem::class, Reading::class, FoodEntry::class,
    ],
    version = 9,
    // Version 2 only adds the skincare tables, version 3 only the plan, version 4 the muscles of the user's own exercises, version 5 the weight of the bar,
    // version 6 body weight. Version 8 changes no tables, only the names of three exercises.
    // Version 9 adds food.
    autoMigrations = [
        AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7), AutoMigration(from = 7, to = 8, spec = NewNames::class), AutoMigration(from = 8, to = 9),
    ],
)
abstract class TrackerDatabase : RoomDatabase() {
    abstract fun dao(): TrackerDao
    abstract fun skin(): SkinDao

    companion object {
        fun open(context: Context): TrackerDatabase =
            Room.databaseBuilder(context, TrackerDatabase::class.java, "tracker.db").build()

        fun inMemory(context: Context): TrackerDatabase =
            Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build()
    }
}

class NewNames : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) = StartingData.rename(db)
}
