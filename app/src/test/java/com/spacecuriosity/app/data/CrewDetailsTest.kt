package com.spacecuriosity.app.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

class CrewDetailsTest {
    @Test fun peopleAreCountedByStation() {
        val people = JSONArray(
            """[
              {"name":"A","station":"International Space Station"},
              {"name":"B","station":"International Space Station"},
              {"name":"C","station":"Tiangong space station"},
              {"name":"D","station":""}
            ]"""
        )
        assertEquals(2 to 1, stationCounts(people))
        val summary = CrewSummary(4, 0L, 2, 1)
        assertEquals(1, summary.elsewhere)
    }
}
