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

package com.android.personalcontext.task.database;

import androidx.room.RoomDatabase;

/**
 * The database is treated as a cache. If migrating the database fails, the database will be deleted
 * and recreated.
 *
 * <p>When this strategy is not used, then migrations may fail and leave the database at an older
 * schema level.
 */
public final class DestructiveMigration implements FallbackMigrationStrategy {

    public static DestructiveMigration create() {
        return new DestructiveMigration();
    }

    @Override
    public <T extends RoomDatabase> void apply(RoomDatabase.Builder<T> builder) {
        builder.fallbackToDestructiveMigration();
    }

    private DestructiveMigration() {}
}
