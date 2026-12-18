package com.dessalines.thumbkey.utils

// Run this standalone check on the app test classpath without a test framework.
fun main() {
    val currencies = checkNotNull(findRelatedSymbols("$"))
    for ((letter, currency) in listOf("s" to "$", "e" to "€", "l" to "£")) {
        check(findRelatedSymbols(currency) == currencies)
        check(currency in checkNotNull(findRelatedSymbols(letter)))
        check(letter !in currencies)
    }
    for ((base, variant) in listOf("a" to "á", "A" to "Á", "g" to "γ", "G" to "Γ", "1" to "½", "-" to "—", "(" to "]", "+" to "±")) {
        check(variant in checkNotNull(findRelatedSymbols(KeyAction.CommitText(base))))
    }
    check("á" !in checkNotNull(findRelatedSymbols("A")))
    check(findRelatedSymbols(KeyAction.SmartQuotes("“", "”")) == findRelatedSymbols("\""))
    check("’" in checkNotNull(findRelatedSymbols("'")))
    check(findRelatedSymbols(KeyAction.Noop) == null)
    check(findRelatedSymbols(KeyAction.CommitText("ab")) == null)
}
