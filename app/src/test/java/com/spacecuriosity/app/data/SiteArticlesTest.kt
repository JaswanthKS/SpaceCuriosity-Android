package com.spacecuriosity.app.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteArticlesTest {
    @Test fun readsTheAwsNewsFile() {
        val article = SiteRepository.parseArticles(
            JSONArray(
                """[{"id":7,"date":"2026-12-20T10:00:00+00:00","link":"https://www.spacecuriosity.com/fermi/",
                "title":"Why Haven&#8217;t We","excerpt":"One &amp; two","image":"https://x.test/m.jpg"},
                {"id":8,"link":"https://elsewhere.test/","title":"Other site"}]"""
            )
        ).single()
        assertEquals("Why Haven’t We", article.title)
        assertEquals("One & two", article.excerpt)
        assertEquals("2026-12-20", article.published)
        assertEquals("https://x.test/m.jpg", article.imageUrl)
    }

    @Test fun readsTheWebsitesOwnFileAsTheBackup() {
        val article = SiteRepository.parseArticles(
            JSONArray(
                """[{"id":7,"date":"2026-12-20T10:00:00+00:00","link":"https://www.spacecuriosity.com/fermi/",
                "title":{"rendered":"Fermi"},"excerpt":{"rendered":"<p>Why</p>"}}]"""
            )
        ).single()
        assertEquals("Fermi", article.title)
        assertEquals("Why", article.excerpt)
        assertNull(article.imageUrl)
    }
}
