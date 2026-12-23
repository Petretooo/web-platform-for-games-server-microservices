package com.platform.hangman.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.hangman.rules.HangmanRules.MatchOutcome;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link HangmanRules}: the pure game rules, exercised without any service,
 * repository or client (CODE-01).
 */
class HangmanRulesTest {

  @Test
  void testNormalizeLetterAcceptsSingleLettersCaseInsensitively() {

    assertThat(HangmanRules.normalizeLetter("a")).isEqualTo('A');
    assertThat(HangmanRules.normalizeLetter("Z")).isEqualTo('Z');
  }

  @Test
  void testNormalizeLetterRejectsNullEmptyMultiCharacterAndNonLetters() {

    assertThatThrownBy(() -> HangmanRules.normalizeLetter(null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("single character");
    assertThatThrownBy(() -> HangmanRules.normalizeLetter(""))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> HangmanRules.normalizeLetter("ab"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> HangmanRules.normalizeLetter("1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("between A and Z");
  }

  @Test
  void testNormalizeWordUppercasesAndAllowsSpaces() {

    assertThat(HangmanRules.normalizeWord("hello world")).isEqualTo("HELLO WORLD");
    assertThat(HangmanRules.normalizeWord("  cat  ")).isEqualTo("CAT");
  }

  @Test
  void testNormalizeWordRejectsEmptyAndNonLetterWords() {

    assertThatThrownBy(() -> HangmanRules.normalizeWord(null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> HangmanRules.normalizeWord("   "))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> HangmanRules.normalizeWord("abc123"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> HangmanRules.normalizeWord("   "))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testBuildHiddenWordMasksEveryPosition() {

    assertThat(HangmanRules.buildHiddenWord("CAT")).containsExactly('_', '_', '_');
  }

  @Test
  void testRevealLetterUncoversEveryOccurrence() {

    char[] hidden = HangmanRules.buildHiddenWord("BANANA");
    assertThat(HangmanRules.revealLetter("BANANA", hidden, 'A'))
        .containsExactly('_', 'A', '_', 'A', '_', 'A');
    // The input array is not mutated.
    assertThat(hidden).containsExactly('_', '_', '_', '_', '_', '_');
  }

  @Test
  void testIsSolvedAndIsTerminal() {

    assertThat(HangmanRules.isSolved("CAT", new char[] {'C', 'A', 'T'})).isTrue();
    assertThat(HangmanRules.isSolved("CAT", new char[] {'C', '_', 'T'})).isFalse();
    assertThat(HangmanRules.isSolved(null, new char[] {'C'})).isFalse();
    assertThat(HangmanRules.isTerminal(0, "CAT", new char[] {'_', '_', '_'})).isTrue();
    assertThat(HangmanRules.isTerminal(3, "CAT", new char[] {'C', 'A', 'T'})).isTrue();
    assertThat(HangmanRules.isTerminal(3, "CAT", new char[] {'C', '_', '_'})).isFalse();
  }

  @Test
  void testResultWordReportsGameOverWinAndOngoing() {

    assertThat(HangmanRules.resultWord(0, "CAT", new char[] {'_', '_', '_'})).isEqualTo("gameover");
    assertThat(HangmanRules.resultWord(2, "CAT", new char[] {'C', 'A', 'T'})).isEqualTo("win");
    assertThat(HangmanRules.resultWord(2, "CAT", new char[] {'C', '_', '_'})).isNull();
  }

  @Test
  void testDecideOutcomeBothSolvedIsDraw() {

    assertThat(HangmanRules.decideOutcome(true, false, true, false)).isEqualTo(MatchOutcome.DRAW);
  }

  @Test
  void testDecideOutcomeSolvedWordBeatsExhaustion() {

    assertThat(HangmanRules.decideOutcome(true, false, false, true))
        .isEqualTo(MatchOutcome.WORD_SOLVED);
    assertThat(HangmanRules.decideOutcome(false, true, true, false))
        .isEqualTo(MatchOutcome.COMPETITOR_WORD_SOLVED);
  }

  @Test
  void testDecideOutcomeBothOutOfTriesIsDraw() {

    assertThat(HangmanRules.decideOutcome(false, true, false, true)).isEqualTo(MatchOutcome.DRAW);
  }

  @Test
  void testDecideOutcomeSingleExhaustionWinsForTheOtherPlayer() {

    assertThat(HangmanRules.decideOutcome(false, true, false, false))
        .isEqualTo(MatchOutcome.SENDER_OUT_OF_TRIES);
    assertThat(HangmanRules.decideOutcome(false, false, false, true))
        .isEqualTo(MatchOutcome.COMPETITOR_OUT_OF_TRIES);
  }

  @Test
  void testDecideOutcomeOngoingWhenNeitherSolvedNorOutOfTries() {

    assertThat(HangmanRules.decideOutcome(false, false, false, false))
        .isEqualTo(MatchOutcome.ONGOING);
  }
}
