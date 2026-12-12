package com.example.pitchvision.data.analysis

import com.example.pitchvision.data.remote.ResultParser
import com.example.pitchvision.domain.analysis.Engine
import java.io.File
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultParserTest {
    private val minimal = """
        {"version":1,"engine":"topview","simulated":false,"pitch":{"length":105,"width":68},
         "duration_s":2.0,"minimap_fps":5,
         "teams":[
           {"id":0,"name":"Equipo A","players":1,"distance_m":10.5,"possession_pct":null,
            "avg_width_m":null,"avg_length_m":null,"heatmap":[[0.0,1.0]]},
           {"id":1,"name":"Equipo B","players":0,"distance_m":0.0,"possession_pct":null,
            "avg_width_m":null,"avg_length_m":null,"heatmap":[[0.0,0.0]]}],
         "players":[{"id":3,"team":0,"distance_m":10.5,"avg_speed_kmh":7.2,"max_speed_kmh":11.0,
                     "sprints":0,"seconds":2.0,"heatmap":[[0.0,1.0]]}],
         "frames":[{"t":0.0,"p":[[3,0,10.0,20.0]],"b":null},
                   {"t":0.2,"p":[[3,0,10.5,20.5]],"b":[11.0,21.0]}]}
    """.trimIndent()

    @Test
    fun `parses teams, players and minimap frames`() {
        val result = ResultParser.parse(minimal)
        assertEquals(Engine.TOPVIEW, result.engine)
        assertEquals(false, result.simulated)
        assertEquals(105f, result.pitchLength, 0f)
        assertEquals(2, result.teams.size)
        assertEquals(10.5, result.teams[0].distanceM, 1e-6)
        assertEquals(3, result.players.single().id)
        assertEquals(2, result.frames.size)
        assertEquals(10.5f, result.frames[1].players.single().position.x, 1e-6f)
    }

    @Test
    fun `null possession and null ball are kept as null instead of invented`() {
        val result = ResultParser.parse(minimal)
        assertNull(result.teams[0].possessionPct)
        assertNull(result.teams[0].avgWidthM)
        assertNull(result.frames[0].ball)
        assertNotNull(result.frames[1].ball)
    }

    @Test
    fun `malformed json is reported as a JSONException`() {
        assertThrows(JSONException::class.java) { ResultParser.parse("{esto no es json") }
        assertThrows(JSONException::class.java) { ResultParser.parse("{\"engine\":\"topview\"}") }
    }

    @Test
    fun `the bundled example result is a valid, complete analysis`() {
        // Unit tests run with the module directory (app/) as working directory.
        val file = File("src/main/assets/sample_analysis.json")
        assertTrue("falta el resultado de ejemplo: ${file.absolutePath}", file.exists())
        val result = ResultParser.parse(file.readText())
        assertTrue(result.simulated)
        assertEquals(22, result.players.size)
        assertTrue(result.frames.isNotEmpty())
        assertNotNull(result.teams[0].possessionPct)
        assertTrue(result.frames.any { it.ball != null })
    }
}
