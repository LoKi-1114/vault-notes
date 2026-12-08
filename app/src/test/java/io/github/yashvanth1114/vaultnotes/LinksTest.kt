package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Links
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinksTest {
    private fun texts(s: String) = Links.find(s).map { it.text }

    @Test fun findsLinks() {
        assertEquals(listOf("https://example.com/a?b=1"), texts("see https://example.com/a?b=1 now"))
        assertEquals(listOf("www.netflix.com"), texts("Watch on www.netflix.com."))
        assertEquals(listOf("viki.com/tv/123"), texts("viki.com/tv/123, then sleep"))
        assertEquals(listOf("https://en.wikipedia.org/wiki/Goblin_(TV_series)"),
            texts("(see https://en.wikipedia.org/wiki/Goblin_(TV_series))"))
        assertEquals(listOf("me@mail.com"), texts("mail me@mail.com!"))
        assertEquals(listOf("https://a.com", "b.org"), texts("https://a.com and b.org"))
        assertEquals(listOf("https://youtu.be/xyz"), texts("도깨비 OST https://youtu.be/xyz 💖"))
    }

    @Test fun notLinks() {
        assertEquals(emptyList<String>(), texts("Hello(world) e.g. 3.5 kg... file.txt version1.2"))
    }

    @Test fun targets() {
        assertEquals("https://www.netflix.com", Links.find("www.netflix.com")[0].target)
        assertEquals("mailto:me@mail.com", Links.find("me@mail.com")[0].target)
        assertEquals("http://x.com", Links.find("http://x.com")[0].target)
    }

    @Test fun at() {
        val t = "go to www.a.com now"
        assertEquals("www.a.com", Links.at(t, 8)?.text)
        assertEquals("www.a.com", Links.at(t, 15)?.text) // right after the link
        assertNull(Links.at(t, 2))
    }
}
