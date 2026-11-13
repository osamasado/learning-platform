package com.learningplatform.backend.assignment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** Pure scoring rules; no Spring context and no database. */
class AnswerScorerTest {

    private static Question question(String type, String points, String... optionSpecs) {
        Question question = new Question();
        question.setId(UUID.randomUUID());
        question.setQuestionType(type);
        question.setPoints(new BigDecimal(points));
        for (String spec : optionSpecs) { // "text" or "text*" for a correct option
            QuestionOption option = new QuestionOption();
            option.setId(UUID.randomUUID());
            option.setQuestion(question);
            option.setOptionText(spec.replace("*", ""));
            option.setCorrect(spec.endsWith("*"));
            question.getOptions().add(option);
        }
        return question;
    }

    private static UUID option(Question question, String text) {
        return question.getOptions().stream().filter(o -> o.getOptionText().equals(text)).findFirst().orElseThrow()
                .getId();
    }

    private static BigDecimal score(AnswerScorer.Result result) {
        return result.score();
    }

    @Test
    void singleChoiceAndTrueFalseAreAllOrNothing() {
        Question single = question(QuestionType.SINGLE_CHOICE, "2", "Berlin*", "Paris", "Rome");
        Question trueFalse = question(QuestionType.TRUE_FALSE, "1.5", "True*", "False");

        assertThat(AnswerScorer.scoreChoice(single, Set.of(option(single, "Berlin"))))
                .isEqualTo(new AnswerScorer.Result(true, new BigDecimal("2.00")));
        assertThat(AnswerScorer.scoreChoice(single, Set.of(option(single, "Paris"))).correct()).isFalse();
        assertThat(score(AnswerScorer.scoreChoice(single, Set.of(option(single, "Paris")))))
                .isEqualByComparingTo("0");
        assertThat(score(AnswerScorer.scoreChoice(single, Set.of()))).isEqualByComparingTo("0");
        assertThat(score(AnswerScorer.scoreChoice(trueFalse, Set.of(option(trueFalse, "True")))))
                .isEqualByComparingTo("1.50");
        assertThat(score(AnswerScorer.scoreChoice(trueFalse, Set.of(option(trueFalse, "False")))))
                .isEqualByComparingTo("0");
    }

    @Test
    void multipleChoiceGivesPartialCreditForRightOptionsAndPenalizesWrongOnes() {
        Question q = question(QuestionType.MULTIPLE_CHOICE, "4", "A*", "B*", "C", "D*");

        // all three correct options: full points and an exact match
        AnswerScorer.Result all = AnswerScorer.scoreChoice(q,
                Set.of(option(q, "A"), option(q, "B"), option(q, "D")));
        assertThat(all.correct()).isTrue();
        assertThat(all.score()).isEqualByComparingTo("4");
        // one of three right: 1/3 of the points, not exact
        AnswerScorer.Result one = AnswerScorer.scoreChoice(q, Set.of(option(q, "A")));
        assertThat(one.correct()).isFalse();
        assertThat(one.score()).isEqualByComparingTo("1.33");
        // two of three right: 2/3
        assertThat(score(AnswerScorer.scoreChoice(q, Set.of(option(q, "A"), option(q, "B")))))
                .isEqualByComparingTo("2.67");
        // two right and one wrong: (2 - 1) / 3
        assertThat(score(AnswerScorer.scoreChoice(q, Set.of(option(q, "A"), option(q, "B"), option(q, "C")))))
                .isEqualByComparingTo("1.33");
        // everything selected: (3 - 1) / 3, still not an exact match
        AnswerScorer.Result everything = AnswerScorer.scoreChoice(q,
                Set.of(option(q, "A"), option(q, "B"), option(q, "C"), option(q, "D")));
        assertThat(everything.correct()).isFalse();
        assertThat(everything.score()).isEqualByComparingTo("2.67");
    }

    @Test
    void multipleChoiceNeverScoresBelowZero() {
        Question q = question(QuestionType.MULTIPLE_CHOICE, "3", "A*", "B", "C", "D");

        // one wrong option and nothing right
        assertThat(score(AnswerScorer.scoreChoice(q, Set.of(option(q, "B"))))).isEqualByComparingTo("0");
        // one right but two wrong: 1 - 2 < 0
        assertThat(score(AnswerScorer.scoreChoice(q, Set.of(option(q, "A"), option(q, "B"), option(q, "C")))))
                .isEqualByComparingTo("0");
        assertThat(score(AnswerScorer.scoreChoice(q, Set.of()))).isEqualByComparingTo("0");
    }

    @Test
    void multipleChoiceRoundsHalfUpToTwoDecimals() {
        Question q = question(QuestionType.MULTIPLE_CHOICE, "1", "A*", "B*", "C*", "D");

        assertThat(score(AnswerScorer.scoreChoice(q, Set.of(option(q, "A"))))).isEqualByComparingTo("0.33");
        assertThat(score(AnswerScorer.scoreChoice(q, Set.of(option(q, "A"), option(q, "B")))))
                .isEqualByComparingTo("0.67");
    }

    @Test
    void shortTextMatchesAcceptedAnswersAfterNormalization() {
        Question q = question(QuestionType.SHORT_TEXT, "2");
        q.setAcceptedAnswers(List.of("Hallo", "Guten Tag", "Müller"));

        assertThat(AnswerScorer.scoreShortText(q, "Hallo")).isEqualTo(new AnswerScorer.Result(true,
                new BigDecimal("2.00")));
        assertThat(AnswerScorer.scoreShortText(q, "  hALLO  ").correct()).isTrue();
        assertThat(AnswerScorer.scoreShortText(q, "guten\t  tag").correct()).isTrue();
        assertThat(AnswerScorer.scoreShortText(q, "MÜLLER").correct()).isTrue();
        // a decomposed umlaut (u + combining diaeresis) equals the composed one
        assertThat(AnswerScorer.scoreShortText(q, "Müller").correct()).isTrue();
        // accents and umlauts still matter
        assertThat(AnswerScorer.scoreShortText(q, "Muller").correct()).isFalse();
        assertThat(AnswerScorer.scoreShortText(q, "Hallo!").correct()).isFalse();
        assertThat(score(AnswerScorer.scoreShortText(q, "Tschuess"))).isEqualByComparingTo("0");
        assertThat(AnswerScorer.scoreShortText(q, "   ").correct()).isFalse();
        assertThat(AnswerScorer.scoreShortText(q, null).correct()).isFalse();
    }

    @Test
    void shortTextWithoutAnAnswerKeyNeverMatches() {
        Question q = question(QuestionType.SHORT_TEXT, "2");

        assertThat(AnswerScorer.scoreShortText(q, "anything").correct()).isFalse();
    }
}
