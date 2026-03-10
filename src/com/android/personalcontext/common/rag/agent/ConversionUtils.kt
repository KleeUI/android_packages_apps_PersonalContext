/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.common.rag.agent

import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentRegistration
import kotlin.reflect.KClass

internal object ConversionUtils {
  fun <T : Document<T>> convertToDocuments(
    dataList: List<Any>,
    registration: DocumentRegistration<T>,
  ): List<T> {
    return dataList.map { convertToDocument(it, registration) }
  }

  fun <T : Document<T>> convertToDocument(data: Any, registration: DocumentRegistration<T>): T {
    val readConverter = registration.documentConfig.readConverter
    if (readConverter == null) {
      val documentType = registration.documentType
      val storageSchemaClass = registration.documentConfig.storageSchemaConfig.storageSchemaClass
      if (documentType.kClass == storageSchemaClass) {
        return convertToDocument(data, documentType.kClass)
      } else {
        throw IllegalArgumentException(
          "Can not convert data to document of type ${documentType.name}"
        )
      }
    } else {
      return readConverter.convertToDocument(data)
    }
  }

  private fun <T : Document<T>> convertToDocument(input: Any, kClass: KClass<T>): T {
    if (input is GenericDocument) {
      return input.toDocumentClass(kClass.java)
    } else if (kClass.isInstance(input)) {
      @Suppress("UNCHECKED_CAST")
      return input as T
    }
    throw IllegalStateException("Failed to convert $input to ${kClass.qualifiedName}")
  }
}