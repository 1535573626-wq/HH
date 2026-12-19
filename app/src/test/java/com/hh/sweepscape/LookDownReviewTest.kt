package com.hh.sweepscape

import com.hh.sweepscape.content.LookDownReview
import org.junit.Assert.*
import org.junit.Test

class LookDownReviewTest {
    @Test fun finishingWhileLookingAtTheFloorDoesNotOpenAnotherPanel() {
        val review = LookDownReview()
        assertFalse(review.sample(true, -.51f))
        assertFalse(review.sample(true, -.56f))
        assertTrue(review.sample(true, -.93f))
        assertFalse(review.sample(false, -.93f))
        assertFalse(review.sample(true, -.93f))
    }

    @Test fun intentionalLookDownWorksAfterLiftingHeadAndResistsJitter() {
        val review = LookDownReview()
        assertFalse(review.sample(true, -.7f))
        assertFalse(review.sample(true, 0f))
        assertTrue(review.sample(true, -.5f))
        assertTrue(review.sample(true, -.47f))
        assertFalse(review.sample(true, -.3f))
    }
}
