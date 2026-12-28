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
package com.android.launcher3

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.launcher3.util.IntArray
import com.android.launcher3.util.IntSet
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class WorkspacePageReorderTest {

    @Test
    fun movePages_oneByOne() {
        assertThat(move(0, 3, 1)).containsExactly(1, 2, 3, 0, 4, 5).inOrder()
        assertThat(move(4, 1, 1)).containsExactly(0, 4, 1, 2, 3, 5).inOrder()
    }

    @Test
    fun movePages_inPairs() {
        assertThat(move(0, 4, 2)).containsExactly(2, 3, 4, 5, 0, 1).inOrder()
        assertThat(move(4, 2, 2)).containsExactly(0, 1, 4, 5, 2, 3).inOrder()
    }

    @Test
    fun getPageGroupStarts_singlePanel_returnsEveryPageStart() {
        val starts = Workspace.getPageGroupStarts(IntArray.wrap(0, 1, 2, 3), 1)
        assertThat(starts.toArray().asList()).containsExactly(0, 1, 2, 3).inOrder()
    }

    @Test
    fun getPageGroupStarts_twoPanel_returnsPairStarts() {
        val starts = Workspace.getPageGroupStarts(IntArray.wrap(0, 1, 2, 3, 4, 5), 2)
        assertThat(starts.toArray().asList()).containsExactly(0, 2, 4).inOrder()
    }

    @Test
    fun getPersistedWorkspaceScreenIds_parsesCommaSeparatedOrder() {
        val ids = Workspace.getPersistedWorkspaceScreenIds("0,1,2")
        assertThat(ids.getArray().toArray().asList()).containsExactly(0, 1, 2).inOrder()
    }

    @Test
    fun getPersistedWorkspaceScreenIds_ignoresInvalidEntries() {
        val ids = Workspace.getPersistedWorkspaceScreenIds("2, ,x,0")
        assertThat(ids.getArray().toArray().asList()).containsExactly(0, 2).inOrder()
    }

    @Test
    fun shouldPreserveEmptyScreenWhenStripping_skipsPersistedNonExtraScreens() {
        val persisted = IntSet.wrap(0, 1, 2)
        assertThat(
            Workspace.shouldPreserveEmptyScreenWhenStripping(2, persisted, false),
        ).isTrue()
        assertThat(
            Workspace.shouldPreserveEmptyScreenWhenStripping(
                Workspace.EXTRA_EMPTY_SCREEN_ID,
                persisted,
                true,
            ),
        ).isFalse()
        assertThat(
            Workspace.shouldPreserveEmptyScreenWhenStripping(3, persisted, false),
        ).isFalse()
    }

    private fun move(from: Int, to: Int, count: Int): List<Int> {
        val order = IntArray.wrap(0, 1, 2, 3, 4, 5)
        Workspace.movePages(order, from, to, count)
        return order.toArray().asList()
    }
}
