package com.example.japancompanion

import java.time.LocalDate

data class JapaneseWord(val kanji: String, val kana: String, val romaji: String, val meaning: String)

object WordOfDay {
    private val words = listOf(
        JapaneseWord("水", "みず", "mizu", "water"),
        JapaneseWord("本", "ほん", "hon", "book"),
        JapaneseWord("猫", "ねこ", "neko", "cat"),
        JapaneseWord("犬", "いぬ", "inu", "dog"),
        JapaneseWord("山", "やま", "yama", "mountain"),
        JapaneseWord("川", "かわ", "kawa", "river"),
        JapaneseWord("友達", "ともだち", "tomodachi", "friend"),
        JapaneseWord("時間", "じかん", "jikan", "time"),
        JapaneseWord("食べる", "たべる", "taberu", "to eat"),
        JapaneseWord("見る", "みる", "miru", "to see; to watch"),
        JapaneseWord("行く", "いく", "iku", "to go"),
        JapaneseWord("今日", "きょう", "kyou", "today"),
        JapaneseWord("明日", "あした", "ashita", "tomorrow"),
        JapaneseWord("勉強", "べんきょう", "benkyou", "study")
    )

    fun forToday(): JapaneseWord {
        val day = LocalDate.now().toEpochDay().toInt()
        return words[Math.floorMod(day, words.size)]
    }
}
