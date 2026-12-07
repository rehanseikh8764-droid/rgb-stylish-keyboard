package com.example

import kotlin.math.abs
import kotlin.math.atan2

data class EmojiCategory(
    val id: String,
    val icon: String,
    val title: String,
    val emojis: List<String>
)

data class SymbolCategory(
    val title: String,
    val symbols: List<String>
)

data class TextDesignPreset(
    val label: String,
    val insertText: String
)

data class GlidePointSample(
    val letter: Char,
    val x: Float,
    val y: Float,
    val timeMs: Long
)

object KeyboardDataBank {

    val emojiCategories: List<EmojiCategory> = listOf(
        EmojiCategory(
            id = "recent",
            icon = "🕒",
            title = "Recent",
            emojis = emptyList()
        ),
        EmojiCategory(
            id = "smileys",
            icon = "😀",
            title = "Smileys & Emotion",
            emojis = listOf(
                "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂",
                "🙂", "🙃", "🫠", "😉", "😊", "😇", "🥰", "😍",
                "🤩", "😘", "😗", "😚", "😙", "🥲", "😋", "😛",
                "😜", "🤪", "😝", "🤑", "🤗", "🤭", "🫢", "🫣",
                "🤫", "🤔", "🫡", "🤐", "🤨", "😐", "😑", "😶",
                "😏", "😒", "🙄", "😬", "😌", "😔", "😪", "🤤",
                "😴", "😷", "🤒", "🤕", "🤢", "🤮", "🤧", "🥵",
                "🥶", "🥴", "😵", "🤯", "🤠", "🥳", "🥸", "😎",
                "🤓", "🧐", "😕", "😟", "🙁", "😮", "😯", "😲",
                "😳", "🥺", "🥹", "😦", "😧", "😨", "😰", "😥",
                "😢", "😭", "😱", "😖", "😣", "😞", "😓", "😩",
                "😫", "🥱", "😤", "😡", "😠", "🤬", "😈", "👿"
            )
        ),
        EmojiCategory(
            id = "gestures",
            icon = "👋",
            title = "People & Gestures",
            emojis = listOf(
                "👋", "🤚", "🖐️", "✋", "🖖", "👌", "🤌", "🤏",
                "✌️", "🤞", "🫰", "🤟", "🤘", "🤙", "👈", "👉",
                "👆", "👇", "☝️", "👍", "👎", "✊", "👊", "🤛",
                "🤜", "👏", "🙌", "🫶", "👐", "🤲", "🤝", "🙏",
                "💪", "🦾", "✍️", "🤳", "💅", "👀", "👁️", "🧠",
                "👑", "🎩", "🕶️", "💃", "🕺", "🧘", "🏃", "🚶"
            )
        ),
        EmojiCategory(
            id = "animals",
            icon = "🐶",
            title = "Animals & Nature",
            emojis = listOf(
                "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼",
                "🐨", "🐯", "🦁", "🐮", "🐷", "🐸", "🐵", "🙈",
                "🙉", "🙊", "🐔", "🐧", "🐦", "🦅", "🦉", "🦇",
                "🐺", "🐴", "🦄", "🐝", "🦋", "🐞", "🐢", "🐍",
                "🦖", "🐳", "🐬", "🐟", "🦈", "🐘", "🦒", "🦚",
                "🌸", "🌹", "🌺", "🌻", "🌼", "🌷", "🌱", "🌲",
                "🌴", "🌵", "🍀", "🍁", "🍂", "🌈", "☀️", "🌙",
                "⭐", "🌟", "⚡", "🔥", "💧", "🌊", "❄️", "☄️"
            )
        ),
        EmojiCategory(
            id = "food",
            icon = "🍕",
            title = "Food & Drink",
            emojis = listOf(
                "🍎", "🥭", "🍌", "🍉", "🍇", "🍓", "🍒", "🍑",
                "🍍", "🥥", "🥝", "🍅", "🥑", "🌶️", "🌽", "🥕",
                "🍞", "🥐", "🧀", "🥚", "🍳", "🍔", "🍟", "🍕",
                "🌭", "🥪", "🌮", "🌯", "🍜", "🍝", "🍛", "🍲",
                "🍣", "🍤", "🍦", "🍩", "🍪", "🎂", "🍰", "🧁",
                "🍫", "🍬", "🍭", "🍯", "🥛", "☕", "🍵", "🧃",
                "🥤", "🧋", "🍺", "🍻", "🥂", "🍷", "🥃", "🧊"
            )
        ),
        EmojiCategory(
            id = "travel",
            icon = "✈️",
            title = "Travel & Places",
            emojis = listOf(
                "🚗", "🚕", "🚙", "🚌", "🚎", "🏎️", "🚓", "🚑",
                "🚒", "🚐", "🚚", "🚜", "🏍️", "🛵", "🚲", "🛴",
                "🚂", "🚆", "🚇", "✈️", "🛫", "🚀", "🛸", "🚁",
                "⛵", "🚤", "🛳️", "🏠", "🏡", "🏢", "🏥", "🏦",
                "🏨", "🏫", "🏛️", "🕌", "🛕", "⛪", "🗼", "🗽",
                "⛰️", "🏔️", "🏖️", "🏝️", "🏜️", "🌅", "🌄", "🌃",
                "🏙️", "🌉", "🎆", "🎇", "🗺️", "🧭", "⛺", "🎡"
            )
        ),
        EmojiCategory(
            id = "activities",
            icon = "⚽",
            title = "Activities & Sports",
            emojis = listOf(
                "⚽", "🏀", "🏈", "⚾", "🎾", "🏐", "🏉", "🎱",
                "🏏", "🏑", "🏓", "🏸", "🥊", "🥋", "⛳", "🎯",
                "🎮", "🕹️", "🎲", "♟️", "🧩", "🎭", "🎨", "🎬",
                "🎤", "🎧", "🎼", "🎹", "🥁", "🎸", "🎺", "🎻",
                "🏆", "🥇", "🥈", "🥉", "🏅", "🎖️", "🎉", "🎊",
                "🎈", "🎁", "🎀", "🧨", "✨", "🎃", "🎄", "🎆"
            )
        ),
        EmojiCategory(
            id = "objects",
            icon = "💡",
            title = "Objects & Tech",
            emojis = listOf(
                "📱", "📲", "💻", "⌨️", "🖥️", "🖨️", "🖱️", "💾",
                "📷", "📸", "📹", "🎥", "📺", "📻", "⏰", "⌚",
                "🔋", "🔌", "💡", "🔦", "🕯️", "💸", "💵", "💰",
                "💳", "💎", "⚖️", "🔧", "🔨", "⚙️", "🧲", "🔒",
                "🔓", "🔑", "🗝️", "✂️", "📌", "📍", "📎", "✏️",
                "✒️", "🖊️", "📝", "📖", "📚", "✉️", "📩", "📦"
            )
        ),
        EmojiCategory(
            id = "symbols",
            icon = "❤️",
            title = "Hearts & Symbols",
            emojis = listOf(
                "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍",
                "🤎", "💔", "❣️", "💕", "💞", "💓", "💗", "💖",
                "💘", "💝", "💯", "💢", "💥", "💫", "💦", "💨",
                "💬", "💭", "💤", "✅", "❌", "⭕", "❗", "❓",
                "‼️", "⁉️", "⚠️", "🚫", "♻️", "🔱", "⚜️", "🔰",
                "♾️", "🎵", "🎶", "➕", "➖", "✖️", "➗", "💲"
            )
        ),
        EmojiCategory(
            id = "flags",
            icon = "🇮🇳",
            title = "Flags",
            emojis = listOf(
                "🇮🇳", "🇺🇸", "🇬🇧", "🇦🇪", "🇸🇦", "🇨🇦", "🇦🇺", "🇩🇪",
                "🇫🇷", "🇯🇵", "🇰🇷", "🇸🇬", "🇧🇩", "🇳🇵", "🇱🇰", "🇧🇷",
                "🇮🇹", "🇪🇸", "🇷🇺", "🇨🇭", "🇹🇷", "🇮🇩", "🇲🇾", "🇹🇭",
                "🏁", "🚩", "🎌", "🏴", "🏳️", "🏳️‍🌈"
            )
        )
    )

    // 3-page Symbol Keyboard rows (includes ₹ right on Page 1 + all useful & rare symbols!)
    val symbolPage1Row1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    val symbolPage1Row2 = listOf("@", "#", "₹", "_", "&", "-", "+", "(", ")", "/")
    val symbolPage1Row3 = listOf("*", "\"", "'", ":", ";", "!", "?", "~")

    val symbolPage2Row1 = listOf("₹", "$", "€", "£", "¥", "¢", "₽", "₩", "₿", "฿")
    val symbolPage2Row2 = listOf("%", "^", "°", "=", "{", "}", "[", "]", "\\", "|")
    val symbolPage2Row3 = listOf("<", ">", "×", "÷", "±", "≈", "≠", "∞")

    val symbolPage3Row1 = listOf("©", "®", "™", "§", "¶", "†", "‡", "№", "‰", "•")
    val symbolPage3Row2 = listOf("★", "☆", "♥", "♦", "♣", "♠", "♪", "♫", "✓", "✔")
    val symbolPage3Row3 = listOf("←", "→", "↑", "↓", "√", "π", "Ω", "⚡")

    // Comprehensive categorized "All Symbols" drawer (useful + rare / decorative symbols)
    val allSymbolCategories: List<SymbolCategory> = listOf(
        SymbolCategory(
            "Currency",
            listOf("₹", "$", "€", "£", "¥", "¢", "₽", "₩", "₿", "฿", "₺", "₴", "₦", "₫", "₪", "₱", "₡", "₲", "₵", "₸", "¤")
        ),
        SymbolCategory(
            "Math & Logic",
            listOf("+", "-", "×", "÷", "=", "≠", "≈", "≡", "<", ">", "≤", "≥", "±", "∓", "%", "‰", "‱", "∞", "√", "∛", "∜", "∑", "∏", "∫", "∬", "∂", "∆", "∇", "∈", "∉", "∅", "∩", "∪", "⊂", "⊃", "∀", "∃", "∴", "∵", "∝", "∠", "°", "′", "″")
        ),
        SymbolCategory(
            "Punctuation & Brackets",
            listOf("@", "#", "&", "*", "_", "~", "`", "|", "\\", "/", "^", "!", "?", "¡", "¿", ":", ";", "\"", "'", "“", "”", "‘", "’", "«", "»", "(", ")", "[", "]", "{", "}", "⟨", "⟩", "『", "』", "【", "】", "《", "》", "…", "—", "–", "·", "•", "◦", "‣", "※")
        ),
        SymbolCategory(
            "Arrows & Directions",
            listOf("←", "→", "↑", "↓", "↔", "↕", "↖", "↗", "↘", "↙", "⇐", "⇒", "⇑", "⇓", "⇔", "➔", "➜", "➝", "➞", "➤", "➥", "➦", "↺", "↻", "⇄", "⇅", "⇆")
        ),
        SymbolCategory(
            "Stars, Shapes & Cards",
            listOf("★", "☆", "✦", "✧", "✩", "✪", "✫", "✬", "✭", "✮", "✯", "✰", "♥", "♡", "❤", "❥", "♦", "♢", "♣", "♧", "♠", "♤", "●", "○", "◉", "◎", "◆", "◇", "■", "□", "▪", "▫", "▲", "△", "▼", "▽", "◀", "▶")
        ),
        SymbolCategory(
            "Legal, Marks & Music",
            listOf("©", "®", "™", "℠", "℗", "§", "¶", "†", "‡", "№", "✓", "✔", "✕", "✖", "✗", "✘", "♪", "♫", "♬", "♭", "♮", "♯", "☀", "☁", "☂", "☃", "☄", "⚡", "❄", "✿", "❀", "❁", "☮", "☯", "☪", "ॐ", "✝")
        ),
        SymbolCategory(
            "Fractions & Powers",
            listOf("½", "⅓", "⅔", "¼", "¾", "⅕", "⅖", "⅗", "⅘", "⅙", "⅚", "⅛", "⅜", "⅝", "⅞", "⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹", "⁺", "⁻", "₀", "₁", "₂", "₃", "₄", "₅", "₆", "₇", "₈", "₉")
        ),
        SymbolCategory(
            "Greek & Technical",
            listOf("α", "β", "γ", "δ", "ε", "ζ", "η", "θ", "ι", "κ", "λ", "μ", "ν", "ξ", "π", "ρ", "σ", "τ", "υ", "φ", "χ", "ψ", "ω", "Γ", "Δ", "Θ", "Λ", "Ξ", "Π", "Σ", "Φ", "Ψ", "Ω", "µ", "⌘", "⌥", "⇧", "⏎", "⌫")
        )
    )

    // Inbuilt Stylish Text Designs, Wrappers & Decorative Presets
    val textDesignPresets: List<TextDesignPreset> = listOf(
        TextDesignPreset("꧁༺ 𝓢𝓽𝔂𝓵𝓮 ༻꧂", "꧁༺  ༻꧂"),
        TextDesignPreset("★彡 𝓝𝓪𝓶𝓮 彡★", "★彡  彡★"),
        TextDesignPreset("『 𝓣𝓮𝔁𝓽 』", "『  』"),
        TextDesignPreset("【 𝓑𝓸𝓵𝓭 】", "【  】"),
        TextDesignPreset("✿ 𝓒𝓾𝓽𝓮 ✿", "✿  ✿"),
        TextDesignPreset("⚡ 𝓟𝓻𝓸 ⚡", "⚡  ⚡"),
        TextDesignPreset("♛ 𝓚𝓲𝓷𝓰 ♛", "♛  ♛"),
        TextDesignPreset("❖ 𝓥𝓘𝓟 ❖", "❖  ❖"),
        TextDesignPreset("•°¯`•• 𝓦𝓪𝓿𝓮 ••´¯°•", "•°¯`••  ••´¯°•"),
        TextDesignPreset("꧁༒☬ 𝓟𝓻𝓸 ☬༒꧂", "꧁༒☬  ☬༒꧂"),
        TextDesignPreset("❤️✨ 𝓛𝓸𝓿𝓮 ✨❤️", "❤️✨  ✨❤️"),
        TextDesignPreset("━━╬٨ـﮩﮩ❤٨ـﮩﮩـ╬━━", "━━╬٨ـﮩﮩ❤٨ـﮩﮩـ╬━━"),
        TextDesignPreset("( ͡° ͜ʖ ͡°)", "( ͡° ͜ʖ ͡°)"),
        TextDesignPreset("¯\\_(ツ)_/¯", "¯\\_(ツ)_/¯"),
        TextDesignPreset("(づ｡◕‿‿◕｡)づ", "(づ｡◕‿‿◕｡)づ"),
        TextDesignPreset("▄︻デ══━一", "▄︻デ══━一")
    )

    /**
     * Extracts clean pivot / corner letters from a list of glide samples.
     * Start and end letters are ALWAYS preserved strictly as touched/released by the user.
     * Intermediate pass-through letters (e.g. s, d, g, r, y, h, v when swiping A -> F -> T -> A -> B)
     * are filtered out unless the finger dwelled or changed direction there.
     */
    fun extractGlidePivots(samples: List<GlidePointSample>): Pair<String, String> {
        if (samples.isEmpty()) return "" to ""
        if (samples.size == 1) {
            val ch = samples[0].letter.lowercaseChar().toString()
            return ch to ch
        }

        val collapsedFull = StringBuilder()
        for (s in samples) {
            val ch = s.letter.lowercaseChar()
            if (collapsedFull.isEmpty() || collapsedFull.last() != ch) {
                collapsedFull.append(ch)
            }
        }

        val pivots = StringBuilder()
        pivots.append(samples.first().letter.lowercaseChar())

        var lastPivotIdx = 0
        for (i in 1 until samples.lastIndex) {
            val prev = samples[i - 1]
            val cur = samples[i]
            val next = samples[i + 1]

            // Direction angle change detection (sharp turn / reversal)
            val dx1 = cur.x - prev.x
            val dy1 = cur.y - prev.y
            val dx2 = next.x - cur.x
            val dy2 = next.y - cur.y
            val len1 = dx1 * dx1 + dy1 * dy1
            val len2 = dx2 * dx2 + dy2 * dy2

            var isCorner = false
            var angleDiff = 0.0
            if (len1 > 4f && len2 > 4f) {
                val a1 = atan2(dy1.toDouble(), dx1.toDouble())
                val a2 = atan2(dy2.toDouble(), dx2.toDouble())
                angleDiff = abs(a2 - a1)
                if (angleDiff > Math.PI) angleDiff = 2 * Math.PI - angleDiff
                if (angleDiff >= 0.58) { // ~33 degrees or sharper turn
                    isCorner = true
                }
            }

            // Dwell detection: genuine pause on cur (same-letter repeat or slow arrival + non-collinear exit)
            val prevTimeGap = cur.timeMs - prev.timeMs
            val isSameLetterRepeat = prev.letter.lowercaseChar() == cur.letter.lowercaseChar() && prevTimeGap >= 75L
            val isRealPause = angleDiff >= 0.30 && prevTimeGap >= 115L
            val isDwell = (isSameLetterRepeat || isRealPause) &&
                cur.letter.lowercaseChar() != samples[lastPivotIdx].letter.lowercaseChar()

            if (isCorner || isDwell) {
                val ch = cur.letter.lowercaseChar()
                if (pivots.isEmpty() || pivots.last() != ch) {
                    pivots.append(ch)
                    lastPivotIdx = i
                }
            }
        }

        val endChar = samples.last().letter.lowercaseChar()
        if (pivots.isEmpty() || pivots.last() != endChar) {
            pivots.append(endChar)
        }

        return collapsedFull.toString() to pivots.toString()
    }
}
