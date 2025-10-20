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
package com.google.android.localtestapp

// kotlin import. Keep sorted.
import com.android.personalcontext.common.concurrent.Background
import com.android.personalcontext.common.processor.ProcessorType
import com.android.personalcontext.common.processor.ValidationResult
import com.android.personalcontext.common.producer.ErrorProducerOutput
import com.android.personalcontext.common.producer.NullProducerInput
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode
import com.android.personalcontext.common.producer.ProducerEvent
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerMetadata
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType
import com.android.personalcontext.common.producer.SkipProducerOutput
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskResponse

// proto import. Keep sorted.
import com.android.personalcontext.common.feature.proto.ChatDataProto.ChatMessage
import com.android.personalcontext.common.feature.proto.ChatDataProto.ChatMessages

// original import
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

class PersonalContextActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }
}
