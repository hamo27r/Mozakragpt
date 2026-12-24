export type StudyTask = "tutor" | "summary" | "questions" | "exam_analysis";
export type StudyLanguage = "ar" | "en";

export interface StudyAssistantInput {
  task: StudyTask;
  language: StudyLanguage;
  sourceText: string;
  question?: string;
}

export function validateStudyAssistantInput(raw: unknown): StudyAssistantInput {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) {
    throw new Error("Request body must be an object.");
  }
  const data = raw as Record<string, unknown>;
  const task = data.task;
  const language = data.language;
  const sourceText = data.sourceText;
  const question = data.question;

  if (task !== "tutor" && task !== "summary" && task !== "questions" && task !== "exam_analysis") {
    throw new Error("Unsupported study task.");
  }
  if (language !== "ar" && language !== "en") {
    throw new Error("Choose Arabic or English.");
  }
  if (typeof sourceText !== "string" || sourceText.trim().length < 40 || sourceText.length > 50_000) {
    throw new Error("Source text must contain 40 to 50,000 characters.");
  }
  if (question !== undefined && (typeof question !== "string" || question.length > 4_000)) {
    throw new Error("Question must be no longer than 4,000 characters.");
  }
  if (task === "tutor" && (typeof question !== "string" || question.trim().length === 0)) {
    throw new Error("A question is required for tutor mode.");
  }
  return {
    task,
    language,
    sourceText: sourceText.trim(),
    question: typeof question === "string" ? question.trim() : undefined
  };
}
