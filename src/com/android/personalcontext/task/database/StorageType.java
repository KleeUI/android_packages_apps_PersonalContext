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

/** The type of storage that is needed. */
public enum StorageType {
    FILES, // Persistent data that will be backed up if app backup is enabled in the manifest.
    CACHE, // Temporary data that can be cleared periodically.
    DATABASES, // The default directory used by SQLiteOpenHelper
    /**
     * Similar to FILES, but data stored under this directory will be excluded from automatic backup.
     *
     * <p>Note 1: this should only be used by libraries which cannot assume the backup strategies of
     * their clients. For 1p apps, it's already a best practice not to use full-filesystem auto backup
     * - rather than sticking stuff in a specific "don't back up" dir, apps should be specifically
     * including paths via the XML rules.
     *
     * <p>Note 2: no-backup folder is only supported in API 21+.
     *
     * <p>Note 3: no-backup folder is not supported by ProtoDataStore yet: b/251856826.
     */
    NO_BACKUP
}