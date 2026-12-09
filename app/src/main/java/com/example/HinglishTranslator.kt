package com.example

import kotlin.math.hypot

/**
 * On-device Hinglish -> Exact Hindi Devanagari transliterator,
 * Hinglish -> Pure Natural English translator,
 * Prefix / Fuzzy Auto-Suggestion engine,
 * and QWERTY Glide (Swipe) Typing decoder.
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

    // Curated exact Hindi spellings for Hinglish & common English words written in Hindi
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
        "bad" to listOf("बैड", "बाद"),
        "liye" to listOf("लिए"),
        "lie" to listOf("लिए"),

        // Auxiliary & common Hindi verbs
        "hai" to listOf("है"),
        "hain" to listOf("हैं"),
        "hu" to listOf("हूँ"),
        "hun" to listOf("हूँ"),
        "hoon" to listOf("हूँ"),
        "ho" to listOf("हो"),
        "tha" to listOf("था"),
        "thi" to listOf("थी"),
        "the" to listOf("थे", "द"),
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

        // Hindi nouns & expressions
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
        "desh" to listOf("देश"),
        "gaana" to listOf("गाना"),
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
        "saat" to listOf("सात"),
        "aath" to listOf("आठ"),
        "nau" to listOf("नौ"),
        "das" to listOf("दस"),
        "sau" to listOf("सौ"),
        "hazaar" to listOf("हज़ार"),

        // Exact Hindi transliterations of English words (dog -> डॉग, cat -> कैट, etc.)
        "dog" to listOf("डॉग"),
        "dogs" to listOf("डॉग्स"),
        "cat" to listOf("कैट"),
        "cats" to listOf("कैट्स"),
        "bat" to listOf("बैट"),
        "rat" to listOf("रैट"),
        "hat" to listOf("हैट"),
        "mat" to listOf("मैट"),
        "fat" to listOf("फैट"),
        "chat" to listOf("चैट"),
        "flat" to listOf("फ्लैट"),
        "bag" to listOf("बैग"),
        "tag" to listOf("टैग"),
        "sad" to listOf("सैड"),
        "mad" to listOf("मैड"),
        "dad" to listOf("डैड"),
        "man" to listOf("मैन"),
        "fan" to listOf("फैन"),
        "van" to listOf("वैन"),
        "can" to listOf("कैन"),
        "pan" to listOf("पैन"),
        "plan" to listOf("प्लैन"),
        "cap" to listOf("कैप"),
        "map" to listOf("मैप"),
        "tap" to listOf("टैप"),
        "lap" to listOf("लैप"),
        "app" to listOf("ऐप"),
        "apps" to listOf("ऐप्स"),
        "apple" to listOf("ऐपल"),
        "happy" to listOf("हैप्पी"),
        "bank" to listOf("बैंक"),
        "cash" to listOf("कैश"),
        "back" to listOf("बैक"),
        "black" to listOf("ब्लैक"),
        "pack" to listOf("पैक"),
        "track" to listOf("ट्रैक"),
        "dance" to listOf("डांस"),
        "chance" to listOf("चांस"),
        "box" to listOf("बॉक्स"),
        "fox" to listOf("फ़ॉक्स"),
        "hot" to listOf("हॉट"),
        "pot" to listOf("पॉट"),
        "top" to listOf("टॉप"),
        "stop" to listOf("स्टॉप"),
        "shop" to listOf("शॉप"),
        "copy" to listOf("कॉपी"),
        "coffee" to listOf("कॉफ़ी"),
        "doctor" to listOf("डॉक्टर"),
        "hospital" to listOf("हॉस्पिटल"),
        "college" to listOf("कॉलेज"),
        "school" to listOf("स्कूल"),
        "office" to listOf("ऑफ़िस"),
        "offer" to listOf("ऑफ़र"),
        "online" to listOf("ऑनलाइन"),
        "offline" to listOf("ऑफ़लाइन"),
        "boss" to listOf("बॉस"),
        "job" to listOf("जॉब"),
        "song" to listOf("सॉन्ग"),
        "long" to listOf("लॉन्ग"),
        "strong" to listOf("स्ट्रॉन्ग"),
        "wrong" to listOf("रॉन्ग"),
        "lock" to listOf("लॉक"),
        "clock" to listOf("क्लॉक"),
        "block" to listOf("ब्लॉक"),
        "rock" to listOf("रॉक"),
        "body" to listOf("बॉडी"),
        "boy" to listOf("बॉय"),
        "toy" to listOf("टॉय"),
        "girl" to listOf("गर्ल"),
        "world" to listOf("वर्ल्ड"),
        "word" to listOf("वर्ड"),
        "work" to listOf("वर्क"),
        "good" to listOf("गुड"),
        "food" to listOf("फ़ूड"),
        "book" to listOf("बुक"),
        "look" to listOf("लुक"),
        "cook" to listOf("कुक"),
        "cool" to listOf("कूल"),
        "room" to listOf("रूम"),
        "moon" to listOf("मून"),
        "soon" to listOf("सून"),
        "noon" to listOf("नून"),
        "morning" to listOf("मॉर्निंग"),
        "evening" to listOf("इवनिंग"),
        "night" to listOf("नाइट"),
        "light" to listOf("लाइट"),
        "right" to listOf("राइट"),
        "bright" to listOf("ब्राइट"),
        "white" to listOf("व्हाइट"),
        "red" to listOf("रेड"),
        "blue" to listOf("ब्लू"),
        "green" to listOf("ग्रीन"),
        "yellow" to listOf("येलो"),
        "pink" to listOf("पिंक"),
        "color" to listOf("कलर"),
        "colour" to listOf("कलर"),
        "love" to listOf("लव"),
        "like" to listOf("लाइक"),
        "life" to listOf("लाइफ"),
        "time" to listOf("टाइम"),
        "line" to listOf("लाइन"),
        "fine" to listOf("फाइन"),
        "mine" to listOf("माइन"),
        "nice" to listOf("नाइस"),
        "price" to listOf("प्राइस"),
        "home" to listOf("होम"),
        "phone" to listOf("फ़ोन"),
        "mobile" to listOf("मोबाइल"),
        "camera" to listOf("कैमरा"),
        "laptop" to listOf("लैपटॉप"),
        "computer" to listOf("कंप्यूटर"),
        "keyboard" to listOf("कीबोर्ड"),
        "setting" to listOf("सेटिंग"),
        "settings" to listOf("सेटिंग्स"),
        "update" to listOf("अपडेट"),
        "upload" to listOf("अपलोड"),
        "download" to listOf("डाउनलोड"),
        "install" to listOf("इंस्टॉल"),
        "video" to listOf("वीडियो"),
        "photo" to listOf("फ़ोटो"),
        "movie" to listOf("मूवी"),
        "music" to listOf("म्यूजिक"),
        "game" to listOf("गेम"),
        "play" to listOf("प्ले"),
        "name" to listOf("नेम"),
        "same" to listOf("सेम"),
        "date" to listOf("डेट"),
        "late" to listOf("लेट"),
        "gate" to listOf("गेट"),
        "rate" to listOf("रेट"),
        "wait" to listOf("वेट"),
        "make" to listOf("मेक"),
        "take" to listOf("टेक"),
        "cake" to listOf("केक"),
        "face" to listOf("फेस"),
        "page" to listOf("पेज"),
        "save" to listOf("सेव"),
        "car" to listOf("कार"),
        "bike" to listOf("बाइक"),
        "bus" to listOf("बस"),
        "train" to listOf("ट्रेन"),
        "road" to listOf("रोड"),
        "city" to listOf("सिटी"),
        "water" to listOf("वॉटर"),
        "milk" to listOf("मिल्क"),
        "tea" to listOf("टी"),
        "table" to listOf("टेबल"),
        "chair" to listOf("चेयर"),
        "door" to listOf("डोर"),
        "window" to listOf("विंडो"),
        "bed" to listOf("बेड"),
        "pen" to listOf("पेन"),
        "brother" to listOf("ब्रदर"),
        "sister" to listOf("सिस्टर"),
        "friend" to listOf("फ्रेंड"),
        "friends" to listOf("फ्रेंड्स"),
        "family" to listOf("फैमिली"),
        "baby" to listOf("बेबी"),
        "king" to listOf("किंग"),
        "queen" to listOf("क्वीन"),
        "sir" to listOf("सर"),
        "madam" to listOf("मैडम"),
        "teacher" to listOf("टीचर"),
        "student" to listOf("स्टूडेंट"),
        "super" to listOf("सुपर"),
        "best" to listOf("बेस्ट"),
        "fast" to listOf("फ़ास्ट"),
        "slow" to listOf("स्लो"),
        "smart" to listOf("स्मार्ट"),
        "pro" to listOf("प्रो"),
        "professional" to listOf("प्रोफेशनल"),
        "profile" to listOf("प्रोफ़ाइल"),
        "profit" to listOf("प्रॉफ़िट"),
        "program" to listOf("प्रोग्राम"),
        "project" to listOf("प्रोजेक्ट"),
        "problem" to listOf("प्रॉब्लम"),
        "progress" to listOf("प्रोग्रेस"),
        "process" to listOf("प्रोसेस"),
        "perfect" to listOf("परफेक्ट"),
        "beautiful" to listOf("ब्यूटीफुल"),
        "important" to listOf("इंपॉर्टेंट"),
        "understand" to listOf("अंडरस्टैंड"),
        "birthday" to listOf("बर्थडे"),
        "party" to listOf("पार्टी"),
        "welcome" to listOf("वेलकम"),
        "awesome" to listOf("ऑसम"),
        "amazing" to listOf("अमेज़िंग"),
        "message" to listOf("मेसेज"),
        "status" to listOf("स्टेटस"),
        "story" to listOf("स्टोरी"),
        "post" to listOf("पोस्ट"),
        "share" to listOf("शेयर"),
        "comment" to listOf("कमेंट"),
        "subscribe" to listOf("सब्सक्राइब"),
        "channel" to listOf("चैनल"),
        "whatsapp" to listOf("व्हाट्सऐप"),
        "instagram" to listOf("इंस्टाग्राम"),
        "facebook" to listOf("फेसबुक"),
        "youtube" to listOf("यूट्यूब"),
        "google" to listOf("गूगल"),
        "internet" to listOf("इंटरनेट"),
        "screen" to listOf("स्क्रीन"),
        "screenshot" to listOf("स्क्रीनशॉट"),
        "recording" to listOf("रिकॉर्डिंग"),
        "typing" to listOf("टाइपिंग"),
        "type" to listOf("टाइप"),
        "letter" to listOf("लेटर"),
        "number" to listOf("नंबर"),
        "smile" to listOf("स्माइल"),
        "reply" to listOf("रिप्लाई"),
        "call" to listOf("कॉल"),
        "help" to listOf("हेल्प"),
        "money" to listOf("मनी"),
        "free" to listOf("फ़्री"),
        "please" to listOf("प्लीज़"),
        "sorry" to listOf("सॉरी"),
        "thank" to listOf("थैंक"),
        "thanks" to listOf("थैंक्स"),
        "hello" to listOf("हेलो"),
        "hi" to listOf("हाय", "ही"),
        "bye" to listOf("बाय"),
        "okay" to listOf("ओके"),
        "ok" to listOf("ओके"),
        "today" to listOf("टुडे"),
        "tomorrow" to listOf("टुमॉरो"),
        "yesterday" to listOf("यस्टरडे"),
        "sunday" to listOf("संडे"),
        "monday" to listOf("मंडे"),
        "tuesday" to listOf("ट्यूज़डे"),
        "wednesday" to listOf("वेडनेसडे"),
        "thursday" to listOf("थर्सडे"),
        "friday" to listOf("फ्राइडे"),
        "saturday" to listOf("सैटरडे"),
        "heart" to listOf("हार्ट"),
        "mind" to listOf("माइंड"),
        "head" to listOf("हेड"),
        "hand" to listOf("हैंड"),
        "house" to listOf("हाउस"),
        "mouse" to listOf("माउस"),
        "sound" to listOf("साउंड"),
        "power" to listOf("पावर"),
        "system" to listOf("सिस्टम"),
        "language" to listOf("लैंग्वेज"),
        "translate" to listOf("ट्रांसलेट"),
        "everything" to listOf("एवरीथिंग"),
        "something" to listOf("समथिंग"),
        "nothing" to listOf("नथिंग"),
        "remember" to listOf("रिमेंबर"),
        "continue" to listOf("कंटिन्यू"),
        "complete" to listOf("कम्प्लीट"),
        "question" to listOf("क्वेश्चन"),
        "answer" to listOf("आंसर")
    )

    // Autocomplete & Glide Typing Vocabulary (English + Hinglish + Indian Names)
    private val suggestionVocab: List<String> = listOf(
        "professional", "profile", "profit", "program", "project", "problem", "progress",
        "process", "promise", "protect", "provide", "proper", "probably", "product",
        "aftab", "aman", "ankit", "arjun", "aditya", "aarti", "ananya", "ayesha", "alag", "apna",
        "apni", "apne", "aapka", "aapki", "aapke", "aaj", "aao", "aaya", "aayi", "aaye", "abhi",
        "acha", "achha", "accha", "agar", "andar", "always", "amazing", "answer", "any", "anyone",
        "bhai", "bhao", "bhaiya", "bhaag", "bhagwan", "bhabhi", "bahut", "bohot", "badiya", "badhiya",
        "batao", "bataya", "bhejo", "bheja", "behen", "baat", "baatein", "bilkul", "barish", "baarish",
        "birthday", "beautiful", "brother", "believe", "between", "because", "better", "best",
        "business", "battery", "breakfast", "bright", "black", "blue", "book", "bank", "boy", "busy",
        "cat", "call", "camera", "cancel", "change", "channel", "check", "college", "color", "colour",
        "come", "coming", "comment", "complete", "computer", "confirm", "connect", "contact",
        "continue", "control", "cool", "copy", "correct", "could", "create", "cute", "chai", "chalo",
        "dance", "dark", "data", "date", "danish", "default", "delete", "delivery", "design", "detail",
        "different", "dinner", "doctor", "document", "dog", "doing", "done", "dost", "download",
        "dream", "drive", "dil", "din", "duniya", "dheere", "dhanyawad",
        "early", "easy", "edit", "email", "english", "enjoy", "enough", "enter", "evening",
        "every", "everyone", "everything", "exact", "exactly", "example", "excellent", "excuse",
        "facebook", "faisal", "family", "fantastic", "fast", "father", "fatima", "favorite", "feature", "feeling",
        "final", "finally", "find", "fine", "finish", "first", "follow", "food", "forget",
        "forward", "free", "friend", "friends", "funny", "future",
        "game", "ghar", "girl", "give", "glide", "going", "good", "google", "great", "green", "group", "galat",
        "haan", "haal", "happy", "have", "heart", "hello", "help", "hindi", "hinglish", "holiday",
        "home", "hope", "hospital", "hotel", "hour", "house", "how", "humesha", "hamesha", "hum", "hamara",
        "idea", "important", "imran", "india", "information", "inside", "instagram", "install", "internet", "irfan",
        "jaldi", "january", "just", "jaise", "jana", "jao", "jindagi", "jyada",
        "kabir", "kahan", "kaise", "karna", "karo", "karke", "keep", "keyboard", "khana", "khush", "king",
        "kiran", "know", "kuch", "kya", "kyunki", "kal", "kaam", "kabhi",
        "language", "laptop", "late", "later", "learn", "leave", "lekin", "letter", "life", "light",
        "like", "line", "link", "listen", "little", "live", "location", "lock", "login", "long",
        "look", "love", "lovely", "lunch",
        "madam", "main", "make", "manage", "market", "mast", "match", "matlab", "matter",
        "mausam", "maybe", "meeting", "member", "memory", "mere", "meri", "mera", "message",
        "milk", "minute", "miss", "mobile", "moment", "money", "month", "more", "morning",
        "mother", "movie", "much", "mujhe", "music", "maaf",
        "naam", "nahi", "nahin", "name", "namaste", "natural", "near", "need", "neha", "network", "never",
        "new", "news", "next", "nice", "night", "no", "none", "noon", "noor", "normal", "not", "note", "notebook", "notepad", "notes", "nothing", "notice", "now", "number",
        "office", "offer", "offline", "okay", "online", "open", "opinion", "option", "order", "other",
        "paani", "pani", "page", "paisa", "paise", "party", "password", "paste", "people", "perfect", "person",
        "phone", "photo", "picture", "pink", "place", "plan", "play", "please", "point", "pooja", "post",
        "power", "practice", "present", "price", "print", "private", "priya", "public", "pyar", "pyaar",
        "quality", "queen", "question", "quick", "quickly", "quite",
        "raha", "rahe", "rahi", "rahul", "rain", "read", "ready", "real", "really", "reason", "receive",
        "record", "recording", "red", "rehan", "remember", "reply", "report", "request", "result",
        "return", "review", "right", "riya", "road", "rohit", "room", "running", "raat", "ruko",
        "sab", "sabhi", "sad", "safe", "sahi", "salman", "samajh", "same", "sameer", "samay", "sana",
        "sandeep", "save", "school", "screen", "screenshot", "search", "second", "select", "send",
        "service", "setting", "settings", "shahrukh", "share", "shop", "short", "should", "show",
        "shukriya", "simple", "since", "sister", "sleep", "slow", "small", "smart", "smile", "social",
        "software", "sohail", "some", "someone", "something", "sometimes", "song", "soon", "sorry",
        "sound", "special", "speed", "start", "status", "still", "stop", "story", "strong", "student",
        "study", "style", "subah", "subscribe", "success", "suggest", "suggestion", "super", "support",
        "sure", "sweet", "system",
        "table", "take", "talk", "teacher", "team", "tell", "text", "thank", "thanks", "that",
        "the", "theek", "their", "them", "then", "there", "these", "they", "thik", "thing", "think",
        "this", "thought", "time", "title", "today", "together", "tomorrow", "tonight", "topic", "total",
        "touch", "track", "train", "translate", "translation", "travel", "true", "trust", "tum",
        "tumhara", "type", "typing",
        "under", "understand", "unit", "until", "update", "upload", "useful", "user", "usually",
        "very", "video", "view", "vikas", "village", "visit", "voice",
        "wait", "want", "watch", "water", "weather", "website", "weekend", "welcome", "well",
        "whatsapp", "what", "when", "where", "which", "while", "white", "who", "why", "will",
        "window", "with", "without", "woman", "wonderful", "word", "work", "working", "world",
        "worry", "would", "write", "wrong",
        "yaar", "yahan", "yellow", "yesterday", "your", "youtube", "you",
        "zaroor", "zindagi", "zone", "zoya", "zyada",
        "file", "files", "folder", "backup", "list", "keyboard", "google", "chrome", "hindi", "english"
    ).distinct()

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

    private val wordToEnglish: Map<String, String> = mapOf(
        "mai" to "I", "main" to "I", "hum" to "we", "ham" to "we",
        "tum" to "you", "tu" to "you", "aap" to "you",
        "wo" to "that", "woh" to "that", "ye" to "this", "yeh" to "this",
        "mera" to "my", "meri" to "my", "mere" to "my",
        "tera" to "your", "tumhara" to "your", "aapka" to "your",
        "hamara" to "our", "hamari" to "our",
        "uska" to "his", "iska" to "its",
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
        "naya" to "new", "purana" to "old", "bada" to "big", "chhota" to "small",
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

    // QWERTY coordinates for Glide Typing proximity scoring
    private val qwertyCoords: Map<Char, Pair<Float, Float>> = buildMap {
        "qwertyuiop".forEachIndexed { idx, ch -> put(ch, idx.toFloat() to 0f) }
        "asdfghjkl".forEachIndexed { idx, ch -> put(ch, idx + 0.5f to 1f) }
        "zxcvbnm".forEachIndexed { idx, ch -> put(ch, idx + 1.5f to 2f) }
    }

    private fun keyDist(a: Char, b: Char): Float {
        val ca = qwertyCoords[a] ?: return 99f
        val cb = qwertyCoords[b] ?: return 99f
        return hypot(ca.first - cb.first, ca.second - cb.second)
    }

    private fun collapseConsecutiveChars(s: String): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder()
        var prev = '\u0000'
        for (c in s) {
            if (c != prev) {
                sb.append(c)
                prev = c
            }
        }
        return sb.toString()
    }

    private val commonPriorityWords: List<String> = listOf(
        "the", "to", "thank", "thanks", "time", "today", "tomorrow", "that", "this", "theek",
        "please", "people", "problem", "phone", "photo", "plan", "play", "pro", "professional", "profile", "profit",
        "hello", "how", "happy", "have", "help", "home", "hindi", "hinglish", "haan", "haal",
        "good", "great", "going", "give", "game", "ghar",
        "are", "and", "about", "app", "always", "acha", "accha",
        "bhai", "bhao", "bahut", "best", "badiya", "batao", "birthday", "book", "back",
        "call", "cat", "come", "coming", "color", "cool", "copy", "check", "college",
        "dog", "day", "doing", "done", "download", "dost", "dark",
        "english", "every", "everything", "easy", "email", "evening",
        "fast", "fine", "friend", "friends", "family", "free", "food",
        "i", "is", "in", "it", "india", "important", "instagram",
        "just", "jaldi", "job",
        "kya", "kaise", "karo", "karna", "keep", "keyboard", "know", "kuch",
        "like", "love", "life", "light", "look", "late", "letter", "language",
        "main", "make", "mast", "message", "mobile", "money", "morning", "more", "music",
        "name", "nahi", "nice", "night", "new", "next", "no", "not", "note", "notes", "notepad", "notebook", "nothing", "notice", "now", "number",
        "ok", "okay", "online", "office", "open", "order",
        "right", "ready", "really", "reply", "red", "room",
        "save", "search", "send", "sorry", "sure", "sahi", "setting", "settings", "share", "smart", "soon", "super",
        "update", "understand", "upload", "use", "useful",
        "very", "video", "voice", "visit",
        "what", "when", "where", "why", "will", "work", "world", "welcome", "whatsapp",
        "you", "your", "yes", "yaar", "yesterday", "youtube",
        "zaroor", "zindagi", "zyada"
    )

    /**
     * Returns prefix & typo-tolerant auto-suggestions for any partial word,
     * prioritizing user's saved/learned words first.
     */
    fun suggestWordCompletions(
        prefix: String,
        limit: Int = 12,
        learnedWords: List<String> = emptyList()
    ): List<String> {
        val lower = prefix.trim().lowercase()
        if (lower.isEmpty()) return emptyList()

        val learnedStarts = learnedWords.filter {
            val lw = it.lowercase()
            lw.startsWith(lower) && lw != lower
        }
        val priorityStarts = commonPriorityWords.filter { it.startsWith(lower) && it != lower }
        val vocabStarts = suggestionVocab.filter { it.startsWith(lower) && it != lower }
        val dictStarts = hindiDict.keys.filter { it.startsWith(lower) && it != lower }

        val exactStarts = (learnedStarts + priorityStarts + vocabStarts + dictStarts)
            .distinctBy { it.lowercase() }
        if (exactStarts.size >= limit) {
            return exactStarts.take(limit)
        }

        val collapsedPrefix = collapseConsecutiveChars(lower)
        val fuzzyLearned = learnedWords.filter { word ->
            val lw = word.lowercase()
            val collapsedWord = collapseConsecutiveChars(lw)
            lw != lower && (
                collapsedWord.startsWith(collapsedPrefix) ||
                    (lower.length >= 2 && lw.contains(lower))
                )
        }
        val fuzzyCollapsed = suggestionVocab.filter { word ->
            val collapsedWord = collapseConsecutiveChars(word)
            word != lower && (
                collapsedWord.startsWith(collapsedPrefix) ||
                    (lower.length >= 3 && word.startsWith(lower.take(3)) && levenshteinPrefixScore(lower, word) <= 2)
                )
        }

        return (exactStarts + fuzzyLearned + fuzzyCollapsed)
            .distinctBy { it.lowercase() }
            .take(limit)
    }

    private fun levenshteinPrefixScore(query: String, target: String): Int {
        val sub = target.take((query.length + 1).coerceAtMost(target.length))
        val m = query.length
        val n = sub.length
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j
        for (i in 1..m) {
            for (j in 1..n) {
                val cost = if (query[i - 1] == sub[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[m][n]
    }

    /**
     * Decodes a QWERTY swipe/glide letter sequence into top matching words.
     * Strictly locks to the user's touched start letter and final lifted end letter,
     * prioritizing corner/dwell pivot letters (so A->F->T->A->B decodes "aftab" instead of pass-through noise).
     */
    fun decodeGlidePath(rawPath: String, typingMode: TypingMode, pivotPath: String = ""): List<String> {
        val cleaned = collapseConsecutiveChars(rawPath.lowercase().filter { it in 'a'..'z' })
        val cleanPivots = collapseConsecutiveChars(pivotPath.lowercase().filter { it in 'a'..'z' })
        if (cleaned.length < 2) return emptyList()

        val first = cleaned.first()
        val last = cleaned.last()

        fun scoreVocab(strictStartEnd: Boolean): List<Pair<String, Float>> {
            val scored = mutableListOf<Pair<String, Float>>()
            for (word in suggestionVocab) {
                if (word.length < 2) continue
                if (strictStartEnd) {
                    if (word.first() != first || word.last() != last) continue
                } else {
                    if (word.first() != first) continue
                    if (keyDist(last, word.last()) > 1.1f) continue
                }

                // Match word characters sequentially along the raw swipe path
                var pIdx = 0
                var matched = 0
                var penalty = 0f
                for (wCh in word) {
                    var found = false
                    for (searchIdx in pIdx until cleaned.length) {
                        if (cleaned[searchIdx] == wCh) {
                            matched++
                            pIdx = searchIdx + 1
                            found = true
                            break
                        }
                    }
                    if (!found) {
                        for (searchIdx in pIdx until cleaned.length) {
                            val dist = keyDist(wCh, cleaned[searchIdx])
                            if (dist <= 1.05f) {
                                matched++
                                penalty += dist * 0.65f
                                pIdx = searchIdx + 1
                                found = true
                                break
                            }
                        }
                    }
                    if (!found) break
                }
                if (matched < word.length) continue

                // Bonus when the word closely matches detected pivot/corner letters
                var pivotBonus = 0f
                if (cleanPivots.length >= 2) {
                    var pvMatched = 0
                    var wPos = 0
                    for (pvCh in cleanPivots) {
                        for (wi in wPos until word.length) {
                            if (word[wi] == pvCh) {
                                pvMatched++
                                wPos = wi + 1
                                break
                            }
                        }
                    }
                    pivotBonus = (pvMatched.toFloat() / cleanPivots.length.toFloat()) * 4.5f
                    if (word == cleanPivots) pivotBonus += 6.0f
                }

                val lenDiffPenalty = kotlin.math.abs(word.length - cleanPivots.ifEmpty { cleaned }.length) * 0.35f
                val score = 5.0f + pivotBonus - penalty - lenDiffPenalty
                scored.add(word to score)
            }
            return scored.sortedByDescending { it.second }
        }

        val strictMatches = scoreVocab(strictStartEnd = true)
        val allMatches = if (strictMatches.isNotEmpty()) strictMatches else scoreVocab(strictStartEnd = false)
        val topWords = allMatches.map { it.first }.distinct().take(3)

        val pivotFallback = if (cleanPivots.length >= 2) cleanPivots else "$first$last"
        val fallback = if (topWords.isEmpty()) listOf(pivotFallback) else topWords

        return when (typingMode) {
            TypingMode.HINGLISH_TO_HINDI -> fallback.map { transliterateToHindi(it).primary }.distinct()
            TypingMode.HINGLISH_TO_ENGLISH -> fallback
            TypingMode.ENGLISH -> fallback
        }
    }

    fun transliterateToHindi(rawWord: String, includeCompletions: Boolean = false): HindiCandidates {
        val trimmed = rawWord.trim()
        if (trimmed.isEmpty()) return HindiCandidates("", emptyList())

        val lower = trimmed.lowercase()
        val exact = hindiDict[lower]
        val completions = if (includeCompletions && lower.length >= 2) {
            suggestWordCompletions(lower, 2).map { comp ->
                hindiDict[comp]?.firstOrNull() ?: transliteratePhoneticSmart(comp)
            }
        } else {
            emptyList()
        }

        if (!exact.isNullOrEmpty()) {
            val primary = exact.first()
            val list = buildList {
                addAll(exact)
                addAll(completions)
                add(trimmed)
            }.distinct()
            return HindiCandidates(primary, list)
        }

        val englishLoanReading = transliterateEnglishPhonetic(lower)
        val hindiPhonetic = transliteratePhoneticSmart(lower)

        val candidates = buildList {
            if (englishLoanReading.isNotEmpty()) add(englishLoanReading)
            if (hindiPhonetic.isNotEmpty() && hindiPhonetic != englishLoanReading) add(hindiPhonetic)
            addAll(completions)
            add(trimmed)
        }.distinct()

        val primary = candidates.firstOrNull() ?: trimmed
        return HindiCandidates(primary, candidates)
    }

    private val extraDictionaryWords: List<String> = listOf(
        "a", "an", "and", "are", "as", "at", "be", "been", "being", "but", "by",
        "can", "could", "did", "do", "does", "doing", "done", "each", "for", "from",
        "had", "has", "have", "having", "he", "her", "here", "hers", "herself", "him",
        "himself", "his", "how", "i", "if", "in", "into", "is", "it", "its", "itself",
        "just", "let", "may", "me", "might", "more", "most", "much", "must", "my", "myself",
        "no", "not", "now", "of", "off", "on", "only", "or", "other", "our", "ours",
        "out", "over", "own", "same", "shall", "she", "should", "so", "some", "such",
        "than", "that", "the", "their", "theirs", "them", "themselves", "then", "there",
        "these", "they", "this", "those", "through", "to", "too", "under", "up", "very",
        "was", "we", "were", "what", "when", "where", "which", "while", "who", "whom",
        "why", "will", "with", "would", "yes", "you", "your", "yours", "yourself",
        "able", "above", "across", "act", "action", "actually", "add", "address", "after",
        "again", "against", "age", "ago", "agree", "air", "all", "allow", "almost", "alone",
        "along", "already", "also", "although", "always", "am", "among", "amount", "angry",
        "animal", "another", "answer", "any", "anybody", "anymore", "anyone", "anything",
        "anyway", "anywhere", "appear", "area", "around", "arrive", "art", "article", "ask",
        "asked", "asking", "assume", "attention", "available", "avoid", "away", "awesome",
        "baby", "back", "background", "bad", "bag", "balance", "ball", "bank", "bar", "base",
        "basic", "beautiful", "became", "because", "become", "bed", "before", "begin", "behind",
        "believe", "below", "best", "better", "between", "beyond", "big", "bill", "bird",
        "birthday", "bit", "black", "block", "blood", "blue", "board", "body", "book", "both",
        "box", "boy", "break", "breakfast", "bright", "bring", "brother", "brought", "brown",
        "build", "building", "bus", "business", "busy", "buy", "buying", "bought",
        "cake", "call", "called", "calling", "came", "camera", "cant", "cannot", "car", "card",
        "care", "careful", "carry", "case", "cat", "catch", "cause", "center", "certain",
        "chair", "chance", "change", "changed", "channel", "charge", "chat", "cheap", "check",
        "checked", "child", "children", "choice", "choose", "city", "class", "clean", "clear",
        "close", "closed", "clothes", "cloud", "club", "coffee", "cold", "collect", "college",
        "color", "colour", "come", "comes", "coming", "comment", "common", "company", "compare",
        "complete", "computer", "condition", "confirm", "connect", "consider", "contact",
        "continue", "control", "conversation", "cook", "cool", "copy", "correct", "cost",
        "count", "country", "couple", "course", "cover", "create", "created", "credit", "cup",
        "current", "custom", "cut", "cute",
        "dad", "daily", "dance", "dark", "data", "date", "daughter", "day", "days", "dead",
        "deal", "dear", "decide", "deep", "default", "delete", "deleted", "delivery", "depend",
        "describe", "design", "desk", "detail", "develop", "device", "didnt", "die", "different",
        "difficult", "dinner", "direct", "dirty", "discuss", "disease", "doctor", "document",
        "doesnt", "dog", "dont", "door", "double", "doubt", "down", "download", "downloaded",
        "draw", "dream", "dress", "drink", "drive", "driver", "drop", "during", "dust",
        "early", "earth", "east", "easy", "eat", "eaten", "eating", "edit", "education",
        "effect", "effort", "either", "else", "email", "emoji", "emojis", "empty", "end",
        "energy", "enjoy", "enough", "enter", "entire", "error", "especially", "even",
        "evening", "event", "ever", "every", "everybody", "everyone", "everything", "everywhere",
        "exact", "exactly", "example", "excellent", "except", "excuse", "exist", "expect",
        "experience", "explain", "extra", "eye", "eyes",
        "face", "fact", "fail", "fake", "fall", "family", "famous", "fan", "far", "farm",
        "fast", "fat", "father", "fault", "favorite", "favourite", "fear", "feature", "feel",
        "feeling", "feels", "feet", "fell", "felt", "few", "field", "fight", "figure", "file",
        "files", "fill", "film", "final", "finally", "find", "finds", "fine", "finger", "finish",
        "finished", "fire", "first", "fish", "fit", "five", "fix", "fixed", "fixing", "floor",
        "flow", "flower", "fly", "focus", "folder", "follow", "food", "foot", "football",
        "force", "forget", "forgot", "form", "forward", "found", "four", "free", "fresh",
        "friend", "friends", "front", "fruit", "full", "fun", "funny", "future",
        "game", "games", "garden", "gate", "gave", "general", "get", "gets", "getting", "gift",
        "girl", "girls", "give", "given", "gives", "giving", "glad", "glass", "glow", "go",
        "goes", "going", "gold", "gone", "good", "google", "got", "gotten", "government",
        "great", "green", "grey", "gray", "ground", "group", "grow", "guess", "guide", "gun",
        "habit", "hair", "half", "hall", "hand", "hands", "handle", "hang", "happen", "happened",
        "happy", "hard", "harm", "hasnt", "hat", "hate", "havent", "head", "health", "hear",
        "heard", "heart", "heat", "heavy", "hello", "help", "helped", "helping", "hi", "hide",
        "high", "history", "hit", "hold", "holiday", "home", "honest", "hope", "hospital", "hot",
        "hotel", "hour", "hours", "house", "however", "huge", "human", "hundred", "hungry",
        "hurry", "hurt", "husband",
        "idea", "im", "image", "images", "imagine", "immediately", "important", "improve",
        "include", "including", "increase", "indeed", "india", "indian", "info", "information",
        "inside", "install", "instead", "interesting", "internet", "interview", "introduce",
        "issue", "item", "items",
        "job", "jobs", "join", "joke", "journey", "joy", "judge", "juice", "jump", "june",
        "keep", "keeping", "kept", "key", "keyboard", "keys", "kick", "kid", "kids", "kill",
        "kind", "king", "kitchen", "knew", "know", "knowing", "known", "knows",
        "lady", "land", "language", "large", "last", "late", "later", "laugh", "law", "lay",
        "lead", "leader", "learn", "learning", "least", "leave", "leaving", "left", "leg",
        "less", "lesson", "letter", "letters", "level", "library", "lie", "life", "light",
        "like", "liked", "likely", "likes", "line", "link", "list", "listen", "little", "live",
        "living", "load", "local", "lock", "login", "lonely", "long", "look", "looked", "looking",
        "looks", "loose", "lose", "loss", "lost", "lot", "loud", "love", "loved", "lovely",
        "loves", "low", "luck", "lucky", "lunch",
        "machine", "mad", "made", "magic", "mail", "main", "mainly", "make", "makes", "making",
        "man", "manage", "manager", "many", "map", "mark", "market", "marry", "master", "match",
        "matter", "maybe", "meal", "mean", "meaning", "means", "measure", "meat", "media",
        "medical", "meet", "meeting", "member", "memory", "men", "mention", "message", "messages",
        "met", "method", "middle", "mile", "milk", "million", "mind", "mine", "minute", "minutes",
        "miss", "missed", "missing", "mistake", "mix", "mobile", "mode", "model", "modern",
        "moment", "monday", "money", "month", "months", "mood", "moon", "morning", "mother",
        "mountain", "mouse", "mouth", "move", "movement", "movie", "movies", "music",
        "name", "names", "nation", "natural", "nature", "near", "nearly", "necessary", "neck",
        "need", "needed", "needs", "neither", "neon", "network", "never", "new", "news", "next",
        "nice", "night", "nine", "nobody", "noise", "none", "noon", "normal", "north", "nose",
        "note", "notebook", "notepad", "notes", "nothing", "notice", "number", "numbers",
        "object", "obtain", "obvious", "occur", "ocean", "offer", "office", "often", "oil",
        "ok", "okay", "old", "once", "one", "online", "open", "opened", "opening", "opinion",
        "opportunity", "option", "options", "orange", "order", "outside", "own", "owner",
        "pack", "page", "pages", "paid", "pain", "paint", "pair", "paper", "parent", "park",
        "part", "particular", "party", "pass", "passed", "password", "past", "paste", "path",
        "patient", "pattern", "pay", "paying", "payment", "peace", "pen", "people", "per",
        "percent", "perfect", "perform", "perhaps", "period", "permanent", "permanently",
        "permission", "person", "personal", "phone", "photo", "photos", "pick", "picture",
        "pictures", "piece", "pin", "pink", "place", "plan", "plane", "plant", "play", "played",
        "player", "playing", "pleasant", "please", "plus", "pocket", "point", "police", "policy",
        "poor", "popular", "position", "possible", "post", "pot", "pound", "power", "practice",
        "prepare", "present", "press", "pretty", "prevent", "price", "print", "private",
        "probably", "problem", "problems", "process", "produce", "product", "professional",
        "profile", "profit", "program", "progress", "project", "promise", "proper", "protect",
        "proud", "prove", "provide", "public", "pull", "purple", "purpose", "push", "put",
        "quality", "queen", "question", "questions", "quick", "quickly", "quiet", "quite",
        "radio", "rain", "rainbow", "raise", "ran", "range", "rate", "rather", "reach", "read",
        "reading", "ready", "real", "realize", "really", "reason", "receive", "received",
        "recent", "recognize", "record", "recording", "red", "reduce", "reflect", "refuse",
        "region", "regular", "relate", "relation", "remember", "remove", "repeat", "replace",
        "reply", "report", "represent", "request", "require", "research", "respect", "respond",
        "response", "rest", "result", "results", "return", "review", "rgb", "rich", "ride",
        "right", "ring", "rise", "risk", "river", "road", "rock", "role", "room", "round",
        "rule", "run", "running", "runs",
        "sad", "safe", "said", "sail", "sale", "salt", "sand", "sat", "save", "saved", "saving",
        "saw", "say", "saying", "says", "school", "science", "score", "screen", "screenshot",
        "screenshots", "sea", "search", "season", "seat", "second", "secret", "section",
        "security", "see", "seeing", "seem", "seems", "seen", "select", "selected", "self",
        "sell", "send", "sending", "sense", "sent", "sentence", "separate", "serious", "serve",
        "service", "set", "setting", "settings", "seven", "several", "shake", "shape", "share",
        "shared", "sharing", "sharp", "sheet", "shine", "ship", "shirt", "shoe", "shoes", "shop",
        "short", "shot", "show", "shown", "shows", "shut", "sick", "side", "sign", "signal",
        "silent", "silver", "similar", "simple", "simply", "since", "sing", "single", "sister",
        "sit", "site", "situation", "six", "size", "skill", "skin", "sky", "sleep", "sleeping",
        "slow", "slowly", "small", "smart", "smell", "smile", "smoke", "snow", "social",
        "software", "sold", "soldier", "solid", "solution", "solve", "somebody", "someone",
        "something", "sometimes", "somewhere", "son", "song", "songs", "soon", "sorry", "sort",
        "sound", "sounds", "south", "space", "speak", "speaking", "special", "speed", "spell",
        "spelling", "spend", "spent", "spirit", "spoke", "sport", "spot", "spread", "spring",
        "square", "stage", "stand", "standard", "star", "start", "started", "starting", "state",
        "station", "status", "stay", "step", "stick", "still", "stock", "stone", "stood", "stop",
        "stopped", "store", "story", "straight", "strange", "street", "strong", "student",
        "students", "study", "stuff", "style", "stylish", "subject", "subscribe", "success",
        "sudden", "suddenly", "suffer", "sugar", "suggest", "suggestion", "suggestions", "suit",
        "summer", "sun", "sunday", "super", "supply", "support", "suppose", "sure", "surface",
        "surprise", "sweet", "swim", "swipe", "switch", "symbol", "symbols", "system",
        "table", "take", "taken", "takes", "taking", "talk", "talking", "talks", "tall", "tap",
        "task", "taste", "tax", "tea", "teach", "teacher", "team", "tear", "tell", "telling",
        "tells", "ten", "term", "test", "text", "thank", "thanks", "thats", "theme", "themes",
        "therefore", "theyre", "thick", "thin", "thing", "things", "think", "thinking", "thinks",
        "third", "thirsty", "thirty", "thought", "thousand", "three", "threw", "throw", "ticket",
        "tight", "till", "time", "times", "tiny", "tired", "title", "today", "together", "told",
        "tomorrow", "tone", "tonight", "took", "tool", "tools", "tooth", "top", "topic", "total",
        "touch", "toward", "towards", "town", "track", "trade", "train", "training", "translate",
        "translation", "travel", "tree", "trend", "trial", "trick", "trip", "trouble", "true",
        "trust", "truth", "try", "trying", "tuesday", "turn", "turned", "twelve", "twenty",
        "twice", "two", "type", "typing",
        "uncle", "understand", "unit", "unite", "university", "unless", "unpin", "until",
        "update", "updated", "upload", "uploaded", "upon", "use", "used", "useful", "user",
        "users", "using", "usual", "usually",
        "vacation", "value", "various", "vegetable", "version", "vibration", "video", "videos",
        "view", "village", "visit", "voice", "volume", "vote",
        "wait", "waiting", "wake", "walk", "wall", "want", "wanted", "wants", "war", "warm",
        "wash", "wasnt", "waste", "watch", "water", "wave", "way", "ways", "weak", "wear",
        "weather", "website", "wednesday", "week", "weekend", "weeks", "weight", "welcome",
        "well", "went", "werent", "west", "whats", "whatever", "wheel", "whether", "white",
        "whole", "whos", "whose", "wide", "wife", "wild", "win", "wind", "window", "windows",
        "wine", "winter", "wise", "wish", "within", "without", "woman", "women", "wonder",
        "wonderful", "wood", "word", "words", "wore", "work", "worked", "working", "works",
        "world", "worry", "worse", "worst", "worth", "write", "writing", "written", "wrong",
        "wrote",
        "yard", "yeah", "year", "years", "yellow", "yesterday", "yet", "youre", "youve", "young",
        "youll", "youtube", "zero", "zone"
    )

    private val hinglishExtraWords: List<String> = listOf(
        "aa", "aag", "aaj", "aana", "aao", "aap", "aapka", "aapke", "aapki", "aashirwad",
        "aaya", "aaye", "aayi", "ab", "abhi", "accha", "acha", "achha", "agar", "ager",
        "akela", "alag", "andar", "apna", "apne", "apni", "arey", "aur", "awaz",
        "baad", "baar", "baarish", "baat", "baatein", "baba", "bacha", "bachcha", "bada",
        "badal", "badi", "badhiya", "badiya", "bahar", "bahot", "bahut", "baith", "baitho",
        "bana", "banao", "banaya", "band", "barish", "bas", "bata", "batao", "bataya",
        "behen", "behn", "bhabhi", "bhag", "bhagwan", "bhai", "bhaiya", "bhao", "bhej",
        "bheja", "bhejo", "bhi", "bhiya", "bhool", "bilkul", "bohot", "boht", "bol", "bola",
        "boli", "bolo", "bolna", "bura",
        "chacha", "chachi", "chahiye", "chahta", "chahti", "chal", "chala", "chale", "chali",
        "chalo", "chalta", "chalte", "chalti", "cheez", "chhota", "chhote", "chhoti", "chinta",
        "chota", "chote", "choti", "chup",
        "dada", "dadi", "dar", "dard", "das", "de", "dekh", "dekha", "dekho", "dekhna",
        "dena", "der", "desh", "dhan", "dhanyavaad", "dhanyawad", "dheere", "dhoop", "dil",
        "din", "diya", "do", "dono", "doodh", "dost", "dukh", "duniya", "door",
        "ek", "ekdam", "ekdum",
        "fayda", "fikar", "fir", "firse",
        "gaana", "galat", "galti", "gaon", "garmi", "gaya", "gaye", "gayi", "ghar", "ghoom",
        "gussa",
        "ha", "haa", "haan", "haal", "hai", "hain", "hal", "ham", "hamara", "hamare", "hamari",
        "hamesha", "han", "har", "has", "hawa", "hazaar", "he", "hi", "hisab", "hn", "ho",
        "hoga", "hoge", "hogi", "hona", "honge", "hoon", "hota", "hote", "hoti", "hu", "hua",
        "hue", "hui", "hum", "humara", "humare", "humari", "hume", "humein", "humesha", "hun",
        "idhar", "inhe", "inka", "inke", "inki", "intezar", "is", "iska", "iske", "iski", "isme",
        "itna", "itne", "itni",
        "ja", "jaana", "jaao", "jab", "jagah", "jaldi", "jana", "jao", "jaroor", "jarur",
        "jata", "jate", "jati", "jawab", "ji", "jindagi", "jisse", "jo", "jyada",
        "ka", "kaam", "kab", "kabhi", "kaha", "kahan", "kaho", "kaise", "kaisa", "kaisi",
        "kal", "kam", "kar", "kara", "karenge", "kare", "kari", "karke", "karna", "karne",
        "karni", "karo", "karta", "karte", "karti", "kaun", "ke", "kehna", "kha", "khabar",
        "khali", "khana", "khao", "kharab", "kharcha", "khas", "khata", "khatam", "khaya",
        "khel", "khud", "khush", "khushi", "ki", "kidhar", "kijiye", "kis", "kisi", "kiska",
        "kiske", "kiski", "kitna", "kitne", "kitni", "kiya", "ko", "koi", "kon", "kuch",
        "kuchh", "kutta", "kya", "kyon", "kyu", "kyun", "kyunki",
        "la", "ladka", "ladki", "lag", "laga", "lage", "lagi", "lagta", "lagte", "lagti",
        "lao", "le", "lekin", "lena", "liya", "liye", "lo", "log",
        "maaf", "maa", "maana", "madad", "magar", "mai", "main", "maine", "maja", "mama",
        "mann", "mar", "mast", "mat", "matlab", "mausam", "maza", "mazaa", "me", "mein",
        "mera", "mere", "meri", "mil", "mila", "mile", "mili", "milna", "milo", "milte",
        "milti", "mithai", "mubarak", "mujhe", "mujhko", "mushkil",
        "na", "naam", "nahi", "nahin", "nakhra", "namaskar", "namaste", "nasha", "naya", "nayi",
        "naye", "ne", "neeche", "nhi", "niche", "nind", "nokri",
        "paani", "paas", "pad", "pada", "padh", "padhna", "padho", "pahle", "paisa", "paise",
        "pakka", "pani", "par", "pareshan", "parso", "pata", "pe", "peena", "pehle", "phir",
        "pi", "piya", "piyo", "pooch", "poochho", "poora", "pura", "pyaar", "pyar",
        "raat", "raha", "rahe", "rahi", "rahna", "raho", "rakh", "rakha", "rakho", "raasta",
        "rasta", "rishta", "ro", "rona", "roti", "ruk", "ruko",
        "saal", "saath", "sab", "sabhi", "sabse", "sach", "sahi", "sakta", "sakte", "sakti",
        "samajh", "samay", "samjha", "samjhe", "samjho", "sath", "se", "shaam", "shaadi",
        "shadi", "shahar", "sham", "sharam", "shayad", "shehar", "shukriya", "sirf", "so",
        "soch", "socha", "socho", "sona", "subah", "sun", "suna", "sunao", "sunna", "suno",
        "tab", "tak", "taraf", "tareeka", "tarika", "teek", "tera", "tere", "teri", "tha",
        "the", "theek", "thi", "thik", "thoda", "thode", "thodi", "to", "toh", "tu", "tujhe",
        "tum", "tumhara", "tumhare", "tumhari", "tumhe", "tumko",
        "udhar", "umeed", "unhe", "unka", "unke", "unki", "upar", "us", "uska", "uske", "uski",
        "usne", "uth", "utho",
        "waah", "wah", "waha", "wahan", "waise", "wala", "wale", "wali", "waqt", "wapas",
        "wo", "woh",
        "ya", "yaad", "yaar", "yaha", "yahan", "ye", "yeh", "yehi", "yr",
        "zara", "zaroor", "zaroori", "zarur", "zindagi", "zyada"
    )

    private val allValidWords: Set<String> by lazy {
        buildSet {
            addAll(extraDictionaryWords)
            addAll(hinglishExtraWords)
            addAll(suggestionVocab.map { it.lowercase() })
            addAll(commonPriorityWords.map { it.lowercase() })
            addAll(hindiDict.keys.map { it.lowercase() })
            addAll(wordToEnglish.keys.map { it.lowercase() })
            wordToEnglish.values.forEach { phrase ->
                phrase.lowercase().split(" ").forEach { tok ->
                    if (tok.isNotBlank()) add(tok)
                }
            }
            nextWordEnglishMap.values.forEach { list ->
                list.forEach { item ->
                    item.lowercase().split(" ").forEach { tok ->
                        if (tok.isNotBlank()) add(tok)
                    }
                }
            }
        }
    }

    private val correctionCorpus: List<String> by lazy {
        allValidWords
            .filter { it.length >= 2 && it.all { ch -> ch in 'a'..'z' } }
            .sorted()
    }

    fun isKnownValidWord(rawWord: String, learnedWords: Collection<String> = emptyList()): Boolean {
        val clean = rawWord.trim()
            .trim('.', ',', '!', '?', ':', ';', '"', '\'', '(', ')', '[', ']', '{', '}', '।')
        if (clean.isEmpty() || clean.length <= 1) return true
        // Skip URLs, emails, handles, numbers, or Devanagari script
        if (clean.any { it in '\u0900'..'\u097F' } ||
            clean.any { it.isDigit() } ||
            clean.contains("@") ||
            clean.contains("://") ||
            clean.contains(".")
        ) {
            return true
        }
        // Only check alphabetic Latin tokens (plus apostrophe)
        val alphaOnly = clean.filter { it in 'a'..'z' || it in 'A'..'Z' }.lowercase()
        if (alphaOnly.length <= 1) return true
        val lower = clean.lowercase()

        if (lower in allValidWords || alphaOnly in allValidWords) return true
        if (learnedWords.any { it.equals(clean, ignoreCase = true) || it.equals(alphaOnly, ignoreCase = true) }) {
            return true
        }

        // Common English inflections (-s, -es, -ed, -ing, -ly, -er)
        if (alphaOnly.length >= 4) {
            if (alphaOnly.endsWith("s") && alphaOnly.dropLast(1) in allValidWords) return true
            if (alphaOnly.endsWith("es") && alphaOnly.dropLast(2) in allValidWords) return true
            if (alphaOnly.endsWith("ed")) {
                val stem = alphaOnly.dropLast(2)
                if (stem in allValidWords || (stem + "e") in allValidWords) return true
            }
            if (alphaOnly.endsWith("ing") && alphaOnly.length >= 5) {
                val stem = alphaOnly.dropLast(3)
                if (stem in allValidWords || (stem + "e") in allValidWords) return true
            }
            if (alphaOnly.endsWith("ly") && alphaOnly.dropLast(2) in allValidWords) return true
            if (alphaOnly.endsWith("er") && (alphaOnly.dropLast(2) in allValidWords || alphaOnly.dropLast(1) in allValidWords)) return true
        }
        return false
    }

    private fun damerauLevenshteinWeighted(a: String, b: String): Float {
        val m = a.length
        val n = b.length
        val dp = Array(m + 1) { FloatArray(n + 1) }
        for (i in 0..m) dp[i][0] = i.toFloat()
        for (j in 0..n) dp[0][j] = j.toFloat()

        for (i in 1..m) {
            for (j in 1..n) {
                val chA = a[i - 1]
                val chB = b[j - 1]
                val subCost = when {
                    chA == chB -> 0f
                    keyDist(chA, chB) <= 1.25f -> 0.65f
                    else -> 1.0f
                }
                var best = minOf(
                    dp[i - 1][j] + 1.0f,
                    dp[i][j - 1] + 1.0f,
                    dp[i - 1][j - 1] + subCost
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = minOf(best, dp[i - 2][j - 2] + 0.60f)
                }
                dp[i][j] = best
            }
        }
        return dp[m][n]
    }

    /**
     * Returns genuine spelling corrections for a misspelled word using weighted Damerau-Levenshtein
     * and QWERTY proximity, never echoing random gibberish back.
     */
    fun spellCorrectionsForWord(
        rawWord: String,
        limit: Int = 5,
        learnedWords: List<String> = emptyList()
    ): List<String> {
        val clean = rawWord.trim()
            .trim('.', ',', '!', '?', ':', ';', '"', '\'', '(', ')', '[', ']', '{', '}', '।')
            .lowercase()
            .filter { it in 'a'..'z' }
        if (clean.length < 2) return emptyList()

        val collapsedQuery = collapseConsecutiveChars(clean)
        val firstChar = clean.first()
        val maxDist = when {
            clean.length <= 3 -> 1.35f
            clean.length <= 6 -> 2.0f
            else -> 2.5f
        }
        val maxLenDiff = if (clean.length <= 4) 2 else 3

        val candidates = (learnedWords.map { it.lowercase() }.filter { it.length >= 2 && it.all { c -> c in 'a'..'z' } } + correctionCorpus)
            .distinct()

        val scored = mutableListOf<Pair<String, Float>>()
        for (cand in candidates) {
            if (cand == clean) continue
            if (kotlin.math.abs(cand.length - clean.length) > maxLenDiff) continue
            // Fast pre-filter: first letter must be exact or an adjacent QWERTY key
            if (cand.first() != firstChar && keyDist(cand.first(), firstChar) > 1.25f) continue
            val dist = damerauLevenshteinWeighted(clean, cand)
            val collapsedDist = if (collapsedQuery != clean) {
                damerauLevenshteinWeighted(collapsedQuery, cand) + 0.25f
            } else {
                dist
            }
            val bestDist = minOf(dist, collapsedDist)
            if (bestDist <= maxDist) {
                val firstBonus = if (cand.first() == firstChar) -0.25f else 0f
                val priorityBonus = if (cand in commonPriorityWords) -0.15f else 0f
                scored.add(cand to (bestDist + firstBonus + priorityBonus))
            }
        }

        val preserveTitleCase = rawWord.isNotEmpty() && rawWord.first().isUpperCase() &&
            (rawWord.length == 1 || rawWord.drop(1).any { it.isLowerCase() })

        return scored
            .sortedBy { it.second }
            .map { pair ->
                if (preserveTitleCase) pair.first.replaceFirstChar { it.uppercase() } else pair.first
            }
            .distinctBy { it.lowercase() }
            .take(limit)
    }

    private val starterEnglish = listOf("Hello", "Please", "Thank you", "Yes", "Okay", "Good", "Send", "Check")
    private val starterHindi = listOf("क्या", "भाई", "हाँ", "ठीक", "अच्छा", "नमस्ते", "बहुत", "नहीं")
    private val starterHinglishToEng = listOf("How are you?", "I am fine", "Please", "Thank you", "No problem", "Okay")

    private val nextWordEnglishMap: Map<String, List<String>> = mapOf(
        "how" to listOf("are", "is", "much", "about", "many", "to"),
        "what" to listOf("is", "are", "about", "happened", "time", "to"),
        "i" to listOf("am", "will", "have", "want", "need", "can"),
        "you" to listOf("are", "can", "have", "want", "need", "will"),
        "good" to listOf("morning", "night", "work", "job", "luck", "day"),
        "thank" to listOf("you", "you so much", "god", "you bhai"),
        "please" to listOf("send", "check", "update", "save", "share", "wait"),
        "happy" to listOf("birthday", "day", "weekend", "journey"),
        "note" to listOf("pad", "book", "save", "this", "down", "for"),
        "notes" to listOf("app", "save", "backup", "list", "check", "for"),
        "send" to listOf("me", "it", "now", "fast", "photo", "video"),
        "google" to listOf("search", "chrome", "drive", "photos", "maps"),
        "kya" to listOf("haal", "kar", "hua", "baat", "hai", "chahiye"),
        "main" to listOf("theek", "ghar", "aa", "ja", "kar"),
        "bahut" to listOf("acha", "badiya", "mast", "jaldi", "zyada")
    )

    private fun matchTypedCase(rawTyped: String, candidate: String): String {
        if (rawTyped.isEmpty() || candidate.isEmpty()) return candidate
        // Preserve mixed/Devanagari/custom learned words if candidate already has intentional capitals
        if (candidate.any { it.isUpperCase() } && candidate.any { it.isLowerCase() }) {
            return candidate
        }
        return if (rawTyped.all { it.isUpperCase() } && rawTyped.length > 1) {
            candidate.uppercase()
        } else if (rawTyped.first().isUpperCase()) {
            candidate.replaceFirstChar { it.uppercase() }
        } else {
            candidate
        }
    }

    /**
     * Returns relevant prefix completions, spell corrections, and next-word predictions
     * without injecting unrelated starter phrases or raw gibberish typos while typing.
     */
    fun suggestionsForTyping(
        currentWordRaw: String,
        clauseWords: List<String>,
        typingMode: TypingMode,
        autoSuggestionsEnabled: Boolean,
        previousCommittedWord: String = "",
        learnedWords: List<String> = emptyList(),
        learnedBigrams: Map<String, List<String>> = emptyMap(),
        limit: Int = 12
    ): List<String> {
        val word = currentWordRaw.trim()
        if (word.isEmpty()) {
            if (!autoSuggestionsEnabled) return emptyList()
            val prevKey = previousCommittedWord.trim().lowercase()
            val learnedNext = learnedBigrams[prevKey].orEmpty()
            val contextNext = nextWordEnglishMap[prevKey].orEmpty()
            return when (typingMode) {
                TypingMode.ENGLISH -> (learnedNext + contextNext + starterEnglish).distinctBy { it.lowercase() }.take(limit)
                TypingMode.HINGLISH_TO_HINDI -> {
                    val mapped = (learnedNext + contextNext).map { transliterateToHindi(it).primary }
                    (mapped + starterHindi).distinct().take(limit)
                }
                TypingMode.HINGLISH_TO_ENGLISH -> (learnedNext + starterHinglishToEng).distinctBy { it.lowercase() }.take(limit)
            }
        }

        val lower = word.lowercase()

        return when (typingMode) {
            TypingMode.HINGLISH_TO_HINDI -> {
                val learnedMatches = learnedWords.filter {
                    val lw = it.lowercase()
                    lw.startsWith(lower) || (lower.length >= 2 && lw.contains(lower))
                }
                val base = transliterateToHindi(word, includeCompletions = autoSuggestionsEnabled).alternatives
                val extra = if (autoSuggestionsEnabled) {
                    suggestWordCompletions(word, limit, learnedWords).map { comp ->
                        if (comp.any { ch -> ch in '\u0900'..'\u097F' }) comp else transliterateToHindi(comp).primary
                    }
                } else emptyList()
                (learnedMatches + base + extra).distinct().take(limit)
            }
            TypingMode.HINGLISH_TO_ENGLISH -> {
                val combined = (clauseWords + word).filter { it.isNotBlank() }.joinToString(" ")
                val phraseRes = translateHinglishToEnglish(combined).suggestions
                val prefixSugg = if (autoSuggestionsEnabled) {
                    suggestWordCompletions(word, limit, learnedWords).map { matchTypedCase(word, it) }
                } else emptyList()
                val corrections = if (autoSuggestionsEnabled && prefixSugg.size < 2 && word.length >= 3 && !isKnownValidWord(word, learnedWords)) {
                    spellCorrectionsForWord(word, 3, learnedWords)
                } else emptyList()
                (phraseRes + prefixSugg + corrections).distinctBy { it.lowercase() }.take(limit)
            }
            TypingMode.ENGLISH -> {
                if (!autoSuggestionsEnabled) emptyList()
                else {
                    val comps = suggestWordCompletions(word, limit, learnedWords).map { matchTypedCase(word, it) }
                    val relatedNext = (learnedBigrams[lower].orEmpty() + nextWordEnglishMap[lower].orEmpty())
                        .map { matchTypedCase(word, it) }
                    val isKnownComplete = isKnownValidWord(word, learnedWords)
                    val corrections = if (!isKnownComplete && comps.size < 3 && word.length in 2..14) {
                        spellCorrectionsForWord(word, 4, learnedWords)
                    } else {
                        emptyList()
                    }
                    val combined = if (isKnownComplete && comps.size <= 3) {
                        listOf(word) + comps + relatedNext
                    } else if (word.length == 1) {
                        listOf(word) + comps
                    } else if (comps.isEmpty() && corrections.isNotEmpty()) {
                        corrections + listOf(word)
                    } else {
                        comps + corrections + listOf(word) + relatedNext
                    }
                    combined.distinctBy { it.lowercase() }.take(limit)
                }
            }
        }
    }

    fun translateHinglishToEnglish(rawClause: String): EnglishResult {
        val cleaned = rawClause.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return EnglishResult("", emptyList())

        val lower = cleaned.lowercase()

        phraseToEnglish[lower]?.let { exact ->
            return EnglishResult(exact, listOf(exact, cleaned))
        }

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

        val tokens = working.split(" ").filter { it.isNotBlank() }
        val translatedWords = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val w = tokens[i]
            val next = tokens.getOrNull(i + 1)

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

            val mapped = wordToEnglish[w]
            if (mapped != null) {
                translatedWords.add(mapped)
            } else {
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

    /**
     * Handles English loanwords written in Roman (e.g. cat -> कैट, dog -> डॉग, box -> बॉक्स, bag -> बैग).
     */
    private fun transliterateEnglishPhonetic(word: String): String {
        if (word.length < 2) return transliteratePhoneticSmart(word)

        // Common English CVC / short vowel detection
        val cvcA = Regex("^([bcdfghjklmnpqrstvwxyz]{1,2})a([bcdfghjklmnpqrstvwxyz]{1,2})$")
        val cvcO = Regex("^([bcdfghjklmnpqrstvwxyz]{1,2})o([bcdfghjklmnpqrstvwxyz]{1,2})$")

        val engConsonantMap = mapOf(
            "ch" to "च", "sh" to "श", "th" to "थ", "ph" to "फ़", "qu" to "क्व",
            "bl" to "ब्ल", "br" to "ब्र", "cl" to "क्ल", "cr" to "क्र", "dr" to "ड्र",
            "fl" to "फ्ल", "fr" to "फ्र", "gl" to "ग्ल", "gr" to "ग्र", "pl" to "प्ल",
            "pr" to "प्र", "sl" to "स्ल", "sm" to "स्म", "sn" to "स्न", "sp" to "स्प",
            "st" to "स्ट", "sw" to "स्व", "tr" to "ट्र",
            "b" to "ब", "c" to "क", "d" to "ड", "f" to "फ़", "g" to "ग",
            "h" to "ह", "j" to "ज", "k" to "क", "l" to "ल", "m" to "म",
            "n" to "न", "p" to "प", "q" to "क", "r" to "र", "s" to "स",
            "t" to "ट", "v" to "व", "w" to "व", "x" to "क्स", "y" to "य", "z" to "ज़"
        )

        cvcA.matchEntire(word)?.let { m ->
            val c1 = engConsonantMap[m.groupValues[1]]
            val c2 = engConsonantMap[m.groupValues[2]]
            if (c1 != null && c2 != null) {
                return "${c1}ै${c2}"
            }
        }
        cvcO.matchEntire(word)?.let { m ->
            val c1 = engConsonantMap[m.groupValues[1]]
            val c2 = engConsonantMap[m.groupValues[2]]
            if (c1 != null && c2 != null) {
                return "${c1}ॉ${c2}"
            }
        }

        // General phonetic pass with English suffix/cluster awareness (-tion, -ing)
        val preProcessed = word
            .replace("tion", "shan")
            .replace("sion", "shan")
            .replace("ight", "ait")
            .replace("oo", "uu")
            .replace("ee", "ii")
        return transliteratePhoneticSmart(preProcessed, preferRetroflexTD = false)
    }

    private fun transliteratePhoneticSmart(input: String, preferRetroflexTD: Boolean = false): String {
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
        val tGlyph = if (preferRetroflexTD) "ट" else "त"
        val dGlyph = if (preferRetroflexTD) "ड" else "द"
        val consonants = listOf(
            "chh" to "छ", "ksh" to "क्ष", "gya" to "ज्ञ", "sh" to "श", "kh" to "ख",
            "gh" to "घ", "ch" to "च", "jh" to "झ", "th" to "थ", "dh" to "ध",
            "ph" to "फ", "bh" to "भ", "tr" to "त्र", "ng" to "ंग",
            "k" to "क", "g" to "ग", "j" to "ज", "t" to tGlyph, "d" to dGlyph,
            "n" to "न", "p" to "प", "f" to "फ़", "b" to "ब", "m" to "म",
            "y" to "य", "r" to "र", "l" to "ल", "v" to "व", "w" to "व",
            "s" to "स", "h" to "ह", "z" to "ज़", "q" to "क", "x" to "क्स", "c" to "क"
        )

        while (i < input.length) {
            val rest = input.substring(i)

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

            sb.append(input[i])
            i += 1
            prevWasConsonant = false
        }

        return sb.toString()
    }
}
