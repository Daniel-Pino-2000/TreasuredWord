package com.application.bibleapp.utils

import com.application.bibleapp.utils.BookAbbreviations.abbreviate
import org.junit.Assert.assertEquals
import org.junit.Test

/** The arrow pills' short book names at a book's edge (#581), from each version's own names
 *  (helloao's book lists, checked 2026-12-24). Offline: just the names. */
class BookAbbreviationsTest {

    @Test
    fun `English names use the usual short forms`() {
        assertEquals("Gen", abbreviate(1, "Genesis"))
        assertEquals("Mal", abbreviate(39, "Malachi"))
        assertEquals("Matt", abbreviate(40, "Matthew"))
        assertEquals("Rom", abbreviate(45, "Romans"))
        assertEquals("1 Cor", abbreviate(46, "1 Corinthians"))
        assertEquals("1 Thess", abbreviate(52, "1 Thessalonians"))
        assertEquals("Song", abbreviate(22, "Song of Solomon"))
        assertEquals("Rev", abbreviate(66, "Revelation"))
    }

    @Test
    fun `Spanish names (RVG)`() {
        assertEquals("Gén", abbreviate(1, "Génesis"))
        assertEquals("Mal", abbreviate(39, "Malaquías"))
        assertEquals("Mat", abbreviate(40, "Mateo"))
        assertEquals("Rom", abbreviate(45, "Romanos"))
        assertEquals("1 Cor", abbreviate(46, "1 Corintios"))
        assertEquals("1 Tes", abbreviate(52, "1 Tesalonicenses"))
        assertEquals("Juan", abbreviate(43, "Juan"))
        assertEquals("Apo", abbreviate(66, "Apocalipsis"))
    }

    @Test
    fun `German names keep their numbering style (Luther 1912)`() {
        assertEquals("1. Mose", abbreviate(1, "1. Mose"))
        assertEquals("5. Mose", abbreviate(5, "5. Mose"))
        assertEquals("Röm", abbreviate(45, "Römer"))
        assertEquals("1. Kor", abbreviate(46, "1. Korinther"))
        assertEquals("1. Thes", abbreviate(52, "1. Thessalonicher"))
        assertEquals("Mal", abbreviate(39, "Maleachi"))
        assertEquals("Mat", abbreviate(40, "Matthäus"))
        assertEquals("Off", abbreviate(66, "Offenbarung"))
    }

    @Test
    fun `Filipino names drop their Mga and Ang`() {
        assertEquals("Roma", abbreviate(45, "Mga Taga-Roma"))
        assertEquals("1 Cor", abbreviate(46, "1 Mga Taga-Corinto"))
        assertEquals("Huk", abbreviate(7, "Mga Hukom"))
        assertEquals("Man", abbreviate(21, "Ang Mangangaral"))
        assertEquals("1 Hari", abbreviate(11, "1 Mga Hari"))
        assertEquals("Mal", abbreviate(39, "Malakias"))
        assertEquals("Mat", abbreviate(40, "Mateo"))
        assertEquals("Pah", abbreviate(66, "Pahayag"))
    }

    @Test
    fun `numbers written without a space or in Roman numerals`() {
        assertEquals("1 Sam", abbreviate(9, "1Samweli"))
        assertEquals("II Rey", abbreviate(12, "II Reyes"))
        // Not a number: Isaiah.
        assertEquals("Isa", abbreviate(23, "Isaías"))
    }

    @Test
    fun `short Korean and Chinese names stay whole`() {
        assertEquals("로마서", abbreviate(45, "로마서"))
        assertEquals("马太福音", abbreviate(40, "马太福音"))
        assertEquals("Рим", abbreviate(45, "Римлянам"))
    }

    @Test
    fun `Korean and Chinese names too long for the pill use their usual short forms (#661)`() {
        assertEquals("살전", abbreviate(52, "데살로니가전서"))
        assertEquals("계", abbreviate(66, "요한계시록"))
        assertEquals("林前", abbreviate(46, "哥林多前书"))
        assertEquals("帖後", abbreviate(53, "帖撒羅尼迦後書"))
    }

    @Test
    fun `Hindi and other Indic names are cut at a whole character (#691)`() {
        assertEquals("1 थिस्स", abbreviate(52, "1 थिस्सलुनीकियों"))
        assertEquals("1 कुरि", abbreviate(46, "1 कुरिन्थियों"))
        assertEquals("प्रेरितों", abbreviate(44, "प्रेरितों के काम"))
        // Short enough to stay whole.
        assertEquals("1 शमूएल", abbreviate(9, "1 शमूएल"))
        assertEquals("मलाकी", abbreviate(39, "मलाकी"))
        // Marathi, Gujarati, Punjabi, Telugu: "First letter to the ...".
        assertEquals("2 करिंथ", abbreviate(47, "पौलाचे करिंथकरांस दुसरे पत्र"))
        assertEquals("1 યોહા", abbreviate(62, "યોહાનનો પહેલો પત્ર"))
        assertEquals("2 ਪਤਰਸ", abbreviate(61, "ਪਤਰਸ ਦੀ ਦੂਜੀ ਪੱਤ੍ਰੀ"))
        assertEquals("1 కొరిం", abbreviate(46, "కొరింతీయులకు రాసిన మొదటి పత్రిక"))
        // Bengali, and Odia's ordinals: a number for Samuel, but part of Deuteronomy's name.
        assertEquals("1 থিষল", abbreviate(52, "1 থিষলনীকীয়"))
        assertEquals("2 ଶାମୁ", abbreviate(10, "ଦ୍ୱିତୀୟ ଶାମୁୟେଲ"))
        assertEquals("ଦ୍ୱିତୀୟ", abbreviate(5, "ଦ୍ୱିତୀୟ ବିବରଣ"))
    }

    @Test
    fun `Arabic script names skip the words for letter and apostle (#691)`() {
        assertEquals("1 كورن", abbreviate(46, "الرسالة الأولى إلى مؤمني كورنثوس"))
        assertEquals("2 بطرس", abbreviate(61, "رسالة بطرس الثانية"))
        assertEquals("متى", abbreviate(40, "الإنجيل كما دونه متى"))
        assertEquals("تكوين", abbreviate(1, "التكوين"))
        assertEquals("رؤيا", abbreviate(66, "رؤيا يوحنا"))
        // With vowel points (Van Dyck), which stay on their letters.
        assertEquals("رُومِيَةَ", abbreviate(45, "رِسَالَةُ بُولُسَ ٱلرَّسُولِ إِلَى أَهْلِ رُومِيَةَ"))
        // Persian and Urdu.
        assertEquals("1 تسال", abbreviate(52, "اول تسالونیکیان"))
        assertEquals("۱ سموئ", abbreviate(9, "۱-سموئیل"))
    }

    @Test
    fun `Hebrew names keep their number (#691)`() {
        assertEquals("שמואל א", abbreviate(9, "שמואל א"))
        assertEquals("דברי ב", abbreviate(14, "דברי הימים ב"))
        assertEquals("1 ג'ון", abbreviate(62, "1 ג'ון"))
    }

    @Test
    fun `Thai and Lao names are not cut inside a syllable's vowel (#691)`() {
        assertEquals("1 เธสะ", abbreviate(52, "1 เธสะโลนิกา"))
        assertEquals("โรม", abbreviate(45, "หนังสือโรม"))
        assertEquals("กันดาร", abbreviate(4, "กันดารวิถี"))
        assertEquals("มาระ", abbreviate(41, "มาระโก"))
        // Zero-width spaces, which the KJV Thai Bible has even between a letter and its vowel.
        assertEquals("ลูกา", abbreviate(42, "ลู\u200Bกา\u200B"))
        assertEquals("ເຢເຣມີ", abbreviate(24, "ເຢເຣມີຢາ"))
    }

    @Test
    fun `Tamil and Malayalam names (#691)`() {
        assertEquals("1 தெச", abbreviate(52, "1 தெசலோனிக்கேயர்"))
        assertEquals("அப்போ", abbreviate(44, "அப்போஸ்தலருடைய நடபடிகள்"))
        assertEquals("ரோமர்", abbreviate(45, "ரோமர்"))
        assertEquals("1 കൊ", abbreviate(46, "1 കൊരിന്ത്യർ"))
    }

    @Test
    fun `Japanese names keep their number and volume mark (#691)`() {
        assertEquals("1コリ", abbreviate(46, "コリント人への第一の手紙"))
        assertEquals("2テサ", abbreviate(53, "テサロニケ人への手紙第二"))
        assertEquals("サム上", abbreviate(9, "サムエル記上"))
        assertEquals("1列王", abbreviate(11, "列王記第一"))
        assertEquals("ローマ", abbreviate(45, "ローマ人への手紙"))
        assertEquals("マタイ", abbreviate(40, "マタイによる福音書"))
        assertEquals("使徒", abbreviate(44, "使徒の働き"))
        assertEquals("黙示録", abbreviate(66, "ヨハネの黙示録"))
        assertEquals("マラキ書", abbreviate(39, "マラキ書"))
    }

    @Test
    fun `Amharic, Burmese and Tibetan names (#691)`() {
        assertEquals("1 ቆሮን", abbreviate(46, "1ኛ ወደ ቆሮንቶስ ሰዎች"))
        assertEquals("ዮሐንስ", abbreviate(43, "የዮሐንስ ወንጌል"))
        assertEquals("ራእይ", abbreviate(66, "የዮሐንስ ራእይ"))
        assertEquals("2 ဓမ္မ", abbreviate(10, "ဓမ္မရာဇဝင်ဒုတိယစောင်။"))
        assertEquals("1 རྒྱལ", abbreviate(11, "རྒྱལ་རབས་དང་པོ།"))
    }

    @Test
    fun `Lamentations isn't shortened to Jeremiah (#691)`() {
        assertEquals("વિલાપ", abbreviate(25, "યર્મિયાનો વિલાપ"))
        assertEquals("မြည်တ", abbreviate(25, "ယေရမိမြည်တမ်းစကား"))
    }

    @Test
    fun `a mark, conjunct or leading vowel stays with its letter (#691)`() {
        assertEquals(listOf("थि", "स्स", "लु", "नी"), OtherScriptAbbreviations.clusters("थिस्सलुनी"))
        assertEquals(listOf("เธ", "สะ", "โล"), OtherScriptAbbreviations.clusters("เธสะโล"))
        assertEquals(listOf("தெ", "ச", "லோ"), OtherScriptAbbreviations.clusters("தெசலோ"))
        assertEquals(listOf("رُ", "و", "مِ"), OtherScriptAbbreviations.clusters("رُومِ"))
    }

    @Test
    fun `odd spacing and empty names`() {
        assertEquals("1 Cor", abbreviate(46, "  1   Corintios "))
        assertEquals("", abbreviate(45, "   "))
    }
}
