package com.dessalines.thumbkey.utils

private val letterGroups =
    listOf(
        "aáàâäãåāăąǎæα",
        "bḃḅβ",
        "cçćĉċčχ¢",
        "dďđðḍδ",
        "eéèêëēĕėęěεη€",
        "fƒḟφ",
        "gğĝġģǧγ",
        "hĥħḥη",
        "iíìîïĩīĭįıǐι",
        "jĵ",
        "kķḳκ",
        "lĺļľŀłλ£",
        "mṁṃμµ",
        "nñńņňŋṅṇν",
        "oóòôöõøōŏőǒœοω",
        "pṕπψ",
        "qθ",
        "rŕŗřṛρ₹",
        "sśŝşšșṣßſσς$",
        "tţťŧțṭτþθ",
        "uúùûüũūŭůűųǔυ",
        "vṽν",
        "wŵẃẁẅω",
        "xẋξχ",
        "yýÿŷỳỹυ¥",
        "zźżžẓζ",
    )

private val symbolGroups =
    listOf(
        "\$€£¥¢₹₽₩₿₺₴₪₫₦₱฿₡₲₵₸₼₾¤",
        "0↉⁰₀°",
        "1½⅓¼⅕⅙⅐⅛⅑⅒¹₁",
        "2⅔⅖²₂",
        "3¾⅗⅜³₃",
        "4⅘⁴₄",
        "5⅚⅝⁵₅",
        "6⁶₆",
        "7⅞⁷₇",
        "8⁸₈",
        "9⁹₉",
        "-‐‑‒–—―−_•·‣◦▪●±∓",
        ".…·•‥",
        "+±∓⊕∑",
        "*×⋅∙∗⊗·•",
        "/÷⁄∕\\½⅓⅔¼¾⅛⅜⅝⅞",
        "=≠≈≡≢≅≃∼≔≤≥≪≫",
        "<>≤≥≪≫≮≯〈〉",
        "~≈≃∼∞",
        "%‰‱",
        "^√∛∜∞∫∑∏∆∇∂π°",
        "\"“”„‟«»″〝〞",
        "'‘’‚‛‹›′`´",
        "()[]{}<>〈〉《》「」『』【】⟨⟩⌈⌉⌊⌋",
        "!¡‼‽",
        "?¿⁇‽",
    )

private val RELATED_SYMBOL_GROUPS: List<List<String>> =
    (symbolGroups + letterGroups + letterGroups.map { it.replace('ß', 'ẞ').replace('ı', 'İ').uppercase() })
        .map { group -> group.map { it.toString() }.distinct() }

// A direct hold uses the first group, even when a letter also offers the symbol.
private val relatedSymbolsIndex =
    buildMap<String, List<String>> {
        for (group in RELATED_SYMBOL_GROUPS) {
            for (symbol in group) putIfAbsent(symbol, group)
        }
    }

fun findRelatedSymbols(symbol: String): List<String>? = relatedSymbolsIndex[symbol]

fun findRelatedSymbols(action: KeyAction): List<String>? =
    when (action) {
        is KeyAction.CommitText -> findRelatedSymbols(action.text)
        is KeyAction.SmartQuotes -> findRelatedSymbols(action.start)
        else -> null
    }
