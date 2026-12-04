export type Role = 'TEACHER' | 'ADMIN'

export interface User {
  id: number
  email: string
  fullName: string
  role: Role
  /** Assignment reminder and summary mails; password reset mails are always sent. */
  emailNotifications: boolean
  /** End of the paid plan; null if never bought or removed. */
  proUntil: string | null
  /** Pro right now; admins always are. */
  pro: boolean
}

export interface AuthResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
  user: User
}

/** RFC 9457 error body returned by the backend. */
export interface ProblemDetail {
  status: number
  detail?: string
  errors?: Record<string, string>
  /** Only on a refused file import: every wrong row, nothing was saved. */
  rowErrors?: RowError[]
}

/** One problem in an imported file; row is the spreadsheet row number the teacher sees. */
export interface RowError {
  row: number
  field: string
  message: string
}

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface ClassItem {
  id: number
  name: string
  studentCount: number
  createdAt: string
}

export interface Student {
  id: number
  name: string
  position: number
  codeHint: string
  createdAt: string
}

/** Only returned right after a code is created; the plain code cannot be fetched again. */
export interface StudentCode {
  id: number
  name: string
  position: number
  accessCode: string
  codeHint: string
}

/** essay is graded by hand by the teacher; it is not used in live rooms. */
export type QuestionKind = 'single' | 'true_false' | 'multi' | 'short_text' | 'essay'

export interface QuizSummary {
  id: number
  title: string
  questionCount: number
  createdAt: string
  updatedAt: string
}

export interface QuizOption {
  label: string
  correct: boolean
}

export interface Question {
  position: number
  kind: QuestionKind
  prompt: string
  timeLimitSeconds: number
  ignoreDiacritics: boolean
  options: QuizOption[]
  acceptedAnswers: string[]
  tags: string[]
}

export interface Quiz {
  /** Optimistic locking: sent back on update so a stale save gets 409. */
  version: number
  id: number
  title: string
  createdAt: string
  updatedAt: string
  questions: Question[]
}

/** GET /api/question-bank: a question of one of my quizzes, to copy into another. */
export interface BankQuestion {
  id: number
  quizId: number
  quizTitle: string
  question: Question
}

export interface TagCount {
  tag: string
  questionCount: number
}

/** Body of POST/PUT /api/quizzes. Positions come from the array order. */
export interface QuizPayload {
  title: string
  questions: Omit<Question, 'position'>[]
}

/** POST /api/quizzes/import: the questions found; quizId is null on a dry run. */
export interface QuizImport {
  dryRun: boolean
  title: string
  questions: QuizPayload['questions']
  quizId: number | null
}

/** POST /api/classes/{id}/students/import: students is empty on a dry run. */
export interface StudentImport {
  dryRun: boolean
  names: string[]
  students: StudentCode[]
}

export type AssignmentStatus ='draft' | 'published' | 'closed'
export type RevealPolicy = 'immediate' | 'after_close'
/** pending_review: handed in, waiting for the teacher to grade the essays. */
export type AttemptStatus = 'in_progress' | 'pending_review' | 'submitted' | 'invalidated'

export interface AssignmentSummary {
  id: number
  classId: number
  className: string
  title: string
  publicCode: string
  status: AssignmentStatus
  opensAt: string | null
  dueAt: string | null
  createdAt: string
}

export interface Assignment {
  version: number
  id: number
  classId: number
  className: string | null
  quizId: number | null
  title: string
  description: string
  publicCode: string
  opensAt: string | null
  dueAt: string | null
  revealPolicy: RevealPolicy
  /** Minutes each student has from their start; null = no limit. */
  timeLimitMinutes: number | null
  status: AssignmentStatus
  /** Null until published: the questions are copied from the quiz at that moment. */
  questionCount: number | null
  createdAt: string
  updatedAt: string
  closedAt: string | null
}

export interface AssignmentPayload {
  classId: number
  quizId: number
  title: string
  description: string
  opensAt: string | null
  dueAt: string | null
  revealPolicy: RevealPolicy
  timeLimitMinutes: number | null
}

export interface Analytics {
  studentCount: number
  /** Every handed-in attempt; pendingReviewCount of them still wait for essay grading. */
  submittedCount: number
  pendingReviewCount: number
  inProgressCount: number
  /** From graded attempts only. */
  averageScore: number | null
  questions: { position: number; prompt: string; answered: number; correct: number; correctRate: number | null }[]
  students: {
    studentId: number
    /** Opens the attempt for grading; null when not started. */
    attemptId: number | null
    name: string
    status: 'not_started' | AttemptStatus
    score: number | null
    correctCount: number | null
    submittedAt: string | null
    /** Times the student left the tab; null when not started. Never used in the score. */
    tabLeaves: number | null
  }[]
}

/** Item analysis; discrimination is null while fewer than minSubmissions attempts are submitted. */
export interface QuestionStats {
  submittedCount: number
  minSubmissions: number
  groupSize: number
  questions: {
    position: number
    kind: QuestionKind
    prompt: string
    correct: number
    correctRate: number | null
    discrimination: number | null
    mostCommonWrongAnswer: { answer: string; count: number } | null
    tooHard: boolean
    lowDiscrimination: boolean
  }[]
}

/** single/true_false: option id; multi: list of ids; short_text and essay: text. */
export type AnswerValue = number | number[] | string

export interface AttemptView {
  attemptId: number
  assignmentTitle: string
  description: string
  studentName: string
  status: AttemptStatus
  open: boolean
  dueAt: string | null
  revealPolicy: RevealPolicy
  timeLimitMinutes: number | null
  /** When the server stops taking answers; null without a time limit. */
  timeUpAt: string | null
  /** The server clock when this was sent, so the countdown does not trust the device clock. */
  serverTime: string
  /** In this attempt's shuffled order; answers are keyed by position and refer to option ids. */
  questions: { position: number; kind: QuestionKind; prompt: string; options: { id: number; label: string }[] }[]
  answers: Record<string, AnswerValue>
  /** False when the server has no bucket: the essay can still be typed. */
  fileUploadEnabled: boolean
  files: AttemptFile[]
}

/** A checked file attached to the essay at `position`. */
export interface AttemptFile {
  id: number
  position: number
  fileName: string
  contentType: string
  sizeBytes: number
}

/** PUT the file to uploadUrl with the same Content-Type, then call .../complete. */
export interface UploadTicket {
  fileId: number
  uploadUrl: string
  expiresAt: string
}

export interface AttemptResult {
  attemptId: number
  assignmentTitle: string
  studentName: string
  status: AttemptStatus
  submittedAt: string | null
  /** False when the reveal policy hides the score until the assignment ends. */
  revealed: boolean
  score: number | null
  correctCount: number | null
  questionTotal: number | null
  questions: {
    position: number
    kind: QuestionKind
    prompt: string
    options: QuizOption[]
    acceptedAnswers: string[]
    answer: AnswerValue | null
    correct: boolean
    /** The teacher's comment on an essay. */
    feedback: string | null
  }[]
}

/** A handed-in attempt as the teacher grades it; `correct` is null for an essay not graded yet. */
export interface AttemptReview {
  attemptId: number
  assignmentId: number
  studentName: string
  status: AttemptStatus
  submittedAt: string | null
  score: number | null
  correctCount: number | null
  questionTotal: number | null
  tabLeaves: number
  questions: {
    position: number
    kind: QuestionKind
    prompt: string
    options: QuizOption[]
    acceptedAnswers: string[]
    answer: AnswerValue | null
    correct: boolean | null
    feedback: string | null
    /** downloadUrl expires after a few minutes; null when the server has no bucket. */
    files: { id: number; fileName: string; contentType: string; sizeBytes: number; downloadUrl: string | null }[]
  }[]
}

export type LiveStatus = 'lobby' | 'question' | 'reveal' | 'ended'

/** Pushed to /topic/live/{pin} after every change; `version` only grows. */
export interface LiveState {
  pin: string
  quizTitle: string
  status: LiveStatus
  version: number
  serverTime: string
  questionCount: number
  question: LiveQuestion | null
  answeredCount: number
  players: LivePlayer[]
}

export interface LiveQuestion {
  position: number
  kind: QuestionKind
  prompt: string
  timeLimitSeconds: number
  endsAt: string
  options: string[]
  /** Only in the reveal phase. */
  reveal: {
    correctOptions: number[]
    acceptedAnswers: string[]
    optionCounts: number[]
    correctCount: number
  } | null
}

export interface LivePlayer {
  id: number
  nickname: string
  score: number
  rank: number
  /** Points won on the current question, only in the reveal phase; null if the player did not answer. */
  lastPoints: number | null
}

export interface LiveJoin {
  playerId: number
  nickname: string
  token: string
}

export interface LiveMe {
  id: number
  nickname: string
  score: number
  answered: boolean
}

export interface KeepAliveStatus {
  enabled: boolean
  /** null when the backend has no public URL to ping (local dev). */
  targetUrl: string | null
  intervalMinutes: number
  lastPingAt: string | null
  lastPingOk: boolean | null
}

export type GenerationStatus = 'queued' | 'running' | 'done' | 'failed'

/** A draft the AI wrote that failed the same checks as a teacher's own question. */
export interface RejectedQuestion {
  index: number
  prompt: string | null
  reasons: string[]
}

/** GET /api/ai/generations/{id}: drafts only; nothing is saved until the teacher saves a quiz. */
export interface Generation {
  id: number
  status: GenerationStatus
  sourceKind: 'text' | 'pdf'
  questionCount: number
  questions: QuizPayload['questions']
  rejected: RejectedQuestion[]
  error: string | null
  createdAt: string
  finishedAt: string | null
}

export interface AiQuota {
  enabled: boolean
  used: number
  limit: number
}
