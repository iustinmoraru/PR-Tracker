package com.iustinmoraru.prtracker.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceCommandParseTest {

    @Test
    fun `start and stop timer are recognised`() {
        assertEquals(VoiceCommand.START, VoiceCommandListener.parse("Start timer"))
        assertEquals(VoiceCommand.STOP, VoiceCommandListener.parse("stop timer"))
        assertEquals(VoiceCommand.STOP, VoiceCommandListener.parse("OK, stop the timer!"))
    }

    @Test
    fun `romanian commands work too`() {
        assertEquals(VoiceCommand.START, VoiceCommandListener.parse("pornește timer-ul"))
        assertEquals(VoiceCommand.STOP, VoiceCommandListener.parse("oprește cronometrul"))
    }

    @Test
    fun `other speech is ignored`() {
        assertNull(VoiceCommandListener.parse("stop"))
        assertNull(VoiceCommandListener.parse("restart the music"))
        assertNull(VoiceCommandListener.parse("what time is it"))
    }
}
