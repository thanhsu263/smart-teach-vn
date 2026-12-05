import { api, problemOf, tooManyRequestsMessage } from '../lib/api'
import { fileForm } from '../lib/files'

export interface ChatMessage {
  role: 'user' | 'assistant'
  content: string
}

export interface Source {
  /** The [n] marker in the answer that points to this passage. */
  number: number
  title: string
  excerpt: string
}

export interface ChatAnswer {
  answer: string
  sources: Source[]
}

export interface KbDocument {
  id: number
  title: string
  charCount: number
  chunkCount: number
  createdAt: string
}

export interface Documents {
  /** False when the server has no embedding or answer provider configured. */
  enabled: boolean
  limit: number
  maxChars: number
  documents: KbDocument[]
}

/** The server keeps no chat history: the client sends the conversation, at most this many messages. */
const MAX_MESSAGES = 10
const MAX_MESSAGE_CHARS = 4000
export const MAX_QUESTION_CHARS = 1000
export const DOCUMENT_TYPES = '.txt,.md,.docx'

/**
 * The latest messages the server accepts: at most ten, starting with a question. Messages alternate
 * user / assistant, so dropping one more from the front when needed keeps that order.
 */
export function recentMessages(messages: ChatMessage[]): ChatMessage[] {
  let recent = messages.slice(-MAX_MESSAGES)
  if (recent[0]?.role === 'assistant') recent = recent.slice(1)
  return recent.map((m) => ({ ...m, content: m.content.slice(0, MAX_MESSAGE_CHARS) }))
}

export const ragKeys = {
  helpStatus: ['help', 'status'] as const,
  documents: ['documents'] as const,
}

export const ragApi = {
  helpStatus: async () => (await api.get<{ enabled: boolean }>('/api/public/help/status')).data,
  askHelp: async (messages: ChatMessage[]) =>
    (await api.post<ChatAnswer>('/api/public/help/chat', { messages: recentMessages(messages) })).data,
  documents: async () => (await api.get<Documents>('/api/documents')).data,
  addText: async (title: string, text: string) =>
    (await api.post<KbDocument>('/api/documents', { title, text })).data,
  addFile: async (file: File, title: string) =>
    (await api.post<KbDocument>('/api/documents', fileForm(file, title ? { title } : {}))).data,
  remove: async (id: number) => {
    await api.delete(`/api/documents/${id}`)
  },
  askDocuments: async (messages: ChatMessage[]) =>
    (await api.post<ChatAnswer>('/api/documents/chat', { messages: recentMessages(messages) })).data,
}

/** Vietnamese message for a failed question to either assistant. */
export function chatErrorMessage(error: unknown): string {
  const status = problemOf(error)?.status
  if (status === 429) return tooManyRequestsMessage(error) ?? 'Bạn hỏi quá nhanh, hãy thử lại sau một lát.'
  if (status === 503) return 'Trợ lý đang tạm nghỉ, vui lòng thử lại sau.'
  if (status === 403) return 'Hỏi đáp tài liệu cần gói Pro.'
  return 'Không gửi được câu hỏi, vui lòng thử lại.'
}

/** Vietnamese message for a document that could not be added. */
export function addErrorMessage(error: unknown, limits: Pick<Documents, 'limit' | 'maxChars'>): string {
  const problem = problemOf(error)
  const detail = problem?.detail ?? ''
  switch (problem?.status) {
    case 413:
      return `Tài liệu dài quá ${limits.maxChars.toLocaleString('vi-VN')} ký tự, hãy chia nhỏ ra.`
    case 409:
      return `Bạn chỉ lưu được ${limits.limit} tài liệu. Xoá bớt rồi thêm lại.`
    case 403:
      return 'Thêm tài liệu cần gói Pro.'
    case 429:
      return tooManyRequestsMessage(error) ?? 'Bạn thao tác quá nhanh, hãy thử lại sau.'
    case 503:
      return 'Trợ lý đang tạm nghỉ, vui lòng thử lại sau.'
    case 400:
      if (detail.startsWith('Upload a')) return 'Chỉ nhận file .txt, .md hoặc .docx, hoặc dán nội dung vào ô bên dưới.'
      if (detail.startsWith('The file is not UTF-8')) return 'File không phải chữ UTF-8. Hãy lưu lại dạng UTF-8 hoặc dán nội dung.'
      if (detail.startsWith('This is not a Word')) return 'Không đọc được file Word này. Hãy lưu lại dạng .docx.'
      if (detail.startsWith('The document has no text')) return 'Tài liệu không có chữ nào.'
      if (detail.startsWith('The title')) return 'Tên tài liệu dài từ 1 đến 200 ký tự.'
      return 'Tài liệu không hợp lệ.'
    default:
      return 'Không thêm được tài liệu, vui lòng thử lại.'
  }
}
