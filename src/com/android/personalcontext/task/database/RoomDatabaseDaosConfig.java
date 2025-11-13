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
import androidx.room.RoomDatabase.JournalMode;
import androidx.room.migration.Migration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Configures code generation for RoomDatabase provision.
 *
 * <p>This is a local, self-contained version of RoomDatabaseDaosConfig.
 */
public class RoomDatabaseDaosConfig<T extends RoomDatabase> {

    private final String name;
    private final String createFromAsset; // Nullable instead of Optional
    private final boolean enableMultiInstanceInvalidation;
    private final JournalMode journalMode; // Nullable instead of Optional
    private final List<Migration> migrations;
    private final FallbackMigrationStrategy fallbackMigrationStrategy;
    private final StorageSpec storage;
    private final List<RoomDatabase.Callback> callbacks;

    private RoomDatabaseDaosConfig(
            String name,
            String createFromAsset,
            boolean enableMultiInstanceInvalidation,
            JournalMode journalMode,
            List<Migration> migrations,
            FallbackMigrationStrategy fallbackMigrationStrategy,
            StorageSpec storage,
            List<RoomDatabase.Callback> callbacks) {
        this.name = Objects.requireNonNull(name);
        this.createFromAsset = createFromAsset;
        this.enableMultiInstanceInvalidation = enableMultiInstanceInvalidation;
        this.journalMode = journalMode;
        this.migrations = Collections.unmodifiableList(new ArrayList<>(migrations));
        this.fallbackMigrationStrategy = Objects.requireNonNull(fallbackMigrationStrategy);
        this.storage = Objects.requireNonNull(storage);
        this.callbacks = Collections.unmodifiableList(new ArrayList<>(callbacks));
    }

    /** The filename of the database. */
    public String name() {
        return name;
    }

    /**
     * The path (relative from assets/) of a prepackaged database file to preopulate this Room
     * database with.
     */
    public String createFromAsset() {
        return createFromAsset;
    }

    /**
     * When true, this Room DAO will broadcast data invalidations to other Room DAOs that have opened
     * the same database file. Use this feature only to coordinate database access among multiple OS
     * processes.
     */
    public boolean enableMultiInstanceInvalidation() {
        return enableMultiInstanceInvalidation;
    }

    /**
     * When set, the database's {@link JournalMode} will be set to the supplied value before it
     * starts.
     */
    public JournalMode journalMode() {
        return journalMode;
    }

    /**
     * The list of migrations to apply to upgrade the schema.
     */
    public List<Migration> migrations() {
        return migrations;
    }

    /**
     * Sets a fallback migration strategy for handling migrations between versions for which a {@code
     * Migration} has not been specified in {@link #migrations}.
     */
    public FallbackMigrationStrategy fallbackMigrationStrategy() {
        return fallbackMigrationStrategy;
    }

    /**
     * Controls where in Android's storage system the database file is kept.
     *
     * <p>Defaults to device storage, which is private to the application.
     */
    public StorageSpec storage() {
        return storage;
    }

    /** The list of callbacks to be called when the database is created/opened. */
    public List<RoomDatabase.Callback> callbacks() {
        return callbacks;
    }

    public static <T extends RoomDatabase> Builder<T> builder() {
        return new Builder<>();
    }

    /** {@link Builder} for {@link RoomDatabaseDaosConfig}. */
    public static class Builder<T extends RoomDatabase> {
        private String name;
        private String createFromAsset = null;
        private boolean enableMultiInstanceInvalidation = false;
        private JournalMode journalMode = null;
        private final List<Migration> migrations = new ArrayList<>();
        private FallbackMigrationStrategy fallbackMigrationStrategy = new DefaultFallbackMigrationStrategy();
        private StorageSpec storage = StorageSpec.create(StorageType.FILES); // Assuming StorageSpec and StorageType are available
        private final List<RoomDatabase.Callback> callbacks = new ArrayList<>();

        Builder() {}

        public Builder<T> setCreateFromAsset(final String assetPath) {
            this.createFromAsset = assetPath;
            return this;
        }

        public Builder<T> setName(final String name) {
            this.name = name;
            return this;
        }

        public Builder<T> setEnableMultiInstanceInvalidation(boolean enable) {
            this.enableMultiInstanceInvalidation = enable;
            return this;
        }

        public Builder<T> setJournalMode(JournalMode journalMode) {
            this.journalMode = journalMode;
            return this;
        }

        public final Builder<T> addMigration(Migration value) {
            migrations.add(value);
            return this;
        }

        public Builder<T> setFallbackMigrationStrategy(FallbackMigrationStrategy value) {
            this.fallbackMigrationStrategy = Objects.requireNonNull(value);
            return this;
        }

        public Builder<T> setStorage(StorageSpec storage) {
            this.storage = Objects.requireNonNull(storage);
            return this;
        }

        public final Builder<T> addCallback(RoomDatabase.Callback value) {
            callbacks.add(value);
            return this;
        }

        public RoomDatabaseDaosConfig<T> build() {
            // Perform checks for required fields if necessary
            Objects.requireNonNull(name, "name must be set");
            Objects.requireNonNull(fallbackMigrationStrategy, "fallbackMigrationStrategy must be set");
            Objects.requireNonNull(storage, "storage must be set");

            return new RoomDatabaseDaosConfig<>(
                    name,
                    createFromAsset,
                    enableMultiInstanceInvalidation,
                    journalMode,
                    migrations,
                    fallbackMigrationStrategy,
                    storage,
                    callbacks);
        }
    }
}