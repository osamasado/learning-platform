package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * The auto-grading rules, kept free of persistence so they are easy to test.
 *
 * <ul>
 *   <li><b>single choice / true-false</b>: full points when the selected option is the correct one, else 0.</li>
 *   <li><b>multiple choice</b>: partial credit. Each correct option selected adds one share, each wrong
 *       option selected removes one share, the result never goes below 0: {@code points * max(0, right - wrong)
 *       / totalCorrect}, rounded half-up to two decimals. The answer counts as correct only when the selection
 *       is exactly the set of correct options.</li>
 *   <li><b>short text</b>: full points when the answer equals one of the accepted answers after trimming,
 *       collapsing white space, Unicode normalization, and ignoring case (accents and umlauts still
 *       matter); otherwise 0.</li>
 * </ul>
 */
public final class AnswerScorer {

    /** {@code correct} and {@code score} for one answer. */
    public record Result(boolean correct, BigDecimal score) {
    }

    private AnswerScorer() {
    }

    /** Result for a question the student did not answer. */
    public static Result unanswered() {
        return new Result(false, BigDecimal.ZERO.setScale(2));
    }

    public static Result scoreChoice(Question question, Set<UUID> selectedOptionIds) {
        Set<UUID> correct = new HashSet<>();
        for (QuestionOption option : question.getOptions()) {
            if (option.isCorrect()) {
                correct.add(option.getId());
            }
        }
        long right = selectedOptionIds.stream().filter(correct::contains).count();
        long wrong = selectedOptionIds.size() - right;
        boolean exact = !correct.isEmpty() && selectedOptionIds.equals(correct);

        if (!QuestionType.MULTIPLE_CHOICE.equals(question.getQuestionType())) {
            return exact ? full(question) : unanswered();
        }
        if (correct.isEmpty() || right - wrong <= 0) {
            return new Result(exact, BigDecimal.ZERO.setScale(2));
        }
        BigDecimal score = question.getPoints().multiply(BigDecimal.valueOf(right - wrong))
                .divide(BigDecimal.valueOf(correct.size()), 2, RoundingMode.HALF_UP);
        return new Result(exact, score);
    }

    public static Result scoreShortText(Question question, String response) {
        List<String> accepted = question.getAcceptedAnswers();
        if (accepted == null || response == null) {
            return unanswered();
        }
        String normalized = normalize(response);
        boolean match = !normalized.isEmpty() && accepted.stream().map(AnswerScorer::normalize)
                .anyMatch(normalized::equals);
        return match ? full(question) : unanswered();
    }

    static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    private static Result full(Question question) {
        return new Result(true, question.getPoints().setScale(2, RoundingMode.HALF_UP));
    }
}
