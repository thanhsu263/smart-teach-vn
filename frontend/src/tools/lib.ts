import { useEffect, useState } from 'react'

/**
 * useState that survives a reload. Free tools keep everything on this device: nothing is sent to the
 * server, so a teacher can use them without an account.
 */
export function useStoredState<T>(key: string, initial: T) {
  const storageKey = `smartteach.tools.${key}`
  const [value, setValue] = useState<T>(() => {
    try {
      const saved = localStorage.getItem(storageKey)
      return saved === null ? initial : (JSON.parse(saved) as T)
    } catch {
      return initial
    }
  })

  useEffect(() => {
    try {
      localStorage.setItem(storageKey, JSON.stringify(value))
    } catch {
      // Private mode or a full storage: the tool still works, it just forgets on reload.
    }
  }, [storageKey, value])

  return [value, setValue] as const
}

/** One list of names shared by the spinner, the groups and the seating chart. */
export function useNames() {
  const [text, setText] = useStoredState('names', '')
  const names = text
    .split('\n')
    .map((name) => name.trim())
    .filter(Boolean)
  return { text, setText, names }
}

export function prefersReducedMotion() {
  return window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false
}

/** Fisher–Yates: every order is equally likely, unlike sort(() => Math.random() - 0.5). */
export function shuffled<T>(items: readonly T[]): T[] {
  const copy = [...items]
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    ;[copy[i], copy[j]] = [copy[j], copy[i]]
  }
  return copy
}

/** A short beep through Web Audio, so no sound file has to be downloaded. */
export function beep(times = 3) {
  const AudioCtx = window.AudioContext
  if (!AudioCtx) return
  const ctx = new AudioCtx()
  for (let i = 0; i < times; i++) {
    const osc = ctx.createOscillator()
    const gain = ctx.createGain()
    osc.frequency.value = 880
    gain.gain.value = 0.2
    osc.connect(gain).connect(ctx.destination)
    const start = ctx.currentTime + i * 0.4
    osc.start(start)
    osc.stop(start + 0.25)
  }
  setTimeout(() => void ctx.close(), times * 400 + 300)
}
