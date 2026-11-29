import axios from 'axios'

/** Same limit as the backend (spring.servlet.multipart.max-file-size), checked here to fail fast. */
export const MAX_FILE_BYTES = 2 * 1024 * 1024

/** Templates live in docs/templates of the public repository, so they stay in one place. */
const TEMPLATE_BASE = 'https://github.com/thanhsu263/smart-teach-vn/raw/main/docs/templates/'

export const templateUrl = (name: string) => TEMPLATE_BASE + encodeURIComponent(name)

/** Wraps one file in the multipart body the import endpoints expect ("file" part). */
export function fileForm(file: File, fields: Record<string, string> = {}) {
  const form = new FormData()
  form.append('file', file)
  for (const [key, value] of Object.entries(fields)) form.append(key, value)
  return form
}

/** Saves a downloaded blob under the given name. */
export function saveBlob(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = fileName
  a.click()
  URL.revokeObjectURL(url)
}

/** Characters Windows does not allow in file names, so the download keeps the assignment title. */
export const safeFileName = (title: string) =>
  title.replace(/[\\/:*?"<>|]+/g, ' ').replace(/\s+/g, ' ').trim() || 'ket-qua'

/**
 * With responseType 'blob' an error body is a Blob too; read it back as JSON so problemOf() works.
 */
export async function readBlobError(error: unknown) {
  if (axios.isAxiosError(error) && error.response?.data instanceof Blob) {
    try {
      error.response.data = JSON.parse(await error.response.data.text())
    } catch {
      // Not JSON (e.g. a proxy page): keep the generic message.
    }
  }
  return error
}
