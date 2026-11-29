package com.nigutu.app

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Test

class MusicTrackTest {
    @Test
    fun trackRetainsMetadataAndUri() {
        val uri = Uri.parse("content://media/external/audio/media/42")
        val track = MusicTrack(42L, "Test song", "Test artist", "Test album", 120_000L, uri)
        assertEquals("Test song", track.title)
        assertEquals("Test artist", track.artist)
        assertEquals(uri, track.contentUri)
    }
}
