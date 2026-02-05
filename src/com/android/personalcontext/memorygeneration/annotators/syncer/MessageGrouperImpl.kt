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

package com.android.personalcontext.memorygeneration.annotators.syncer

import android.util.Log
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.memorygeneration.annotators.DocumentSnapshotDiff
import com.android.personalcontext.memorygeneration.annotators.L0DocAndL1Metadata
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.appsearch.documents.MessageGroupMetadata
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.android.personalcontext.task.processor.memorygeneration.MemoryGenerationUtils.doesL1NeedToBeUpdated
import com.android.personalcontext.task.processor.memorygeneration.MemoryGenerationUtils.isL0DataDeletedOnly
import javax.inject.Inject

class MessageGrouperImpl
@Inject
internal constructor(
    private val mgConfigReader: MemoryGenerationConfig,
    private val timeSource: TimeSource,
) : MessageGrouper {

    override fun groupMessages(
        messages: List<MessageL0Data>,
        l1MetadataList: List<MemoryMetadata>,
        syncerConfig: SyncerConfig,
    ): DocumentSnapshotDiff {
        Log.i(TAG, String.format("groupMessages: useLegion: %s", syncerConfig.useLegion))
        Log.i(TAG, String.format("groupMessages: message ids: %s", messages.map { it.id }))
        Log.i(TAG, String.format("groupMessages: l1MetadataList: %s", l1MetadataList))
        // Fulfill the message grouping metadata for the given L1 metadata.
        val idToL0Data = messages.associateBy { it.id }
        val l1MetadataListFulfilled =
            l1MetadataList.map { updateMessageGroupInL1Metadata(it, idToL0Data) }

        // Construct conversation id to messages / L1 metadata list map.
        val conversationIdToMessages = messages.groupBy { it.conversationId }
        val conversationIdToL1MetadataList =
            l1MetadataListFulfilled
                .filter { it.messageGroup != null }
                .groupBy { it.messageGroup?.conversationId ?: "" }

        val snapshotDiff =
            DocumentSnapshotDiff(
                dataSource = DataSource.MESSAGE,
                // Delete all L1 metadata without message group info.
                // We have fulfilled the message grouping metadata for the L1 metadata.
                // If the message group is not present, it means all the L0 data are deleted for the
                // L1
                // metadata. We can delete this memory.
                toDelete = l1MetadataListFulfilled.filter { it.messageGroup == null }.map { it.id },
            )

        for (conversationId in conversationIdToMessages.keys) {
            val messagesInConversation = conversationIdToMessages[conversationId]!!
            val l1MetadataListInConversation =
                conversationIdToL1MetadataList[conversationId] ?: emptyList()
            val snapshotDiffsInConversation =
                computeSnapshotInConversation(
                    conversationId,
                    messagesInConversation,
                    l1MetadataListInConversation,
                    syncerConfig,
                )
            Log.i(
                TAG,
                String.format(
                    "groupMessages snapshotDiffsInConversation: %s, %s",
                    conversationId,
                    snapshotDiffsInConversation.toDebugString(),
                ),
            )
            snapshotDiff.addSnapshotDiff(snapshotDiffsInConversation)
        }
        // Remove the l1 metadata with non-existing conversation id now.
        val conversationIdsRemoved =
            conversationIdToL1MetadataList.keys - conversationIdToMessages.keys
        for (conversationId in conversationIdsRemoved) {
            val l1MetadataListInConversation = conversationIdToL1MetadataList[conversationId]!!
            snapshotDiff.toDelete += l1MetadataListInConversation.map { it.id }
        }

        Log.i(
            TAG,
            String.format("groupMessages grouped snapshot diff: %s", snapshotDiff.toDebugString()),
        )
        return snapshotDiff
    }

    // Fulfill the message grouping metadata for the existing L1 memory.
    // - If the L1 memory has message grouping metadata, return the original L1 metadata.
    // - If the L0 data is not found, it means the L1 memory will be deleted, return the original L1
    // metadata with cleared conversation id.
    // - Else fill the message grouping metadata by L0 doc views.
    private fun updateMessageGroupInL1Metadata(
        l1Metadata: MemoryMetadata,
        idToMessages: Map<String, MessageL0Data>,
    ): MemoryMetadata {
        if (l1Metadata.messageGroup != null) {
            return l1Metadata
        }
        val message = idToMessages[l1Metadata.sourceDataIds.first()]
        if (message == null) {
            // Clear the message group info if the L0 data is not found.
            return l1Metadata.copy(messageGroup = null)
        }
        return l1Metadata.copy(
            messageGroup =
                MessageGroupMetadata(
                    conversationId = message.conversationId,
                    isOpening = false,
                    startTimeMs = message.document.dateReceived,
                    endTimeMs = message.document.dateReceived,
                )
        )
    }

    private fun computeSnapshotInConversation(
        conversationId: String,
        messages: List<MessageL0Data>,
        l1MetadataList: List<MemoryMetadata>,
        syncerConfig: SyncerConfig,
    ): DocumentSnapshotDiff {
        val hasDestinationSender =
            messages.any {
                it.document.participant != null && it.document.participant!!.isSelf() == false
            }

        val toDelete: MutableList<String> = mutableListOf()
        val toUpdate: MutableList<L0DocAndL1Metadata> = mutableListOf()
        val toUpdateL1Metadata: MutableList<L0DocAndL1Metadata> = mutableListOf()
        val toAdd: MutableList<L0DocAndL1Metadata> = mutableListOf()

        val idToMessage = messages.associateBy { it.id }
        val frozenL1MetadataList = l1MetadataList.filter { it.messageGroup?.isOpening != true }
        val openingL1MetadataList = l1MetadataList.filter { it.messageGroup?.isOpening == true }

        val processedMessageIds = mutableSetOf<String>()
        val lastMessageReceivedTimeMs = messages.maxOf { it.document.dateReceived }

        val currentTimeMs = timeSource.instant().toEpochMilli()
        val isGroupOpening: (endTimeMs: Long) -> Boolean = { endTimeMs ->
            endTimeMs == lastMessageReceivedTimeMs &&
                currentTimeMs - endTimeMs < mgConfigReader.messageGroupIntervalMs
        }

        // Step1. Processing the existing frozen message group.
        // The frozen message group could be
        // - updated if some of the messages are removed or hash is changed.
        // - deleted if all messages are removed.
        for (l1Meta in frozenL1MetadataList) {
            val messages = l1Meta.sourceDataIds.map { idToMessage[it] }.filterNotNull()
            if (messages.isEmpty()) {
                toDelete.add(l1Meta.id)
            } else if (doesL1NeedToBeUpdated(messages, l1Meta, syncerConfig).needToUpdate) {
                if (isL0DataDeletedOnly(messages, l1Meta)) {
                    // The L0 data is partially deleted. Keep the memory and do not run MG.
                } else {
                    toUpdate.add(
                        L0DocAndL1Metadata(messages, l1Meta, messageGroupIsOpening = false)
                    )
                }
            }
            processedMessageIds.addAll(messages.map { it.id })
        }

        // Step2. Processing the existing opening message group
        //   - Add message to the group until it is frozen.
        // It might have two opening message group due to the uncertainty of MG execution order.
        // Example:
        //   - Before: group A[1, 2]: Open
        //   - New message 3, 4, 5 coming in next sync, and 3 is close to 2, but 4 and 5 are not.
        //   - Execute: A[1, 2, 3] -> Close, group B[4, 5] -> Open
        //   - Possible result: A[1,2]: Open, B[4,5]: Open (if MG of B is executed early)
        // We need to push all left messages to the opening group and close the group.
        //   - Close all existing opening group.
        //   - After step3 (generate new group), pick up the last message group and set it as
        // opening.
        val messagesNotInGroup =
            messages
                .filter { it.id !in processedMessageIds }
                .filter { message ->
                    !openingL1MetadataList.any { it.sourceDataIds.contains(message.id) }
                }
        val messagesSorted = messagesNotInGroup.sortedBy { it.document.dateReceived }
        val openingL1MetadataListSorted =
            openingL1MetadataList.sortedBy { it.messageGroup?.startTimeMs ?: 0 }

        // Compute the max messages in the group.
        // We can only group messages for the conversation with known destination sender.
        // Otherwise we can't tell which the message is sender by self or remote and couldn't
        // construct the conversation texts.
        val maxMessagesInGroup =
            if (hasDestinationSender) {
                mgConfigReader.messageGroupMaxCount
            } else {
                1
            }

        var indexOfMessage = 0
        // Push messages to each opening group if possible
        for (l1Meta in openingL1MetadataListSorted) {
            // a) Get the L0 doc views for the L1 metadata, and mark them as processed.
            val messages = l1Meta.sourceDataIds.map { idToMessage[it] }.filterNotNull()
            processedMessageIds.addAll(messages.map { it.id })

            // b) If the L0 doc views are empty, it means the L1 metadata is to be deleted.
            if (messages.isEmpty()) {
                toDelete.add(l1Meta.id)
                continue
            }

            val groupedMessages = messages.toMutableList()
            var groupEndTimeMs = l1Meta.messageGroup?.endTimeMs ?: 0L
            val groupStartTimeMs = l1Meta.messageGroup?.startTimeMs ?: 0L

            // c) Add message to the group is possible:
            //   - The message is close to the last message in the group.
            //   - The message group size is not reaching the max limitation.
            while (indexOfMessage < messagesSorted.size) {
                val message = messagesSorted[indexOfMessage]
                if (message.document.dateReceived < groupStartTimeMs) {
                    indexOfMessage++
                } else if (
                    groupedMessages.size < maxMessagesInGroup &&
                        message.document.dateReceived - groupEndTimeMs <
                            mgConfigReader.messageGroupIntervalMs
                ) {
                    groupedMessages.add(message)
                    processedMessageIds.add(message.id)
                    groupEndTimeMs = Math.max(groupEndTimeMs, message.document.dateReceived)
                    indexOfMessage++
                } else {
                    break
                }
            }
            val groupedMessagesSorted = groupedMessages.sortedBy { it.document.dateReceived }

            // d) Add the grouped message to toUpdate or toUpdateL1Metadata.
            //   - If the L0 data of the group is changed, we need to run MG to update the L1
            // memory.
            //   - If the L0 data is not changed, but the group is closed, we need to update the L1
            // metadata with closed status.
            val messageGroupIsOpening = isGroupOpening(groupEndTimeMs)
            if (doesL1NeedToBeUpdated(groupedMessagesSorted, l1Meta, syncerConfig).needToUpdate) {
                toUpdate.add(
                    L0DocAndL1Metadata(
                        groupedMessagesSorted,
                        l1Meta,
                        messageGroupIsOpening = messageGroupIsOpening,
                    )
                )
            } else if (!messageGroupIsOpening) {
                toUpdateL1Metadata.add(
                    L0DocAndL1Metadata(
                        groupedMessagesSorted,
                        l1Meta,
                        messageGroupIsOpening = messageGroupIsOpening,
                    )
                )
            }
        }

        // Step3. Processing the remaining messages
        val remainingMessagesSorted =
            messages.filter { it.id !in processedMessageIds }.sortedBy { it.document.dateReceived }
        var groupedMessages = mutableListOf<MessageL0Data>()
        for (message in remainingMessagesSorted) {
            if (groupedMessages.isEmpty()) {
                groupedMessages.add(message)
            } else if (
                groupedMessages.size < maxMessagesInGroup &&
                    message.document.dateReceived - groupedMessages.last().document.dateReceived <
                        mgConfigReader.messageGroupIntervalMs
            ) {
                groupedMessages.add(message)
            } else {
                // Add the grouped message to toAdd with frozen status of message grouping
                toAdd.add(L0DocAndL1Metadata(groupedMessages, messageGroupIsOpening = false))
                // Start a new group with the message
                groupedMessages = mutableListOf(message)
            }
        }
        if (groupedMessages.isNotEmpty()) {
            val messageGroupIsOpening = isGroupOpening(groupedMessages.last().document.dateReceived)
            toAdd.add(
                L0DocAndL1Metadata(groupedMessages, messageGroupIsOpening = messageGroupIsOpening)
            )
        }

        return DocumentSnapshotDiff(
            dataSource = DataSource.MESSAGE,
            toAdd = toAdd,
            toUpdate = toUpdate,
            toUpdateL1Metadata = toUpdateL1Metadata,
            toDelete = toDelete,
            toKeep = 0,
            filtered = 0,
            filteredToday = 0,
            l0MemoryCount = 0,
            l0MemoryCountToday = 0,
            l1MemoryCount = 0,
        )
    }

    companion object {
        const val TAG = "MessageGrouperImpl"
    }
}
