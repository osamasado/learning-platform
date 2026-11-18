import { useState } from "react";
import { ApiError } from "../api/client";
import { studentApi } from "../api/student";
import type { AnswerInput, AssignmentQuestion, Attempt } from "../api/types";
import { ErrorState } from "../components/RequestState";
import { QuestionField, type Draft } from "./QuestionField";

function initialDrafts(attempt: Attempt, questions: AssignmentQuestion[]): Record<string, Draft> {
  const drafts: Record<string, Draft> = {};
  for (const question of questions) {
    const answer = attempt.answers.find((a) => a.questionId === question.id);
    drafts[question.id] = { selected: answer?.selectedOptionIds ?? [], text: answer?.textResponse ?? "" };
  }
  return drafts;
}

function message(err: unknown): string {
  return err instanceof ApiError ? err.message : "Something went wrong. Please try again.";
}

/** The open attempt: answer, save, upload files and submit (with an explicit confirmation step). */
export function AttemptForm({
  initial,
  questions,
  onSubmitted,
  onOpenFile,
}: {
  initial: Attempt;
  questions: AssignmentQuestion[];
  onSubmitted: () => void;
  onOpenFile: (mediaAssetId: string) => void;
}) {
  const [attempt, setAttempt] = useState(initial);
  const [drafts, setDrafts] = useState(() => initialDrafts(initial, questions));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [confirming, setConfirming] = useState(false);

  function toInputs(): AnswerInput[] {
    return questions
      .filter((q) => q.questionType !== "file_upload" && q.questionType !== "audio_upload")
      .map((q) =>
        q.questionType === "short_text"
          ? { questionId: q.id, textResponse: drafts[q.id].text }
          : { questionId: q.id, selectedOptionIds: drafts[q.id].selected },
      );
  }

  async function run(action: () => Promise<void>) {
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      await action();
    } catch (err) {
      setError(message(err));
    } finally {
      setBusy(false);
    }
  }

  const save = () =>
    run(async () => {
      setAttempt(await studentApi.saveAnswers(attempt.id, toInputs()));
      setNotice("Answers saved.");
    });

  const submit = () =>
    run(async () => {
      await studentApi.saveAnswers(attempt.id, toInputs());
      await studentApi.submitAttempt(attempt.id);
      onSubmitted();
    });

  return (
    <form
      className="form"
      onSubmit={(event) => {
        event.preventDefault();
        void save();
      }}
    >
      <h3>Attempt {attempt.attemptNumber}</h3>
      {questions.map((question, index) => (
        <QuestionField
          key={question.id}
          question={question}
          number={index + 1}
          draft={drafts[question.id]}
          saved={attempt.answers.find((a) => a.questionId === question.id)}
          disabled={busy}
          onChange={(draft) => setDrafts((current) => ({ ...current, [question.id]: draft }))}
          onUpload={(file) =>
            run(async () => setAttempt(await studentApi.uploadAnswerFile(attempt.id, question.id, file)))
          }
          onRemoveFile={() => run(async () => setAttempt(await studentApi.removeAnswerFile(attempt.id, question.id)))}
          onOpenFile={onOpenFile}
        />
      ))}

      {error && <ErrorState message={error} />}
      {notice && <p role="status">{notice}</p>}

      {!confirming ? (
        <div className="form-actions">
          <button type="submit" className="button button--secondary" disabled={busy}>
            Save answers
          </button>{" "}
          <button type="button" className="button button--primary" disabled={busy} onClick={() => setConfirming(true)}>
            Submit attempt
          </button>
        </div>
      ) : (
        <div role="alertdialog" aria-labelledby="confirm-title" className="confirm-box">
          <p id="confirm-title">
            Submit this attempt? You cannot change your answers after submitting, and it uses one of your attempts.
          </p>
          <button type="button" className="button button--primary" disabled={busy} onClick={() => void submit()}>
            {busy ? "Submitting…" : "Yes, submit"}
          </button>{" "}
          <button type="button" className="button button--secondary" disabled={busy} onClick={() => setConfirming(false)}>
            Keep working
          </button>
        </div>
      )}
    </form>
  );
}
