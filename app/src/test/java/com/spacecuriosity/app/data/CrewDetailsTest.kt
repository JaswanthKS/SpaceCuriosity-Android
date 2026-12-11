package com.spacecuriosity.app.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

class CrewDetailsTest {
    @Test fun portraitsAndStationsAreRead() {
        val people = JSONArray(
            """[
              {"name":"A","image":"https://example.org/a.jpg","station":"International Space Station"},
              {"name":"B","image":"","station":"International Space Station"},
              {"name":"C","image":"http://example.org/c.jpg","station":"Tiangong space station"},
              {"name":"D","image":"https://example.org/d.jpg","station":"Tiangong space station"}
            ]"""
        )
        val (photos, onIss, onTiangong) = crewDetails(people)
        assertEquals(listOf("https://example.org/a.jpg", "https://example.org/d.jpg"), photos)
        assertEquals(2, onIss)
        assertEquals(2, onTiangong)
    }
}
