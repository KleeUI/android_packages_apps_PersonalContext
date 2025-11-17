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

package com.android.personalcontext.common.utils

import com.android.personalcontext.common.proto.DataSourceProto.DataSource as DataSourceProto
import com.android.personalcontext.storage.config.DataSource

fun dataSourceEnumToProto(dataSource: DataSource): DataSourceProto {
    return when (dataSource) {
        DataSource.FOUNDATIONAL -> DataSourceProto.DATA_SOURCE_FOUNDATIONAL
        else -> DataSourceProto.DATA_SOURCE_UNKNOWN
    }
}

fun dataSourceProtoToEnum(dataSourceProto: DataSourceProto): DataSource {
    return when (dataSourceProto) {
        DataSourceProto.DATA_SOURCE_FOUNDATIONAL -> DataSource.FOUNDATIONAL
        else -> DataSource.UNKNOWN
    }
}
