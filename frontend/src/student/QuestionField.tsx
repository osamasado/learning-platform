import { useId } from "react";
import type { AssignmentQuestion, AttemptAnswer } from "../api/types";

export interface Draft {
  selected: string[];
  text: string;
}

const ACCEPT: Record<string, string> = {
  file_upload: ".pdf,.png,.jpg,.jpeg",
  audio_upload: ".mp3,.wav,.ogg",
};

const ACCEPT_HINT: Record<string, string> = {
  file_upload: "PDF, PNG or JPG",
  audio_upload: "MP3, WAV or OGG",
};

interface Props {
  question: AssignmentQuestion;
  number: number;
  draft: Draft;
  saved: AttemptAnswer | undefined;
  disabled: boolean;
  onChange: (draft: Draft) => void;
  onUpload: (file: File) => void;
  onRemoveFile: () => void;
  onOpenFile: (mediaAssetId: string) => void;
}

/** One question of an open attempt. Choice and text answers are drafts; files are uploaded straight away. */
export function QuestionField({
  question,
  number,
  draft,
  saved,
  disabled,
  onChange,
  onUpload,
  onRemoveFile,
  onOpenFile,
}: Props) {
  const id = useId();
  const type = question.questionType;
  const legend = (
    <>
      <span className="question__number">{number}.</span> {question.prompt}{" "}
      <span className="card-date">({question.points} {question.points === 1 ? "point" : "points"})</span>
    </>
  );

  if (type === "single_choice" || type === "true_false" || type === "multiple_choice") {
    const multiple = type === "multiple_choice";
    return (
      <fieldset className="question" disabled={disabled}>
        <legend>{legend}</legend>
        {multiple && <p className="card-date">Select all that apply.</p>}
        {question.options.map((option) => {
          const checked = draft.selected.includes(option.id);
          return (
            <label key={option.id} className="question__option">
              <input
                type={multiple ? "checkbox" : "radio"}
                name={id}
                checked={checked}
                onChange={() =>
                  onChange({
                    ...draft,
                    selected: multiple
                      ? checked
                        ? draft.selected.filter((s) => s !== option.id)
                        : [...draft.selected, option.id]
                      : [option.id],
                  })
                }
              />{" "}
              {option.text}
            </label>
          );
        })}
      </fieldset>
    );
  }

  if (type === "short_text") {
    return (
      <div className="question form-field">
        <label htmlFor={id}>{legend}</label>
        <input
          id={id}
          type="text"
          value={draft.text}
          maxLength={5000}
          disabled={disabled}
          onChange={(event) => onChange({ ...draft, text: event.target.value })}
        />
      </div>
    );
  }

  // file_upload and audio_upload
  return (
    <div className="question form-field">
      <label htmlFor={id}>{legend}</label>
      {saved?.fileName && saved.mediaAssetId ? (
        <p>
          Uploaded: <strong>{saved.fileName}</strong>{" "}
          <button type="button" className="button button--secondary" onClick={() => onOpenFile(saved.mediaAssetId!)}>
            Open
          </button>{" "}
          {!disabled && (
            <button type="button" className="button button--secondary" onClick={onRemoveFile}>
              Remove
            </button>
          )}
        </p>
      ) : (
        <p className="card-date">No file uploaded yet.</p>
      )}
      {!disabled && (
        <>
          <input
            id={id}
            type="file"
            accept={ACCEPT[type]}
            onChange={(event) => {
              const file = event.target.files?.[0];
              if (file) onUpload(file);
              event.target.value = ""; // allow choosing the same file again
            }}
          />
          <span className="card-date">
            {" "}
            {ACCEPT_HINT[type]}, uploading again replaces the file. A teacher grades this question.
          </span>
        </>
      )}
    </div>
  );
}
