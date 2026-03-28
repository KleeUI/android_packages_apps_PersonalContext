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

import dagger.MapKey
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap

/** Dagger module to provide the map of AceDocumentMappers. */
@Module
object AceDocumentMapperModule {
    @Provides
    @IntoMap
    @DocumentMapperKey(MapperType.PERSON)
    fun providePersonMapper(): AceDocumentMapper<Any> = PersonMapper

    @Provides
    @IntoMap
    @DocumentMapperKey(MapperType.RESERVATION)
    fun provideReservationMapper(): AceDocumentMapper<Any> = ReservationMapper

    @Provides
    @IntoMap
    @DocumentMapperKey(MapperType.TRANSPORTATION)
    fun provideTransportationMapper(): AceDocumentMapper<Any> = TransportationMapper
}

/** Enum representing the type of document mapper. */
enum class MapperType {
    PERSON,
    RESERVATION,
    TRANSPORTATION,
}

/** Custom Dagger MapKey for binding AceDocumentMappers. */
@MapKey annotation class DocumentMapperKey(val value: MapperType)
