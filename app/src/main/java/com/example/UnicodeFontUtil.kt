package com.example

enum class FontStyle(val displayName: String) {
    NORMAL("Normal"),
    BOLD("𝐁𝐨𝐥𝐝"),
    ITALIC("𝐼𝑡𝑎𝑙𝑖𝑐"),
    GOTHIC("𝔊𝔬𝔱𝔥𝔦𝔠"),
    CIRCLED("Ⓒⓘⓡⓒⓛⓔ"),
    BUBBLE("🅑🅤🅑🅑🅛🅔"),
    FULLWIDTH("Ｆｕｌｌｗｉｄｔｈ"),
    SMALL_CAPS("Sᴍᴀʟʟ Cᴀᴘs"),
    SUPERSCRIPT("ₛᵤₚₑᵣ"),
    STRIKETHROUGH("S̶t̶r̶i̶k̶e̶")
}

object UnicodeFontUtil {
    fun convert(text: String, style: FontStyle): String {
        if (style == FontStyle.NORMAL) return text
        return buildString {
            for (ch in text) {
                append(convertChar(ch, style))
            }
        }
    }

    private fun convertChar(ch: Char, style: FontStyle): String {
        val code = ch.code
        return when (style) {
            FontStyle.BOLD -> {
                when (ch) {
                    in 'A'..'Z' -> String(Character.toChars(0x1D400 + (ch - 'A')))
                    in 'a'..'z' -> String(Character.toChars(0x1D41A + (ch - 'a')))
                    in '0'..'9' -> String(Character.toChars(0x1D7CE + (ch - '0')))
                    else -> ch.toString()
                }
            }
            FontStyle.ITALIC -> {
                when (ch) {
                    in 'A'..'Z' -> String(Character.toChars(0x1D434 + (ch - 'A')))
                    in 'a'..'z' -> String(Character.toChars(0x1D44E + (ch - 'a')))
                    else -> ch.toString()
                }
            }
            FontStyle.GOTHIC -> {
                when (ch) {
                    in 'A'..'Z' -> {
                        val offsets = intArrayOf(
                            0x1D504, 0x1D505, 0x212D, 0x1D507, 0x1D508, 0x1D509, 0x1D50A,
                            0x210C, 0x2111, 0x1D50D, 0x1D50E, 0x1D50F, 0x1D510, 0x1D511,
                            0x1D512, 0x1D513, 0x1D514, 0x211C, 0x1D516, 0x1D517, 0x1D518,
                            0x1D519, 0x1D51A, 0x1D51B, 0x1D51C, 0x2128
                        )
                        String(Character.toChars(offsets[ch - 'A']))
                    }
                    in 'a'..'z' -> String(Character.toChars(0x1D51E + (ch - 'a')))
                    else -> ch.toString()
                }
            }
            FontStyle.CIRCLED -> {
                when (ch) {
                    in 'A'..'Z' -> String(Character.toChars(0x24B6 + (ch - 'A')))
                    in 'a'..'z' -> String(Character.toChars(0x24D0 + (ch - 'a')))
                    in '1'..'9' -> String(Character.toChars(0x2460 + (ch - '1')))
                    '0' -> "⓪"
                    else -> ch.toString()
                }
            }
            FontStyle.BUBBLE -> {
                when (ch) {
                    in 'A'..'Z' -> String(Character.toChars(0x1F150 + (ch - 'A')))
                    in 'a'..'z' -> String(Character.toChars(0x1F150 + (ch - 'a')))
                    else -> ch.toString()
                }
            }
            FontStyle.FULLWIDTH -> {
                when (ch) {
                    in '!'..'~' -> String(Character.toChars(0xFF01 + (ch - '!')))
                    ' ' -> "　"
                    else -> ch.toString()
                }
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
                    'p' to "ᵖ", 'q' to "𐤵", 'r' to "ʳ", 's' to "ˢ", 't' to "ᵗ",
                    'u' to "ᵘ", 'v' to "ᵛ", 'w' to "ʷ", 'x' to "ˣ", 'y' to "ʸ", 'z' to "ᶻ",
                    '0' to "⁰", '1' to "¹", '2' to "²", '3' to "³", '4' to "⁴",
                    '5' to "⁵", '6' to "⁶", '7' to "⁷", '8' to "⁸", '9' to "⁹"
                )
                map[ch.lowercaseChar()] ?: ch.toString()
            }
            FontStyle.STRIKETHROUGH -> {
                "$ch\u0336"
            }
            else -> ch.toString()
        }
    }
}
