package com.example

enum class FontStyle(val displayName: String) {
    NORMAL("Normal"),
    BOLD("𝐁𝐨𝐥𝐝"),
    ITALIC("𝐼𝑡𝑎𝑙𝑖𝑐"),
    BOLD_ITALIC("𝑩𝒐𝒍𝒅 𝑰𝒕𝒂𝒍𝒊𝒄"),
    SCRIPT("𝒮𝒸𝓇𝒾𝓅𝓉"),
    BOLD_SCRIPT("𝓑𝓸𝓵𝓭 𝓢𝓬𝓻𝓲𝓹𝓽"),
    GOTHIC("𝔊𝔬𝔱𝔥𝔦𝔠"),
    BOLD_GOTHIC("𝕭𝖔𝖑𝖉 𝕲𝖔𝖙𝖍"),
    DOUBLE_STRUCK("𝔻𝕠𝕦𝕓𝕝𝕖"),
    MONOSPACE("𝙼𝚘𝚗𝚘𝚜𝚙𝚊𝚌𝚎"),
    SANS_BOLD("𝗦𝗮𝗻𝘀 𝗕𝗼𝗹𝗱"),
    SANS_ITALIC("𝘚𝘢𝘯𝘴 𝘐𝘵𝘢𝘭"),
    SANS_BOLD_ITALIC("𝙎𝙖𝙣𝙨 𝘽-𝙄"),
    CIRCLED("Ⓒⓘⓡⓒⓛⓔ"),
    BUBBLE("🅑🅤🅑🅑🅛🅔"),
    SQUARED("🅂🅀🅄🄰🅁🄴"),
    DARK_SQUARED("🆂🆀🆄🅰🆁🅴"),
    FULLWIDTH("Ｆｕｌｌｗｉｄｔｈ"),
    SMALL_CAPS("Sᴍᴀʟʟ Cᴀᴘs"),
    SUPERSCRIPT("ˢᵘᵖᵉʳˢᶜʳⁱᵖᵗ"),
    STRIKETHROUGH("S̶t̶r̶i̶k̶e̶"),
    UNDERLINE("U̲n̲d̲e̲r̲l̲i̲n̲e̲"),
    DOUBLE_UNDERLINE("D̳o̳u̳b̳l̳e̳"),
    SLASHED("S̸l̸a̸s̸h̸e̸d̸")
}

object UnicodeFontUtil {

    private val scriptUpperExceptions = mapOf(
        'B' to 0x212C, 'E' to 0x2130, 'F' to 0x2131, 'H' to 0x210B,
        'I' to 0x2110, 'L' to 0x2112, 'M' to 0x2133, 'R' to 0x211B
    )
    private val scriptLowerExceptions = mapOf(
        'e' to 0x212F, 'g' to 0x210A, 'o' to 0x2134
    )
    private val gothicUpperExceptions = mapOf(
        'C' to 0x212D, 'H' to 0x210C, 'I' to 0x2111, 'R' to 0x211C, 'Z' to 0x2128
    )
    private val doubleStruckUpperExceptions = mapOf(
        'C' to 0x2102, 'H' to 0x210D, 'N' to 0x2115, 'P' to 0x2119,
        'Q' to 0x211A, 'R' to 0x211D, 'Z' to 0x2124
    )

    fun convert(text: String, style: FontStyle): String {
        if (style == FontStyle.NORMAL) return text
        return buildString {
            for (ch in text) {
                append(convertChar(ch, style))
            }
        }
    }

    private fun cp(codePoint: Int): String = String(Character.toChars(codePoint))

    private fun convertChar(ch: Char, style: FontStyle): String {
        return when (style) {
            FontStyle.NORMAL -> ch.toString()
            FontStyle.BOLD -> when (ch) {
                in 'A'..'Z' -> cp(0x1D400 + (ch - 'A'))
                in 'a'..'z' -> cp(0x1D41A + (ch - 'a'))
                in '0'..'9' -> cp(0x1D7CE + (ch - '0'))
                else -> ch.toString()
            }
            FontStyle.ITALIC -> when (ch) {
                in 'A'..'Z' -> cp(0x1D434 + (ch - 'A'))
                'h' -> cp(0x210E)
                in 'a'..'z' -> cp(0x1D44E + (ch - 'a'))
                else -> ch.toString()
            }
            FontStyle.BOLD_ITALIC -> when (ch) {
                in 'A'..'Z' -> cp(0x1D468 + (ch - 'A'))
                in 'a'..'z' -> cp(0x1D482 + (ch - 'a'))
                in '0'..'9' -> cp(0x1D7CE + (ch - '0'))
                else -> ch.toString()
            }
            FontStyle.SCRIPT -> when (ch) {
                in 'A'..'Z' -> cp(scriptUpperExceptions[ch] ?: (0x1D49C + (ch - 'A')))
                in 'a'..'z' -> cp(scriptLowerExceptions[ch] ?: (0x1D4B6 + (ch - 'a')))
                else -> ch.toString()
            }
            FontStyle.BOLD_SCRIPT -> when (ch) {
                in 'A'..'Z' -> cp(0x1D4D0 + (ch - 'A'))
                in 'a'..'z' -> cp(0x1D4EA + (ch - 'a'))
                in '0'..'9' -> cp(0x1D7CE + (ch - '0'))
                else -> ch.toString()
            }
            FontStyle.GOTHIC -> when (ch) {
                in 'A'..'Z' -> cp(gothicUpperExceptions[ch] ?: (0x1D504 + (ch - 'A')))
                in 'a'..'z' -> cp(0x1D51E + (ch - 'a'))
                else -> ch.toString()
            }
            FontStyle.BOLD_GOTHIC -> when (ch) {
                in 'A'..'Z' -> cp(0x1D56C + (ch - 'A'))
                in 'a'..'z' -> cp(0x1D586 + (ch - 'a'))
                else -> ch.toString()
            }
            FontStyle.DOUBLE_STRUCK -> when (ch) {
                in 'A'..'Z' -> cp(doubleStruckUpperExceptions[ch] ?: (0x1D538 + (ch - 'A')))
                in 'a'..'z' -> cp(0x1D552 + (ch - 'a'))
                in '0'..'9' -> cp(0x1D7D8 + (ch - '0'))
                else -> ch.toString()
            }
            FontStyle.MONOSPACE -> when (ch) {
                in 'A'..'Z' -> cp(0x1D670 + (ch - 'A'))
                in 'a'..'z' -> cp(0x1D68A + (ch - 'a'))
                in '0'..'9' -> cp(0x1D7F6 + (ch - '0'))
                else -> ch.toString()
            }
            FontStyle.SANS_BOLD -> when (ch) {
                in 'A'..'Z' -> cp(0x1D5D4 + (ch - 'A'))
                in 'a'..'z' -> cp(0x1D5EE + (ch - 'a'))
                in '0'..'9' -> cp(0x1D7EC + (ch - '0'))
                else -> ch.toString()
            }
            FontStyle.SANS_ITALIC -> when (ch) {
                in 'A'..'Z' -> cp(0x1D608 + (ch - 'A'))
                in 'a'..'z' -> cp(0x1D622 + (ch - 'a'))
                else -> ch.toString()
            }
            FontStyle.SANS_BOLD_ITALIC -> when (ch) {
                in 'A'..'Z' -> cp(0x1D63C + (ch - 'A'))
                in 'a'..'z' -> cp(0x1D656 + (ch - 'a'))
                in '0'..'9' -> cp(0x1D7EC + (ch - '0'))
                else -> ch.toString()
            }
            FontStyle.CIRCLED -> when (ch) {
                in 'A'..'Z' -> cp(0x24B6 + (ch - 'A'))
                in 'a'..'z' -> cp(0x24D0 + (ch - 'a'))
                in '1'..'9' -> cp(0x2460 + (ch - '1'))
                '0' -> "⓪"
                else -> ch.toString()
            }
            FontStyle.BUBBLE -> when (ch) {
                in 'A'..'Z' -> cp(0x1F150 + (ch - 'A'))
                in 'a'..'z' -> cp(0x1F150 + (ch - 'a'))
                else -> ch.toString()
            }
            FontStyle.SQUARED -> when (ch) {
                in 'A'..'Z' -> cp(0x1F130 + (ch - 'A'))
                in 'a'..'z' -> cp(0x1F130 + (ch - 'a'))
                else -> ch.toString()
            }
            FontStyle.DARK_SQUARED -> when (ch) {
                in 'A'..'Z' -> cp(0x1F170 + (ch - 'A'))
                in 'a'..'z' -> cp(0x1F170 + (ch - 'a'))
                else -> ch.toString()
            }
            FontStyle.FULLWIDTH -> when (ch) {
                in '!'..'~' -> cp(0xFF01 + (ch - '!'))
                ' ' -> "　"
                else -> ch.toString()
            }
            FontStyle.SMALL_CAPS -> {
                val map = mapOf(
                    'a' to 'ᴀ', 'b' to 'ʙ', 'c' to 'ᴄ', 'd' to 'ᴅ', 'e' to 'ᴇ',
                    'f' to 'ꜰ', 'g' to 'ɢ', 'h' to 'ʜ', 'i' to 'ɪ', 'j' to 'ᴊ',
                    'k' to 'ᴋ', 'l' to 'ʟ', 'm' to 'ᴍ', 'n' to 'ɴ', 'o' to 'ᴏ',
                    'p' to 'ᴘ', 'q' to 'ǫ', 'r' to 'ʀ', 's' to 'ꜱ', 't' to 'ᴛ',
                    'u' to 'ᴜ', 'v' to 'ᴠ', 'w' to 'ᴡ', 'x' to 'x', 'y' to 'ʏ', 'z' to 'ᴢ'
                )
                map[ch.lowercaseChar()]?.toString() ?: ch.toString()
            }
            FontStyle.SUPERSCRIPT -> {
                val map = mapOf(
                    'a' to "ᵃ", 'b' to "ᵇ", 'c' to "ᶜ", 'd' to "ᵈ", 'e' to "ᵉ",
                    'f' to "ᶠ", 'g' to "ᵍ", 'h' to "ʰ", 'i' to "ⁱ", 'j' to "ʲ",
                    'k' to "ᵏ", 'l' to "ˡ", 'm' to "ᵐ", 'n' to "ⁿ", 'o' to "ᵒ",
                    'p' to "ᵖ", 'q' to "ᵠ", 'r' to "ʳ", 's' to "ˢ", 't' to "ᵗ",
                    'u' to "ᵘ", 'v' to "ᵛ", 'w' to "ʷ", 'x' to "ˣ", 'y' to "ʸ", 'z' to "ᶻ",
                    '0' to "⁰", '1' to "¹", '2' to "²", '3' to "³", '4' to "⁴",
                    '5' to "⁵", '6' to "⁶", '7' to "⁷", '8' to "⁸", '9' to "⁹"
                )
                map[ch.lowercaseChar()] ?: ch.toString()
            }
            FontStyle.STRIKETHROUGH -> if (ch == ' ') " " else "$ch\u0336"
            FontStyle.UNDERLINE -> if (ch == ' ') " " else "$ch\u0332"
            FontStyle.DOUBLE_UNDERLINE -> if (ch == ' ') " " else "$ch\u0333"
            FontStyle.SLASHED -> if (ch == ' ') " " else "$ch\u0338"
        }
    }
}
