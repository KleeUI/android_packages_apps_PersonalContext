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

package com.android.personalcontext.common.document

/**
 * An interface that represents a view of a document.
 *
 * @property clazz The class of the document.
 * @property fields The fields that have the possibility to be updated in the document.
 */
interface DocumentView {
    val clazz: Class<out Document<*>>
    val fields: Set<String>
}

private object AllFieldsSet : AbstractSet<String>() {
    override fun contains(element: String) = true

    override val size: Int
        get() = Int.MAX_VALUE

    override fun iterator(): Iterator<String> = emptySet<String>().iterator()
}

object DocumentViewWithAllFields : DocumentView {
    override val clazz: Class<out Document<*>> = Document::class.java
    override val fields: Set<String> = AllFieldsSet
}
