package ua.chynnist.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FollowedStoreTest {
    @Test fun newestOnTopAndNoTwice() {
        val one = FollowedStore.toggled(emptyList(), "laws/1", true)
        val two = FollowedStore.toggled(one, "laws/2", true)
        assertEquals(listOf("laws/2", "laws/1"), two)
        assertEquals(listOf("laws/1", "laws/2"), FollowedStore.toggled(two, "laws/1", true))
        assertEquals(listOf("laws/2"), FollowedStore.toggled(two, "laws/1", false))
    }

    @Test fun neverLongerThanTheLimit() {
        val many = (1..FollowedStore.MAX).map { "laws/$it" }
        val more = FollowedStore.toggled(many, "laws/new", true)
        assertEquals(FollowedStore.MAX, more.size)
        assertEquals("laws/new", more.first())
    }
}
