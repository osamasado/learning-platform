import type { AssignmentQuestion, Attempt } from "../api/types";

/** A submitted or graded attempt. Scores, correctness and feedback only exist once it is graded. */
export function AttemptResult({
  attempt,
  questions,
  onOpenFile,
}: {
  attempt: Attempt;
  questions: AssignmentQuestion[];
  onOpenFile: (mediaAssetId: string) => void;
}) {
  const graded = attempt.status === "graded";

  return (
    <article className="attempt">
      <h3>
        Attempt {attempt.attemptNumber}{" "}
        <span className="badge">{graded ? "Graded" : "Waiting for grading"}</span>
      </h3>
      {attempt.submittedAt && (
        <p className="card-date">Submitted {new Date(attempt.submittedAt).toLocaleString()}</p>
      )}
      {graded && attempt.score !== null && (
        <p>
          <strong>
            Score {attempt.score} / {attempt.maxScore}
          </strong>
        </p>
      )}
      {graded && attempt.feedback && (
        <p>
          <strong>Teacher feedback:</strong> {attempt.feedback}
        </p>
      )}
      {!graded && <p>A teacher still has to grade your answers. Your result will appear here once it is done.</p>}

      <ol className="plain-list">
        {questions.map((question) => {
          const answer = attempt.answers.find((a) => a.questionId === question.id);
          const chosen = question.options.filter((o) => answer?.selectedOptionIds.includes(o.id));
          return (
            <li key={question.id}>
              <div>{question.prompt}</div>
              <div className="card-date">
                Your answer:{" "}
                {answer?.fileName && answer.mediaAssetId ? (
                  <button
                    type="button"
                    className="button button--secondary"
                    onClick={() => onOpenFile(answer.mediaAssetId!)}
                  >
                    Open {answer.fileName}
                  </button>
                ) : chosen.length > 0 ? (
                  chosen.map((o) => o.text).join(", ")
                ) : answer?.textResponse ? (
                  answer.textResponse
                ) : (
                  "No answer"
                )}
              </div>
              {graded && answer && answer.score !== null && (
                <div>
                  {answer.correct === true && <span className="badge">Correct</span>}
                  {answer.correct === false && <span className="badge badge--locked">Incorrect</span>}{" "}
                  {answer.score} / {question.points} points
                  {answer.feedback && (
                    <>
                      {" "}
                      · <em>{answer.feedback}</em>
                    </>
                  )}
                </div>
              )}
            </li>
          );
        })}
      </ol>
    </article>
  );
}
