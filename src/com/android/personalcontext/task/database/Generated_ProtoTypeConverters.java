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

// @javax.annotation.Generated(
//        "x.protobuf.contrib.androidx.room.ProtobufTypeConverterProcessor")
public final class Generated_ProtoTypeConverters {
    @androidx.room.TypeConverter
    public static byte[] serializeSessionTag(
            com.android.personalcontext.common.task.proto.SessionTagProto.SessionTag message) {
        return message == null ? null : message.toByteArray();
    }

    @androidx.room.TypeConverter
    public static com.android.personalcontext.common.task.proto.SessionTagProto.SessionTag
    deserializeSessionTag(byte[] bytes) {
        try {
            // Note for OSI: Replace getGeneratedRegistry() with getEmptyRegistry()
            return bytes == null
                    ? null
                    : com.android.personalcontext.common.task.proto.SessionTagProto.SessionTag
                            .parseFrom(bytes, com.google.protobuf.ExtensionRegistryLite.getEmptyRegistry());
        } catch (com.google.protobuf.InvalidProtocolBufferException e) {
            throw new IllegalArgumentException(e);
        }
    }

    @androidx.room.TypeConverter
    public static byte[] serializeSessionResults(
            com.android.personalcontext.common.proto.SessionResultsProto.SessionResults message) {
        return message == null ? null : message.toByteArray();
    }

    @androidx.room.TypeConverter
    public static com.android.personalcontext.common.proto.SessionResultsProto.SessionResults
    deserializeSessionResults(byte[] bytes) {
        try {
            // Note for OSI: Replace getGeneratedRegistry() with getEmptyRegistry()
            return bytes == null
                    ? null
                    : com.android.personalcontext.common.proto.SessionResultsProto.SessionResults
                            .parseFrom(bytes, com.google.protobuf.ExtensionRegistryLite.getEmptyRegistry());
        } catch (com.google.protobuf.InvalidProtocolBufferException e) {
            throw new IllegalArgumentException(e);
        }
    }

    @androidx.room.TypeConverter
    public static byte[] serializeProducerOutputData(
            com.android.personalcontext.common.proto.ProducerOutputCacheProto.ProducerOutputData
                    message) {
        return message == null ? null : message.toByteArray();
    }

    @androidx.room.TypeConverter
    public static com.android.personalcontext.common.proto.ProducerOutputCacheProto
            .ProducerOutputData
    deserializeProducerOutputData(byte[] bytes) {
        try {
            // Note for OSI: Replace getGeneratedRegistry() with getEmptyRegistry()
            return bytes == null
                    ? null
                    : com.android.personalcontext.common.proto.ProducerOutputCacheProto
                            .ProducerOutputData.parseFrom(
                                    bytes, com.google.protobuf.ExtensionRegistryLite.getEmptyRegistry());
        } catch (com.google.protobuf.InvalidProtocolBufferException e) {
            throw new IllegalArgumentException(e);
        }
    }

    @androidx.room.TypeConverter
    public static Integer serializeCacheConverterType(
            com.android.personalcontext.common.cache.proto.CacheConverterTypeProto
                    .CacheConverterType
                    value) {
        return value == null ? null : value.getNumber();
    }

    @androidx.room.TypeConverter
    public static com.android.personalcontext.common.cache.proto.CacheConverterTypeProto
            .CacheConverterType
    deserializeCacheConverterType(Integer value) {
        return value == null
                ? null
                : com.android.personalcontext.common.cache.proto.CacheConverterTypeProto
                        .CacheConverterType.forNumber(value);
    }

    @androidx.room.TypeConverter
    public static byte[] serializeSessionResultsTag(
            com.android.personalcontext.common.task.proto.SessionResultsTagProto.SessionResultsTag
                    message) {
        return message == null ? null : message.toByteArray();
    }

    @androidx.room.TypeConverter
    public static com.android.personalcontext.common.task.proto.SessionResultsTagProto
            .SessionResultsTag
    deserializeSessionResultsTag(byte[] bytes) {
        try {
            // Note for OSI: Replace getGeneratedRegistry() with getEmptyRegistry()
            return bytes == null
                    ? null
                    : com.android.personalcontext.common.task.proto.SessionResultsTagProto
                            .SessionResultsTag.parseFrom(
                                    bytes, com.google.protobuf.ExtensionRegistryLite.getEmptyRegistry());
        } catch (com.google.protobuf.InvalidProtocolBufferException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private Generated_ProtoTypeConverters() {}
}

// Emanated from II.B.[0] KAPT_STUBS_K2-JAVAC_APT-com.google.protobuf.contrib.androidx.room.ProtobufTypeConverterProcessor[0]
// Fabricated for //java/com/google/android/apps/pixel/psi/task/database:database
