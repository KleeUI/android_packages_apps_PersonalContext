/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.personalcontext.task.processor.memorygeneration.entitymappers

import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.uuidgenerator.UuidGenerator

/**
 * Interface for mapping a list of MgEntityData (grouped by a tag) to a specific ACE AppSearch
 * Document type. e.g. EntityType.BUSINESS_ORGANIZATION to Business
 */
interface AceDocumentMapper<out T : Any> {
    /** Maps the list of MgEntityData to the document type T. */
    fun map(
        summary: String,
        entities: List<MgEntityData>,
        documentIdGenerator: UuidGenerator<String>,
    ): T?
}
