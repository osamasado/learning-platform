package com.learningplatform.backend.assignment;

public final class QuestionType {

    public static final String SINGLE_CHOICE = "single_choice";
    public static final String MULTIPLE_CHOICE = "multiple_choice";
    public static final String TRUE_FALSE = "true_false";
    public static final String SHORT_TEXT = "short_text";

    /** Answered by uploading a document or image; always graded by a teacher. */
    public static final String FILE_UPLOAD = "file_upload";
    /** Answered by uploading an audio recording; always graded by a teacher. */
    public static final String AUDIO_UPLOAD = "audio_upload";

    public static boolean isUpload(String questionType) {
        return FILE_UPLOAD.equals(questionType) || AUDIO_UPLOAD.equals(questionType);
    }

    private QuestionType() {
    }
}
