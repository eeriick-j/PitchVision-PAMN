package com.example.pitchvision.domain.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerUrlTest {
    @Test
    fun `accepts http and https hosts with optional port`() {
        assertEquals("http://10.0.2.2:8000", ServerUrl.normalize("http://10.0.2.2:8000"))
        assertEquals("https://api.example.com", ServerUrl.normalize("https://api.example.com"))
        assertEquals("http://192.168.1.20:8000", ServerUrl.normalize("  http://192.168.1.20:8000/  "))
        assertEquals("http://localhost:8000", ServerUrl.normalize("http://localhost:8000/api/health"))
    }

    @Test
    fun `rejects addresses that are not http urls`() {
        assertNull(ServerUrl.normalize(""))
        assertNull(ServerUrl.normalize("10.0.2.2:8000"))
        assertNull(ServerUrl.normalize("ftp://server"))
        assertNull(ServerUrl.normalize("http://"))
        assertNull(ServerUrl.normalize("http://bad host"))
    }
}
