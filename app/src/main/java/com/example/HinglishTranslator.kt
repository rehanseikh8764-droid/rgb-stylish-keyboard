package com.example

/**
 * On-device Hinglish -> Accurate Hindi Devanagari transliterator
 * and Hinglish -> Pure Natural English translator.
 */
object HinglishTranslator {

    data class HindiCandidates(
        val primary: String,
        val alternatives: List<String>
    )

    data class EnglishResult(
        val primaryTranslation: String,
        val suggestions: List<String>
    )

    // Curated exact Hindi spellings for the most common Hinglish words
    private val hindiDict: Map<String, List<String>> = mapOf(
        // Pronouns & particles
        "mai" to listOf("मैं", "मई"),
        "main" to listOf("मैं", "मेन"),
        "me" to listOf("में", "मी"),
        "mein" to listOf("में", "मैं"),
        "hum" to listOf("हम"),
        "ham" to listOf("हम"),
        "tum" to listOf("तुम"),
        "tu" to listOf("तू"),
        "aap" to listOf("आप"),
        "woh" to listOf("वह", "वो"),
        "wo" to listOf("वो", "वह"),
        "yeh" to listOf("यह", "ये"),
        "ye" to listOf("ये", "यह"),
        "kaun" to listOf("कौन"),
        "kon" to listOf("कौन"),
        "kya" to listOf("क्या"),
        "kab" to listOf("कब"),
        "kahan" to listOf("कहाँ"),
        "kaha" to listOf("कहाँ", "कहा"),
        "kaise" to listOf("कैसे"),
        "kaisa" to listOf("कैसा"),
        "kaisi" to listOf("कैसी"),
        "kyun" to listOf("क्यों"),
        "kyu" to listOf("क्यों"),
        "kyunki" to listOf("क्योंकि"),
        "kitna" to listOf("कितना"),
        "kitne" to listOf("कितने"),
        "kitni" to listOf("कितनी"),
        "mera" to listOf("मेरा"),
        "meri" to listOf("मेरी"),
        "mere" to listOf("मेरे"),
        "tera" to listOf("तेरा"),
        "teri" to listOf("तेरी"),
        "tere" to listOf("तेरे"),
        "tumhara" to listOf("तुम्हारा"),
        "tumhari" to listOf("तुम्हारी"),
        "tumhare" to listOf("तुम्हारे"),
        "hamara" to listOf("हमारा"),
        "hamari" to listOf("हमारी"),
        "aapka" to listOf("आपका"),
        "aapki" to listOf("आपकी"),
        "aapke" to listOf("आपके"),
        "apna" to listOf("अपना"),
        "apni" to listOf("अपनी"),
        "apne" to listOf("अपने"),
        "uska" to listOf("उसका"),
        "uski" to listOf("उसकी"),
        "uske" to listOf("उसके"),
        "iska" to listOf("इसका"),
        "iski" to listOf("इसकी"),
        "iske" to listOf("इसके"),
        "mujhe" to listOf("मुझे"),
        "mujhko" to listOf("मुझको"),
        "tujhe" to listOf("तुझे"),
        "tumhe" to listOf("तुम्हें"),
        "hume" to listOf("हमें"),
        "humein" to listOf("हमें"),
        "unhe" to listOf("उन्हें"),
        "inhe" to listOf("इन्हें"),
        "sab" to listOf("सब"),
        "sabhi" to listOf("सभी"),
        "kuch" to listOf("कुछ"),
        "koi" to listOf("कोई"),
        "ka" to listOf("का"),
        "ki" to listOf("की"),
        "ke" to listOf("के"),
        "ko" to listOf("को"),
        "se" to listOf("से"),
        "par" to listOf("पर"),
        "pe" to listOf("पे", "पर"),
        "aur" to listOf("और"),
        "ya" to listOf("या"),
        "bhi" to listOf("भी"),
        "to" to listOf("तो"),
        "toh" to listOf("तो"),
        "hi" to listOf("ही"),
        "nahi" to listOf("नहीं"),
        "nahin" to listOf("नहीं"),
        "na" to listOf("ना", "न"),
        "haan" to listOf("हाँ"),
        "ha" to listOf("हाँ", "हा"),
        "ji" to listOf("जी"),
        "agar" to listOf("अगर"),
        "ager" to listOf("अगर"),
        "lekin" to listOf("लेकिन"),
        "magar" to listOf("मगर"),
        "phir" to listOf("फिर"),
        "fir" to listOf("फिर"),
        "sirf" to listOf("सिर्फ़"),
        "bas" to listOf("बस"),
        "jab" to listOf("जब"),
        "tab" to listOf("तब"),
        "ab" to listOf("अब"),
        "abhi" to listOf("अभी"),
        "yahan" to listOf("यहाँ"),
        "yaha" to listOf("यहाँ"),
        "wahan" to listOf("वहाँ"),
        "waha" to listOf("वहाँ"),
        "idhar" to listOf("इधर"),
        "udhar" to listOf("उधर"),
        "andar" to listOf("अंदर"),
        "bahar" to listOf("बाहर"),
        "upar" to listOf("ऊपर"),
        "neeche" to listOf("नीचे"),
        "niche" to listOf("नीचे"),
        "saath" to listOf("साथ"),
        "sath" to listOf("साथ"),
        "paas" to listOf("पास"),
        "pehle" to listOf("पहले"),
        "pahle" to listOf("पहले"),
        "baad" to listOf("बाद"),
        "bad" to listOf("बाद"),
        "liye" to listOf("लिए"),
        "lie" to listOf("लिए"),

        // Auxiliary & common verbs
        "hai" to listOf("है"),
        "hain" to listOf("हैं"),
        "hu" to listOf("हूँ"),
        "hun" to listOf("हूँ"),
        "hoon" to listOf("हूँ"),
        "ho" to listOf("हो"),
        "tha" to listOf("था"),
        "thi" to listOf("थी"),
        "the" to listOf("थे"),
        "hoga" to listOf("होगा"),
        "hogi" to listOf("होगी"),
        "honge" to listOf("होंगे"),
        "hona" to listOf("होना"),
        "hota" to listOf("होता"),
        "hoti" to listOf("होती"),
        "hote" to listOf("होते"),
        "kar" to listOf("कर"),
        "karo" to listOf("करो"),
        "kro" to listOf("करो"),
        "karna" to listOf("करना"),
        "karke" to listOf("करके"),
        "karta" to listOf("करता"),
        "karti" to listOf("करती"),
        "karte" to listOf("करते"),
        "kiya" to listOf("किया"),
        "raha" to listOf("रहा"),
        "rahi" to listOf("रही"),
        "rahe" to listOf("रहे"),
        "ja" to listOf("जा"),
        "jao" to listOf("जाओ"),
        "jana" to listOf("जाना"),
        "jata" to listOf("जाता"),
        "jati" to listOf("जाती"),
        "jate" to listOf("जाते"),
        "gaya" to listOf("गया"),
        "gayi" to listOf("गयी", "गई"),
        "gaye" to listOf("गए"),
        "aa" to listOf("आ"),
        "aao" to listOf("आओ"),
        "aana" to listOf("आना"),
        "aata" to listOf("आता"),
        "aati" to listOf("आती"),
        "aate" to listOf("आते"),
        "aaya" to listOf("आया"),
        "aayi" to listOf("आयी", "आई"),
        "aaye" to listOf("आए"),
        "de" to listOf("दे"),
        "do" to listOf("दो"),
        "dena" to listOf("देना"),
        "diya" to listOf("दिया"),
        "le" to listOf("ले"),
        "lo" to listOf("लो"),
        "lena" to listOf("लेना"),
        "liya" to listOf("लिया"),
        "bol" to listOf("बोल"),
        "bolo" to listOf("बोलो"),
        "bolna" to listOf("बोलना"),
        "bola" to listOf("बोला"),
        "batao" to listOf("बताओ"),
        "batana" to listOf("बताना"),
        "bataya" to listOf("बताया"),
        "dekh" to listOf("देख"),
        "dekho" to listOf("देखो"),
        "dekhna" to listOf("देखना"),
        "dekha" to listOf("देखा"),
        "sun" to listOf("सुन"),
        "suno" to listOf("सुनो"),
        "sunna" to listOf("सुनना"),
        "likh" to listOf("लिख"),
        "likho" to listOf("लिखो"),
        "likhna" to listOf("लिखना"),
        "samajh" to listOf("समझ"),
        "samjho" to listOf("समझो"),
        "samajhna" to listOf("समझना"),
        "bhej" to listOf("भेज"),
        "bhejo" to listOf("भेजो"),
        "bheja" to listOf("भेजा"),
        "mil" to listOf("मिल"),
        "milo" to listOf("मिलो"),
        "milna" to listOf("मिलना"),
        "milte" to listOf("मिलते"),
        "mila" to listOf("मिला"),
        "kha" to listOf("खा"),
        "khao" to listOf("खाओ"),
        "khana" to listOf("खाना"),
        "khaya" to listOf("खाया"),
        "pi" to listOf("पी"),
        "piyo" to listOf("पियो"),
        "peena" to listOf("पीना"),
        "so" to listOf("सो"),
        "sona" to listOf("सोना"),
        "chahiye" to listOf("चाहिए"),
        "chahta" to listOf("चाहता"),
        "chahti" to listOf("चाहती"),
        "sakta" to listOf("सकता"),
        "sakti" to listOf("सकती"),
        "sakte" to listOf("सकते"),
        "lag" to listOf("लग"),
        "laga" to listOf("लगा"),
        "lagta" to listOf("लगता"),
        "lagti" to listOf("लगती"),
        "lagte" to listOf("लगते"),
        "pata" to listOf("पता"),
        "chalo" to listOf("चलो"),
        "chal" to listOf("चल"),
        "ruko" to listOf("रुको"),
        "baitho" to listOf("बैठो"),
        "utho" to listOf("उठो"),
        "bana" to listOf("बना"),
        "banao" to listOf("बनाओ"),
        "banaya" to listOf("बनाया"),
        "badal" to listOf("बदल"),
        "padho" to listOf("पढ़ो"),
        "padhna" to listOf("पढ़ना"),

        // Common nouns, adjectives & expressions
        "bhai" to listOf("भाई"),
        "bhaiya" to listOf("भैया"),
        "behen" to listOf("बहन"),
        "dost" to listOf("दोस्त"),
        "yaar" to listOf("यार"),
        "naam" to listOf("नाम"),
        "namaste" to listOf("नमस्ते"),
        "namaskar" to listOf("नमस्कार"),
        "shukriya" to listOf("शुक्रिया"),
        "dhanyawad" to listOf("धन्यवाद"),
        "dhanyavaad" to listOf("धन्यवाद"),
        "kripya" to listOf("कृपया"),
        "maaf" to listOf("माफ़"),
        "haal" to listOf("हाल"),
        "hal" to listOf("हाल"),
        "theek" to listOf("ठीक"),
        "thik" to listOf("ठीक"),
        "acha" to listOf("अच्छा"),
        "achha" to listOf("अच्छा"),
        "accha" to listOf("अच्छा"),
        "bahut" to listOf("बहुत"),
        "bohot" to listOf("बहुत"),
        "zyada" to listOf("ज़्यादा"),
        "jyada" to listOf("ज़्यादा"),
        "kam" to listOf("कम", "काम"),
        "kaam" to listOf("काम"),
        "bada" to listOf("बड़ा"),
        "chhota" to listOf("छोटा"),
        "chota" to listOf("छोटा"),
        "naya" to listOf("नया"),
        "purana" to listOf("पुराना"),
        "jaldi" to listOf("जल्दी"),
        "dheere" to listOf("धीरे"),
        "ekdam" to listOf("एकदम"),
        "ekdum" to listOf("एकदम"),
        "bilkul" to listOf("बिल्कुल"),
        "zaroor" to listOf("ज़रूर"),
        "jarur" to listOf("ज़रूर"),
        "humesha" to listOf("हमेशा"),
        "hamesha" to listOf("हमेशा"),
        "kabhi" to listOf("कभी"),
        "sabhi" to listOf("सभी"),
        "sahi" to listOf("सही"),
        "galat" to listOf("ग़लत"),
        "badiya" to listOf("बढ़िया"),
        "badhiya" to listOf("बढ़िया"),
        "mast" to listOf("मस्त"),
        "maza" to listOf("मज़ा"),
        "khush" to listOf("खुश"),
        "dukh" to listOf("दुःख"),
        "pyar" to listOf("प्यार"),
        "pyaar" to listOf("प्यार"),
        "dil" to listOf("दिल"),
        "zindagi" to listOf("ज़िंदगी"),
        "jindagi" to listOf("ज़िंदगी"),
        "duniya" to listOf("दुनिया"),
        "ghar" to listOf("घर"),
        "baat" to listOf("बात"),
        "baatein" to listOf("बातें"),
        "log" to listOf("लोग"),
        "din" to listOf("दिन"),
        "raat" to listOf("रात"),
        "subah" to listOf("सुबह"),
        "shaam" to listOf("शाम"),
        "sham" to listOf("शाम"),
        "aaj" to listOf("आज"),
        "kal" to listOf("कल"),
        "parso" to listOf("परसों"),
        "samay" to listOf("समय"),
        "waqt" to listOf("वक़्त"),
        "paisa" to listOf("पैसा"),
        "paise" to listOf("पैसे"),
        "paani" to listOf("पानी"),
        "pani" to listOf("पानी"),
        "chai" to listOf("चाय"),
        "doodh" to listOf("दूध"),
        "roti" to listOf("रोटी"),
        "bharat" to listOf("भारत"),
        "india" to listOf("इंडिया"),
        "hindi" to listOf("हिंदी"),
        "english" to listOf("इंग्लिश"),
        "hinglish" to listOf("हिंग्लिश"),
        "matlab" to listOf("मतलब"),
        "jaise" to listOf("जैसे"),
        "waise" to listOf("वैसे"),
        "aisa" to listOf("ऐसा"),
        "aise" to listOf("ऐसे"),
        "sabse" to listOf("सबसे"),
        "sir" to listOf("सर"),
        "madam" to listOf("मैडम"),
        "beta" to listOf("बेटा"),
        "beti" to listOf("बेटी"),
        "mummy" to listOf("मम्मी"),
        "papa" to listOf("पापा"),
        "maa" to listOf("माँ"),
        "desh" to listOf("देश"),
        "gaana" to listOf("गाना"),
        "gana" to listOf("गाना"),
        "mausam" to listOf("मौसम"),
        "baarish" to listOf("बारिश"),
        "dhoop" to listOf("धूप"),
        "raasta" to listOf("रास्ता"),
        "shehar" to listOf("शहर"),
        "gaon" to listOf("गाँव"),
        "ek" to listOf("एक"),
        "teen" to listOf("तीन"),
        "char" to listOf("चार"),
        "paanch" to listOf("पाँच"),
        "chhe" to listOf("छह"),
        "saat" to listOf("सात"),
        "aath" to listOf("आठ"),
        "nau" to listOf("नौ"),
        "das" to listOf("दस"),
        "sau" to listOf("सौ"),
        "hazaar" to listOf("हज़ार"),

        // Tech & everyday borrowed Hindi words
        "app" to listOf("ऐप"),
        "update" to listOf("अपडेट"),
        "keyboard" to listOf("कीबोर्ड"),
        "setting" to listOf("सेटिंग"),
        "settings" to listOf("सेटिंग्स"),
        "video" to listOf("वीडियो"),
        "photo" to listOf("फ़ोटो"),
        "message" to listOf("मेसेज"),
        "phone" to listOf("फ़ोन"),
        "mobile" to listOf("मोबाइल"),
        "internet" to listOf("इंटरनेट"),
        "color" to listOf("कलर"),
        "colour" to listOf("कलर"),
        "typing" to listOf("टाइपिंग"),
        "type" to listOf("टाइप"),
        "letter" to listOf("लेटर"),
        "number" to listOf("नंबर"),
        "screen" to listOf("स्क्रीन"),
        "recording" to listOf("रिकॉर्डिंग"),
        "screenshot" to listOf("स्क्रीनशॉट"),
        "time" to listOf("टाइम"),
        "please" to listOf("प्लीज़"),
        "sorry" to listOf("सॉरी"),
        "thank" to listOf("थैंक"),
        "thanks" to listOf("थैंक्स"),
        "hello" to listOf("हेलो"),
        "bye" to listOf("बाय"),
        "okay" to listOf("ओके"),
        "ok" to listOf("ओके")
    )

    // Complete high-frequency Hinglish phrases -> Pure natural English
    private val phraseToEnglish: LinkedHashMap<String, String> = linkedMapOf(
        "kya haal hai" to "How are you?",
        "kya hal hai" to "How are you?",
        "kaise ho" to "How are you?",
        "tum kaise ho" to "How are you?",
        "aap kaise hain" to "How are you?",
        "aap kaise hai" to "How are you?",
        "main theek hu" to "I am fine",
        "main thik hu" to "I am fine",
        "mai theek hu" to "I am fine",
        "main theek hoon" to "I am fine",
        "sab theek hai" to "Everything is fine",
        "sab thik hai" to "Everything is fine",
        "sab badiya hai" to "Everything is great",
        "kya kar rahe ho" to "What are you doing?",
        "kya kar raha hai" to "What are you doing?",
        "kya kr rahe ho" to "What are you doing?",
        "aap kya kar rahe hain" to "What are you doing?",
        "kahan ja rahe ho" to "Where are you going?",
        "kaha ja rahe ho" to "Where are you going?",
        "ghar ja raha hu" to "I am going home",
        "ghar ja raha hoon" to "I am going home",
        "ghar par hu" to "I am at home",
        "kaam kar raha hu" to "I am working",
        "khana kha liya" to "Have you eaten food?",
        "khana khaya" to "Did you eat?",
        "mujhe nahi pata" to "I don't know",
        "pata nahi" to "I don't know",
        "koi baat nahi" to "No problem",
        "koi bat nahi" to "No problem",
        "chinta mat karo" to "Don't worry",
        "tension mat lo" to "Don't take tension",
        "samajh gaya" to "I understood",
        "samajh aa gaya" to "I understood",
        "samajh nahi aaya" to "I didn't understand",
        "mujhe batao" to "Tell me",
        "jaldi aao" to "Come quickly",
        "jaldi karo" to "Hurry up",
        "jaldi bhejo" to "Send quickly",
        "bahut acha hai" to "It is very good",
        "bahut achha hai" to "It is very good",
        "bahut badiya" to "Very nice",
        "bahut mast hai" to "It is awesome",
        "aapka naam kya hai" to "What is your name?",
        "tumhara naam kya hai" to "What is your name?",
        "mera naam" to "My name is",
        "shukriya bhai" to "Thank you brother",
        "dhanyawad bhai" to "Thank you brother",
        "maaf karna" to "Please forgive me",
        "maaf kijiye" to "Excuse me",
        "kal milte hai" to "See you tomorrow",
        "baad mein baat karte hai" to "Let's talk later",
        "baad me baat karte hai" to "Let's talk later",
        "abhi aaya" to "Coming right now",
        "ek minute ruko" to "Wait a minute",
        "mujhe chahiye" to "I want",
        "mujhe paani chahiye" to "I want water",
        "ye kya hai" to "What is this?",
        "wo kya hai" to "What is that?",
        "app update karo" to "Update the app",
        "bhai dekh lo" to "Brother take a look",
        "ek baar dekh lo" to "Take a look once",
        "good morning" to "Good morning",
        "good night" to "Good night",
        "subah ho gayi" to "It is morning",
        "raat ho gayi" to "It is night",
        "aaj mausam bahut acha hai" to "The weather is very nice today",
        "mujhe ghar jana hai" to "I want to go home",
        "chalo chalte hai" to "Let's go",
        "main aa raha hu" to "I am coming",
        "mai aa raha hu" to "I am coming",
        "paise bhej do" to "Send the money",
        "bhej diya" to "I have sent it",
        "dekh liya" to "I have seen it",
        "kar diya" to "I have done it",
        "ho gaya" to "It is done"
    )

    // Individual Hinglish -> English lexicon for smart word/clause translation
    private val wordToEnglish: Map<String, String> = mapOf(
        "mai" to "I", "main" to "I", "hum" to "we", "ham" to "we",
        "tum" to "you", "tu" to "you", "aap" to "you",
        "wo" to "that", "woh" to "that", "ye" to "this", "yeh" to "this",
        "mera" to "my", "meri" to "my", "mere" to "my",
        "tera" to "your", "tumhara" to "your", "aapka" to "your",
        "hamara" to "our", "hamari" to "our",
        "uska" to "his/her", "iska" to "its",
        "mujhe" to "me", "mujhko" to "to me", "tumhe" to "you", "hume" to "us",
        "bhai" to "brother", "bhaiya" to "brother", "behen" to "sister", "dost" to "friend", "yaar" to "buddy",
        "naam" to "name", "ghar" to "home", "kaam" to "work", "samay" to "time", "waqt" to "time",
        "din" to "day", "raat" to "night", "subah" to "morning", "shaam" to "evening",
        "aaj" to "today", "kal" to "tomorrow", "abhi" to "right now", "ab" to "now",
        "yahan" to "here", "yaha" to "here", "wahan" to "there", "waha" to "there",
        "kya" to "what", "kaun" to "who", "kab" to "when", "kahan" to "where", "kaha" to "where",
        "kaise" to "how", "kyun" to "why", "kyu" to "why", "kyunki" to "because",
        "kitna" to "how much", "kitne" to "how many",
        "aur" to "and", "ya" to "or", "bhi" to "also", "lekin" to "but", "magar" to "but",
        "agar" to "if", "ager" to "if", "phir" to "then", "fir" to "then", "sirf" to "only",
        "bahut" to "very", "bohot" to "very", "zyada" to "more", "jyada" to "more",
        "kam" to "less", "ekdam" to "completely", "bilkul" to "absolutely", "zaroor" to "definitely",
        "jaldi" to "quickly", "dheere" to "slowly",
        "acha" to "good", "achha" to "good", "accha" to "good", "badiya" to "great", "badhiya" to "great",
        "mast" to "awesome", "theek" to "fine", "thik" to "fine", "sahi" to "correct", "galat" to "wrong",
        "nava" to "new", "naya" to "new", "purana" to "old", "bada" to "big", "chhota" to "small",
        "nahi" to "not", "nahin" to "not", "mat" to "don't", "haan" to "yes", "ha" to "yes",
        "sab" to "all", "kuch" to "something", "koi" to "anyone",
        "me" to "in", "mein" to "in", "par" to "on", "pe" to "on", "se" to "from",
        "ko" to "to", "ke" to "of", "ka" to "of", "ki" to "of", "liye" to "for", "saath" to "with", "sath" to "with",
        "pehle" to "first", "baad" to "after",
        "hai" to "is", "hain" to "are", "hu" to "am", "hun" to "am", "hoon" to "am", "ho" to "are",
        "tha" to "was", "thi" to "was", "the" to "were", "hoga" to "will be",
        "kar" to "do", "karo" to "do", "kro" to "do", "karna" to "to do", "kiya" to "did",
        "raha" to "currently", "rahe" to "currently", "rahi" to "currently",
        "ja" to "go", "jao" to "go", "jana" to "go", "gaya" to "went", "gaye" to "went",
        "aa" to "come", "aao" to "come", "aana" to "come", "aaya" to "came",
        "de" to "give", "do" to "give", "diya" to "gave",
        "le" to "take", "lo" to "take", "liya" to "took",
        "bol" to "speak", "bolo" to "speak", "batao" to "tell", "bataya" to "told",
        "dekh" to "look", "dekho" to "look", "dekha" to "saw",
        "sun" to "listen", "suno" to "listen", "likh" to "write", "likho" to "write",
        "samajh" to "understand", "samjho" to "understand", "bhej" to "send", "bhejo" to "send", "bheja" to "sent",
        "mil" to "meet", "milo" to "meet", "milte" to "meet",
        "kha" to "eat", "khana" to "food", "paani" to "water", "pani" to "water",
        "chahiye" to "need", "sakta" to "can", "pata" to "know", "chalo" to "let's go",
        "ruko" to "wait", "bana" to "make", "banao" to "make", "banaya" to "made", "badal" to "change",
        "shukriya" to "thank you", "dhanyawad" to "thank you", "namaste" to "hello", "maaf" to "sorry",
        "pyar" to "love", "dil" to "heart", "zindagi" to "life", "paisa" to "money", "paise" to "money",
        "baar" to "time", "ek" to "one", "do" to "two", "teen" to "three", "char" to "four"
    )

    fun transliterateToHindi(rawWord: String): HindiCandidates {
        val trimmed = rawWord.trim()
        if (trimmed.isEmpty()) return HindiCandidates("", emptyList())

        val lower = trimmed.lowercase()
        val exact = hindiDict[lower]
        if (!exact.isNullOrEmpty()) {
            val primary = exact.first()
            val list = buildList {
                addAll(exact)
                add(trimmed)
            }.distinct()
            return HindiCandidates(primary, list)
        }

        val phonetic = transliteratePhonetic(lower)
        val altPhonetic = if (lower.endsWith("a") && phonetic.endsWith("अ").not()) {
            transliteratePhonetic(lower.dropLast(1))
        } else null

        val candidates = buildList {
            add(phonetic)
            if (!altPhonetic.isNullOrEmpty() && altPhonetic != phonetic) add(altPhonetic)
            add(trimmed)
        }.distinct()

        return HindiCandidates(phonetic, candidates)
    }

    fun translateHinglishToEnglish(rawClause: String): EnglishResult {
        val cleaned = rawClause.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return EnglishResult("", emptyList())

        val lower = cleaned.lowercase()

        // 1. Direct full-phrase hit
        phraseToEnglish[lower]?.let { exact ->
            return EnglishResult(exact, listOf(exact, cleaned))
        }

        // 2. Replace embedded known multi-word phrases inside longer sentences
        var working = lower
        val sortedKeys = phraseToEnglish.keys.sortedByDescending { it.length }
        for (k in sortedKeys) {
            if (working.contains(k)) {
                val pattern = Regex("(?<![a-z])${Regex.escape(k)}(?![a-z])")
                if (pattern.containsMatchIn(working)) {
                    working = working.replace(pattern, phraseToEnglish[k] ?: k)
                }
            }
        }

        // 3. Word-level smart conversion for remaining Hinglish tokens
        val tokens = working.split(" ").filter { it.isNotBlank() }
        val translatedWords = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val w = tokens[i]
            val next = tokens.getOrNull(i + 1)

            // Handle common 2-word Hinglish verb/aspect patterns cleanly
            when {
                w == "kar" && (next == "raha" || next == "rahe" || next == "rahi") -> {
                    val aux = tokens.getOrNull(i + 2)
                    if (aux == "hu" || aux == "hun" || aux == "hoon") {
                        translatedWords.add("am doing"); i += 3; continue
                    } else if (aux == "ho" || aux == "hain") {
                        translatedWords.add("are doing"); i += 3; continue
                    } else if (aux == "hai") {
                        translatedWords.add("is doing"); i += 3; continue
                    }
                    translatedWords.add("doing"); i += 2; continue
                }
                w == "ja" && (next == "raha" || next == "rahe" || next == "rahi") -> {
                    val aux = tokens.getOrNull(i + 2)
                    if (aux == "hu" || aux == "hun" || aux == "hoon") {
                        translatedWords.add("am going"); i += 3; continue
                    } else if (aux == "ho" || aux == "hain") {
                        translatedWords.add("are going"); i += 3; continue
                    } else if (aux == "hai") {
                        translatedWords.add("is going"); i += 3; continue
                    }
                    translatedWords.add("going"); i += 2; continue
                }
                w == "aa" && (next == "raha" || next == "rahe" || next == "rahi") -> {
                    val aux = tokens.getOrNull(i + 2)
                    if (aux == "hu" || aux == "hun" || aux == "hoon") {
                        translatedWords.add("am coming"); i += 3; continue
                    } else if (aux == "ho" || aux == "hain") {
                        translatedWords.add("are coming"); i += 3; continue
                    }
                    translatedWords.add("coming"); i += 2; continue
                }
                w == "nhi" || w == "nahi" || w == "nahin" -> {
                    translatedWords.add("not"); i += 1; continue
                }
            }

            // Preserve already-English phrase replacements or map via word dictionary
            val mapped = wordToEnglish[w]
            if (mapped != null) {
                translatedWords.add(mapped)
            } else {
                // Keep untouched if already English (or capitalized by phrase replace)
                translatedWords.add(w)
            }
            i += 1
        }

        val joined = translatedWords.joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

        val lastToken = cleaned.substringAfterLast(' ').lowercase()
        val lastWordEng = wordToEnglish[lastToken]

        val suggestions = buildList {
            if (joined.isNotEmpty()) add(joined)
            if (!lastWordEng.isNullOrEmpty() && !joined.equals(lastWordEng, ignoreCase = true)) {
                add(lastWordEng)
            }
            if (!joined.equals(cleaned, ignoreCase = true)) {
                add(cleaned)
            }
        }.distinct()

        return EnglishResult(joined.ifEmpty { cleaned }, suggestions)
    }

    // Algorithmic phonetic Roman -> Devanagari transliterator for any unseen Hinglish word
    private fun transliteratePhonetic(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder()
        var i = 0
        var prevWasConsonant = false

        val indVowels = listOf(
            "aa" to "आ", "ai" to "ऐ", "au" to "औ", "ou" to "औ", "ee" to "ई",
            "ii" to "ई", "oo" to "ऊ", "uu" to "ऊ", "ri" to "ऋ",
            "a" to "अ", "e" to "ए", "i" to "इ", "o" to "ओ", "u" to "उ"
        )
        val matras = listOf(
            "aa" to "ा", "ai" to "ै", "au" to "ौ", "ou" to "ौ", "ee" to "ी",
            "ii" to "ी", "oo" to "ू", "uu" to "ू", "ri" to "ृ",
            "a" to "", "e" to "े", "i" to "ि", "o" to "ो", "u" to "ु"
        )
        val consonants = listOf(
            "chh" to "छ", "ksh" to "क्ष", "gya" to "ज्ञ", "sh" to "श", "kh" to "ख",
            "gh" to "घ", "ch" to "च", "jh" to "झ", "th" to "थ", "dh" to "ध",
            "ph" to "फ", "bh" to "भ", "tr" to "त्र", "ng" to "ंग",
            "k" to "क", "g" to "ग", "j" to "ज", "t" to "त", "d" to "द",
            "n" to "न", "p" to "प", "f" to "फ़", "b" to "ब", "m" to "म",
            "y" to "य", "r" to "र", "l" to "ल", "v" to "व", "w" to "व",
            "s" to "स", "h" to "ह", "z" to "ज़", "q" to "क", "x" to "क्स", "c" to "क"
        )

        while (i < input.length) {
            val rest = input.substring(i)

            // Handle nasalization 'n' / 'm' followed directly by another consonant
            if ((rest.startsWith("n") || rest.startsWith("m")) && prevWasConsonant.not() && rest.length >= 2) {
                val nextChar = rest[1]
                if (nextChar in "kgcjtdpbshfvz") {
                    sb.append("ं")
                    i += 1
                    prevWasConsonant = false
                    continue
                }
            }

            if (prevWasConsonant) {
                val matchedMatra = matras.firstOrNull { rest.startsWith(it.first) }
                if (matchedMatra != null) {
                    // Explicit final 'a' when word ends in single vowel 'a' at end -> ā/nothing depending on common Hinglish
                    if (matchedMatra.first == "a" && i == input.length - 1 && input.length >= 3) {
                        sb.append("ा")
                    } else {
                        sb.append(matchedMatra.second)
                    }
                    i += matchedMatra.first.length
                    prevWasConsonant = false
                    continue
                }
            }

            val matchedCons = consonants.firstOrNull { rest.startsWith(it.first) }
            if (matchedCons != null) {
                if (prevWasConsonant) {
                    sb.append("्")
                }
                sb.append(matchedCons.second)
                i += matchedCons.first.length
                prevWasConsonant = true
                continue
            }

            val matchedVowel = indVowels.firstOrNull { rest.startsWith(it.first) }
            if (matchedVowel != null) {
                sb.append(matchedVowel.second)
                i += matchedVowel.first.length
                prevWasConsonant = false
                continue
            }

            // Digits or punctuation fallback
            sb.append(input[i])
            i += 1
            prevWasConsonant = false
        }

        return sb.toString()
    }
}
