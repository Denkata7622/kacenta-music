package com.denkata7622.kacenta.music.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("DROP TABLE LyricsEntity")
        database.execSQL("DROP TABLE BlackListStoreEntity")
    }
}

val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `LyricsEntity` (
                `songId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `artist` TEXT NOT NULL,
                `album` TEXT NOT NULL,
                `content` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `synchronized` INTEGER NOT NULL,
                `songModifiedAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`songId`)
            )
            """.trimIndent()
        )
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ReplayGainEntity` (
                `songId` INTEGER NOT NULL,
                `path` TEXT NOT NULL,
                `songModifiedAt` INTEGER NOT NULL,
                `integratedLufs` REAL,
                `truePeakDb` REAL,
                `gainDb` REAL,
                `status` TEXT NOT NULL,
                `analyzedAt` INTEGER NOT NULL,
                `failureReason` TEXT,
                PRIMARY KEY(`songId`)
            )
            """.trimIndent()
        )
    }
}
