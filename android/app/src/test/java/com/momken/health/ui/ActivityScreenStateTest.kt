package com.momken.health.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityScreenStateTest {
    @Test fun loadingTakesPrecedenceOverPreviousErrorAndData() {
        assertEquals(ActivityContentState.LOADING, activityContentState(true, "network error", 4))
    }

    @Test fun errorIsDistinctFromAnEmptyActivityTimeline() {
        assertEquals(ActivityContentState.ERROR, activityContentState(false, "network error", 0))
    }

    @Test fun emptyStateAppearsOnlyAfterSuccessfulEmptyResponse() {
        assertEquals(ActivityContentState.EMPTY, activityContentState(false, "", 0))
    }

    @Test fun existingEventsProduceContentState() {
        assertEquals(ActivityContentState.CONTENT, activityContentState(false, "", 1))
    }
}
