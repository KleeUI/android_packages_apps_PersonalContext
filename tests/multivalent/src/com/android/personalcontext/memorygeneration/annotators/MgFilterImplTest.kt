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

package com.android.personalcontext.memorygeneration.annotators

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.storage.appsearch.documents.l0.Message
import com.android.personalcontext.storage.appsearch.documents.l0.Participant
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MgFilterImplTest {
    private val mgFilter: MgFilterImpl = MgFilterImpl(MemoryGenerationConfig())

    @Test
    fun filterL0DataForMg_message() {
        val shortMessageL0Data =
            MessageL0Data(
                Message(
                    id = MESSAGE_ID,
                    text = "short text",
                    dateReceived = DATE_RECEIVED_MS,
                    participant = Participant(id = "participant_id"),
                )
            )
        val longMessageL0Data =
            MessageL0Data(
                Message(
                    id = MESSAGE_ID,
                    // Text with more than MIN_MESSAGE_LENGTH_FOR_MG words.
                    text = "long long long long long long long long long text",
                    dateReceived = DATE_RECEIVED_MS,
                    participant = Participant(id = "participant_id"),
                )
            )
        val oldMessageL0Data =
            MessageL0Data(
                Message(
                    id = MESSAGE_ID,
                    text = "long long long long long long long long long text",
                    participant = Participant(id = "participant_id"),
                    dateReceived = 123L,
                )
            )
        val messageStartWithWhat =
            MessageL0Data(
                Message(
                    id = MESSAGE_ID,
                    text = "when do you see this long long long long long long long long text",
                    dateReceived = DATE_RECEIVED_MS,
                )
            )
        val spamMessageL0Data =
            MessageL0Data(
                Message(
                    id = MESSAGE_ID,
                    text = "long long long long long long long long long text",
                    participant = Participant(id = "participant_id", isSpam = true),
                    dateReceived = DATE_RECEIVED_MS,
                )
            )
        val nonParticipantMessageL0Data =
            MessageL0Data(
                Message(
                    id = MESSAGE_ID,
                    text = "long long long long long long long long long text",
                    participant = null,
                    dateReceived = DATE_RECEIVED_MS,
                )
            )
        assertThat(mgFilter.checkFilterForL0DataMg(shortMessageL0Data, NOW_MS).isExcluded).isTrue()
        assertThat(
                mgFilter.checkFilterForL0DataMg(shortMessageL0Data, NOW_MS).isExcludedBeforeGrouping
            )
            .isFalse()
        assertThat(mgFilter.checkFilterForL0DataMg(longMessageL0Data, NOW_MS).isExcluded).isFalse()
        assertThat(
                mgFilter.checkFilterForL0DataMg(longMessageL0Data, NOW_MS).isExcludedBeforeGrouping
            )
            .isFalse()
        assertThat(mgFilter.checkFilterForL0DataMg(oldMessageL0Data, NOW_MS).isExcluded).isTrue()
        assertThat(
                mgFilter.checkFilterForL0DataMg(oldMessageL0Data, NOW_MS).isExcludedBeforeGrouping
            )
            .isTrue()
        assertThat(mgFilter.checkFilterForL0DataMg(messageStartWithWhat, NOW_MS).isExcluded)
            .isTrue()
        assertThat(
                mgFilter
                    .checkFilterForL0DataMg(messageStartWithWhat, NOW_MS)
                    .isExcludedBeforeGrouping
            )
            .isTrue()
        assertThat(mgFilter.checkFilterForL0DataMg(spamMessageL0Data, NOW_MS).isExcluded).isTrue()
        assertThat(
                mgFilter.checkFilterForL0DataMg(spamMessageL0Data, NOW_MS).isExcludedBeforeGrouping
            )
            .isTrue()
        assertThat(mgFilter.checkFilterForL0DataMg(nonParticipantMessageL0Data, NOW_MS).isExcluded)
            .isTrue()
        assertThat(
                mgFilter
                    .checkFilterForL0DataMg(nonParticipantMessageL0Data, NOW_MS)
                    .isExcludedBeforeGrouping
            )
            .isTrue()
    }

    private companion object {
        const val DATE_RECEIVED_MS = 1747597643000L
        const val MESSAGE_ID = "message_id"
        const val NOW_MS = DATE_RECEIVED_MS + 86400000L // Add one day
    }
}
