/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.task.database

// import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

// import androidx.room.migration.AutoMigrationSpec

// TODO: Uncomment migration related code when we need to upgrade database version
/** Database for task infrastructure. */
@Database(
    entities =
        [SessionMetadataEntity::class, SessionResultsEntity::class, ProducerCacheEntity::class],
    version = TaskDatabase.DATABASE_VERSION,
    // autoMigrations = [AutoMigration(from = 1, to = 2, spec =
    // TaskDatabase.AutoMigrate1to2::class)],
    exportSchema = true,
)
@TypeConverters(value = [CommonTypeConverters::class, Generated_ProtoTypeConverters::class])
abstract class TaskDatabase : RoomDatabase() {

    abstract fun sessionDataDao(): SessionDataDao

    abstract fun producerCacheDao(): ProducerCacheDao

    companion object {
        const val DATABASE_VERSION = 1
    }

    // class AutoMigrate1to2 : AutoMigrationSpec
}
