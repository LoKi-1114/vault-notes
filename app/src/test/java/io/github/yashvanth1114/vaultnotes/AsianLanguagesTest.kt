package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.Search
import io.github.yashvanth1114.vaultnotes.data.SortOrder
import io.github.yashvanth1114.vaultnotes.data.matches
import io.github.yashvanth1114.vaultnotes.data.sortedFor
import io.github.yashvanth1114.vaultnotes.share.TextImport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsianLanguagesTest {
    private fun hit(body: String, q: String) = Note(blocks = listOf(Block.Text(body))).matches(q)

    private val kdramas = "K-dramas watched ✅\n1. 사랑의 불시착 (Crash Landing on You)\n2. 이상한 변호사 우영우\n3. 도깨비(Goblin) 💖"

    @Test fun korean() {
        assertTrue(hit(kdramas, "사랑의 불시착"))
        assertTrue(hit(kdramas, "불시착"))
        assertTrue(hit(kdramas, "우영우"))
        assertTrue(hit(kdramas, "도깨비 goblin"))          // brackets again
        assertTrue(hit(kdramas, "사랑의불시착"))            // without the space
        assertTrue(hit(kdramas, "불시"))                   // part of a word
        assertTrue(hit(kdramas, "불싳"))                   // still typing: 불시착 half composed
        assertTrue(hit(kdramas, "불시ㅊ"))                 // keyboard shows a lone consonant while typing
        assertTrue(hit(kdramas, "ㅇㅇㅇ"))                 // 초성 search: 우영우
        assertTrue(hit(kdramas, "ㄷㄲㅂ"))                 // 도깨비
        assertFalse(hit(kdramas, "ㄱㄴㄷ"))
        assertFalse(hit(kdramas, "사랑해"))
        assertFalse(hit(kdramas, "변호인"))                // one syllable off is a different word: no typo guessing
    }

    @Test fun koreanHighlight() {
        val t = "이상한 변호사 우영우"
        assertEquals(listOf("변호사"), Search.highlights(Search.parse("변호사"), t).map { t.substring(it) })
        assertEquals(listOf("우영우"), Search.highlights(Search.parse("ㅇㅇㅇ"), t).map { t.substring(it) })
        assertEquals(listOf("변호"), Search.highlights(Search.parse("변호"), t).map { t.substring(it) })
    }

    @Test fun japanese() {
        val n = "今日はカワイイ猫を見た。東京タワー（とうきょう）"
        assertTrue(hit(n, "かわいい"))      // hiragana finds katakana
        assertTrue(hit(n, "ｶﾜｲｲ"))         // half-width katakana
        assertTrue(hit(n, "猫"))
        assertTrue(hit(n, "東京 タワー"))
        assertTrue(hit(n, "とうきょう"))
        assertTrue(hit("がっこう", "ガッコウ"))
        assertTrue(hit("ガッコウ", "ｶﾞｯｺｳ"))  // half-width with separate dakuten
        assertFalse(hit(n, "犬"))
    }

    @Test fun chinese() {
        val n = "购物清单：苹果（红色）、牛奶，面包"
        assertTrue(hit(n, "苹果 红色"))
        assertTrue(hit(n, "苹果红色"))
        assertTrue(hit(n, "牛奶"))
        assertFalse(hit(n, "苹奶"))         // no typo guessing between characters
        assertTrue(hit("ＡＢＣ１２３ 测试", "abc123"))  // full-width letters and digits
    }

    @Test fun thai() {
        val n = "รายการซื้อของ: ข้าว (หอมมะลิ), น้ำปลา"
        assertTrue(hit(n, "ข้าว หอมมะลิ"))
        assertTrue(hit(n, "น้ำปลา"))
        assertTrue(hit(n, "ซื้อของ"))
        assertFalse(hit(n, "ซื้อขาย"))
        assertFalse(hit("น้ำ", "นำ"))          // tone mark matters
    }

    @Test fun titleSortUsesAlphabetOfEachLanguage() {
        fun n(t: String, id: Long) = Note(id = id, title = t, updated = id)
        val sorted = listOf(n("다", 1), n("가", 2), n("나", 3)).sortedFor(SortOrder.TITLE).map { it.title }
        assertEquals(listOf("가", "나", "다"), sorted)
        assertEquals(listOf("apple", "Banana", "cherry"),
            listOf(n("cherry", 1), n("Banana", 2), n("apple", 3)).sortedFor(SortOrder.TITLE).map { it.title })
    }

    @Test fun importsOldEncodings() {
        val ko = "드라마 목록\n사랑의 불시착 봤어요. 정말 재미있어요!"
        assertEquals(ko, TextImport.decode(ko.toByteArray(charset("x-windows-949"))))
        val zh = "我的购物清单\n今天去超市买了牛奶和面包，还有很多水果。"
        assertEquals(zh, TextImport.decode(zh.toByteArray(charset("GB18030"))))
        val tw = "我的購物清單\n今天去超市買了牛奶和麵包，還有很多水果。"
        assertEquals(tw, TextImport.decode(tw.toByteArray(charset("Big5"))))
        val ja = "買い物リスト\n今日はスーパーで牛乳とパンを買いました。"
        assertEquals(ja, TextImport.decode(ja.toByteArray(charset("windows-31j"))))
        val th = "รายการซื้อของ\nข้าวหอมมะลิ น้ำปลา และไข่ไก่"
        assertEquals(th, TextImport.decode(th.toByteArray(charset("x-windows-874"))))
        val en = "Café – 5€ naïve"
        assertEquals(en, TextImport.decode(en.toByteArray(charset("windows-1252"))))
    }
}

class ShortChineseTest {
    private fun lenientThai(b: ByteArray): String = charset("x-windows-874").newDecoder()
        .onMalformedInput(java.nio.charset.CodingErrorAction.REPLACE)
        .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPLACE)
        .decode(java.nio.ByteBuffer.wrap(b)).toString().replace('�', 'ก')

    /** Seen on the emulator: Android's Thai decoder accepts bytes the PC's rejects, so Thai must lose on score. */
    @Test fun chineseBeatsLenientThai() {
        for (zh in listOf("我的笔记\n今天去超市买了牛奶和面包。\n", "购物清单\n苹果、牛奶\n", "中文笔记")) {
            for (cs in listOf("GBK", "GB18030")) {
                val bytes = zh.toByteArray(charset(cs))
                val good = TextImport.plausibility(zh)
                val thai = TextImport.plausibility(lenientThai(bytes))
                assertTrue("$zh as $cs: $good vs thai $thai", good > thai)
            }
        }
        val ko = "드라마 목록\n사랑의 불시착"
        assertTrue(TextImport.plausibility(ko) > TextImport.plausibility(lenientThai(ko.toByteArray(charset("x-windows-949")))))
    }

    @Test fun shortGbk() {
        val zh = "我的笔记\n今天去超市买了牛奶和面包。\n"
        assertEquals(zh, TextImport.decode(zh.toByteArray(charset("GBK"))))
    }
}
