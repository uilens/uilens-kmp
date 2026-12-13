package io.github.uilens.kmp.desktop

import io.github.uilens.kmp.manager.ManagerLook
import kotlin.test.Test
import kotlin.test.assertEquals

class SystemLookTest {
    @Test
    fun theLookFollowsTheSystem() {
        assertEquals(ManagerLook.MacOS, systemLook("Mac OS X"))
        assertEquals(ManagerLook.Windows, systemLook("Windows 11"))
        assertEquals(ManagerLook.Linux, systemLook("Linux"))
        assertEquals(ManagerLook.Linux, systemLook("FreeBSD"))
    }

    @Test
    fun aLookAskedForWinsAndAnUnknownNameIsIgnored() {
        assertEquals(ManagerLook.Web, systemLook("Mac OS X", "web"))
        assertEquals(ManagerLook.Windows, systemLook("Linux", "WINDOWS"))
        assertEquals(ManagerLook.MacOS, systemLook("Mac OS X", "amiga"))
    }
}
