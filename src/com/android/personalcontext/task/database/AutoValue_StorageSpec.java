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

// import javax.annotation.processing.Generated;
import org.jspecify.annotations.Nullable;

// @Generated("x.auto.value.processor.AutoValueProcessor")
final class AutoValue_StorageSpec extends StorageSpec {

    private final StorageType type;

    private final DirectBoot directBoot;

    AutoValue_StorageSpec(
            StorageType type,
            DirectBoot directBoot) {
        if (type == null) {
            throw new NullPointerException("Null type");
        }
        this.type = type;
        if (directBoot == null) {
            throw new NullPointerException("Null directBoot");
        }
        this.directBoot = directBoot;
    }

    @Override
    StorageType type() {
        return type;
    }

    @Override
    DirectBoot directBoot() {
        return directBoot;
    }

    @Override
    public String toString() {
        return "StorageSpec{"
                + "type=" + type + ", "
                + "directBoot=" + directBoot
                + "}";
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (o == this) {
            return true;
        }
        if (o instanceof StorageSpec) {
            StorageSpec that = (StorageSpec) o;
            return this.type.equals(that.type())
                    && this.directBoot.equals(that.directBoot());
        }
        return false;
    }

    @Override
    public int hashCode() {
        int h$ = 1;
        h$ *= 1000003;
        h$ ^= type.hashCode();
        h$ *= 1000003;
        h$ ^= directBoot.hashCode();
        return h$;
    }

}