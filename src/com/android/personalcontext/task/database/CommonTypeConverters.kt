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

import androidx.room.TypeConverter
import com.android.personalcontext.common.task.SessionType
import java.time.Instant

/** Common type converters for the task database. */
object CommonTypeConverters {
    @TypeConverter
    fun sessionTypeToString(sessionType: SessionType): String {
        return sessionType.name
    }

    @TypeConverter
    fun stringToSessionType(sessionType: String): SessionType {
        return runCatching { SessionType.valueOf(sessionType) }.getOrDefault(SessionType.UNKNOWN)
    }

    /** Converts [Instant] to timestamp in millis of type [Long]. */
    @TypeConverter fun toLong(instant: Instant): Long = instant.toEpochMilli()

    /** Converts timestamp in millis of type [Long] to [Instant]. */
    @TypeConverter
    fun fromLong(timestampMillis: Long): Instant = Instant.ofEpochMilli(timestampMillis)
}
