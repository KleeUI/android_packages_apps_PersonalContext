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

/**
 * Encryption type to use if File based encryption is enabled. If disabled, this is ignored, and the
 * system default is used.
 */
public enum DirectBoot {
    DEVICE, // Use the device credentials (DirectBoot). Available before the user unlocks the device.
    CREDENTIAL, // Default. The user must unlock the device before this data can be accessed.
}
