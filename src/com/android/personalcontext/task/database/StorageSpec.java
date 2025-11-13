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

/** Specification for a storage location. */
@AutoValue
public abstract class StorageSpec {
    abstract StorageType type();

    abstract DirectBoot directBoot();

    /**
     * Creates a spec pointing to insecure device-encrypted storage. Use of this method requires a
     * conformance exemption. See go/tiktok-conformance-violations/DIRECT_BOOT.
     */
    public static StorageSpec createDirectBoot(StorageType type) {
        return new AutoValue_StorageSpec(type, DirectBoot.DEVICE);
    }

    /** Creates a spec pointing to normal, credential-encrypted storage. */
    public static StorageSpec create(StorageType type) {
        return new AutoValue_StorageSpec(type, DirectBoot.CREDENTIAL);
    }

    StorageSpec() {}
}
