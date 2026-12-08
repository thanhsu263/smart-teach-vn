import { useEffect, useSyncExternalStore } from 'react'

// Requests that want the paper plane loader. The loader itself is mounted once in App, so it keeps
// flying when the page that started the request goes away (login sends the teacher to the dashboard).

export type PlaneWait = { label: string; hint?: string }

const waits = new Map<symbol, PlaneWait>()
const listeners = new Set<() => void>()
let latest: PlaneWait | null = null

function emit() {
  latest = waits.size ? [...waits.values()].at(-1)! : null
  for (const listener of listeners) listener()
}

function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

/** The wait the loader should describe, or null when nothing is waiting. */
export function usePlaneWait() {
  return useSyncExternalStore(subscribe, () => latest)
}

/**
 * Shows the paper plane while `pending` is true, but only if it lasts more than 400 ms (the loader
 * waits that long). Without a hint, a note about the sleeping free server appears after 4 s.
 */
export function usePaperPlane(pending: boolean, label = 'Đang tải…', hint?: string) {
  useEffect(() => {
    if (!pending) return
    const key = Symbol()
    waits.set(key, { label, hint })
    emit()
    return () => {
      waits.delete(key)
      emit()
    }
  }, [pending, label, hint])
}
