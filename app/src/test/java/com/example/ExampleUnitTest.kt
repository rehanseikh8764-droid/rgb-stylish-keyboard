package com.example

import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun glidePath_locksStartEndAndDecodesAftabFromNoisySwipe() {
    val result = HinglishTranslator.decodeGlidePath(
      rawPath = "asdfgrtfdsab",
      typingMode = TypingMode.ENGLISH,
      pivotPath = "aftab"
    )
    assertTrue("Expected aftab in $result", result.contains("aftab"))
    assertEquals("aftab", result.first())
  }

  @Test
  fun glidePivots_extractsTurningAndDwellPoints() {
    val samples = listOf(
      GlidePointSample('a', 10f, 110f, 0L),
      GlidePointSample('s', 50f, 110f, 30L),
      GlidePointSample('d', 90f, 110f, 55L),
      GlidePointSample('f', 140f, 110f, 200L), // dwell + turn up toward T
      GlidePointSample('r', 155f, 70f, 230L),
      GlidePointSample('t', 170f, 30f, 380L),  // dwell + turn down-left toward A
      GlidePointSample('g', 110f, 70f, 410L),
      GlidePointSample('a', 10f, 110f, 560L),  // dwell + turn toward B
      GlidePointSample('v', 130f, 150f, 595L),
      GlidePointSample('b', 190f, 155f, 640L)  // end key
    )
    val (rawPath, pivotPath) = KeyboardDataBank.extractGlidePivots(samples)
    assertEquals('a', rawPath.first())
    assertEquals('b', rawPath.last())
    assertEquals("aftab", pivotPath)
    val decoded = HinglishTranslator.decodeGlidePath(rawPath, TypingMode.ENGLISH, pivotPath)
    assertEquals("aftab", decoded.first())
  }

  @Test
  fun suggestions_showThreeSlotsForBha() {
    val englishSug = HinglishTranslator.suggestionsForTyping(
      currentWordRaw = "Bha",
      clauseWords = emptyList(),
      typingMode = TypingMode.ENGLISH,
      autoSuggestionsEnabled = true
    )
    assertEquals(3, englishSug.size)
    assertEquals("Bha", englishSug.first())
    assertTrue(englishSug.contains("Bhai"))
    assertTrue(englishSug.contains("Bhao"))
  }

  @Test
  fun fontsAndSymbols_include24FontsAndRupeeSymbol() {
    assertTrue(FontStyle.entries.size >= 24)
    for (style in FontStyle.entries) {
      val converted = UnicodeFontUtil.convert("Hello", style)
      assertTrue("Empty conversion for $style", converted.isNotBlank())
    }
    assertTrue("Rupee symbol ₹ must be present on page 1", KeyboardDataBank.symbolPage1Row2.contains("₹"))
    assertTrue("Rupee symbol ₹ must be present on page 2", KeyboardDataBank.symbolPage2Row1.contains("₹"))
    assertTrue(KeyboardDataBank.emojiCategories.size >= 9)
    assertTrue(KeyboardDataBank.allSymbolCategories.size >= 7)
  }

  @Test
  fun squareProportionsAndAppearance_areConfigured() {
    assertEquals(listOf(KeyboardAppearance.DARK, KeyboardAppearance.WHITE), KeyboardAppearance.entries)
    assertTrue(KeyboardSize.COMPACT.keyRowHeightDp >= 48)
    assertTrue(KeyboardSize.STANDARD.keyRowHeightDp > KeyboardSize.COMPACT.keyRowHeightDp)
    assertTrue(KeyboardSize.TALL.keyRowHeightDp >= 60)
  }
}
