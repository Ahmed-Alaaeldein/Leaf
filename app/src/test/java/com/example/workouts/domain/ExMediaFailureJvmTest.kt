package com.example.workouts.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException

class ExMediaFailureJvmTest {

    @Test
    fun classifyThrowableMapsExpectedReasonTokens() {
        assertEquals("FileNotFound", classifyMediaThrowableReason(FileNotFoundException("x")))
        assertEquals("IllegalState", classifyMediaThrowableReason(IllegalStateException("bad")))
        assertEquals("IOException", classifyMediaThrowableReason(IOException("io")))
    }

    @Test
    fun formatMediaFailureLogUsesExactFormat() {
        assertEquals(
            "key=GIFSET:0001 file=0001.mp4 reason=FileNotFound",
            formatMediaFailureLog("GIFSET:0001", "0001.mp4", "FileNotFound")
        )
        assertEquals(
            "key=GIFSET:0002 file=0002.mp4 reason=MediaPlayerError what=1 extra=-19",
            formatMediaFailureLog(
                exerciseKey = "GIFSET:0002",
                fileName = "0002.mp4",
                reason = formatMediaPlayerErrorReason(1, -19)
            )
        )
    }
}
