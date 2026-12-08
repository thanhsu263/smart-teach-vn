import { useEffect, useRef, useState, type AnimationEvent } from 'react'
import { usePlaneWait, type PlaneWait } from './paper-plane'
import { ColdStartHint } from './states'
import './paper-plane.css'

// Frame loading-paper-plane-storyboard in Figma: the plane flies in from the left (enter), loops
// counter-clockwise while the request runs (loop), finishes the loop it is on and leaves to the
// right (exit), then the layer fades (fade). The CSS animations drive the steps: each one's
// animationend / animationiteration event moves to the next.
type Phase = 'off' | 'enter' | 'loop' | 'exit' | 'fade'

/** Mounted once in App; pages ask for it with usePaperPlane(pending). */
export function PaperPlaneLoader() {
  const wait = usePlaneWait()
  const pending = wait !== null
  const [phase, setPhase] = useState<Phase>('off')
  // Keep the last text on screen while the plane leaves.
  const [shown, setShown] = useState<PlaneWait | null>(null)
  if (wait && wait !== shown) setShown(wait)

  const pendingRef = useRef(pending)
  useEffect(() => {
    pendingRef.current = pending
  })

  // Requests that finish within 400 ms never show the loader.
  useEffect(() => {
    if (!pending || phase !== 'off') return
    const timer = setTimeout(() => setPhase('enter'), 400)
    return () => clearTimeout(timer)
  }, [pending, phase])

  // With reduced motion the plane does not fly a loop to finish, so it leaves as soon as the wait ends.
  if (phase === 'loop' && !pending && matchMedia('(prefers-reduced-motion: reduce)').matches) setPhase('exit')

  if (phase === 'off') return null

  const onEnd = (e: AnimationEvent) => {
    if (e.animationName === 'pp-enter') setPhase(pendingRef.current ? 'loop' : 'exit')
    else if (e.animationName === 'pp-exit') setPhase('fade')
    else if (e.animationName === 'pp-fade-out') setPhase('off')
  }
  const onIteration = (e: AnimationEvent) => {
    if (e.animationName === 'pp-loop' && !pendingRef.current) setPhase('exit')
  }

  return (
    <div role="status" className="pp-overlay" data-phase={phase} onAnimationEnd={onEnd} onAnimationIteration={onIteration}>
      <div className="pp-orbit" aria-hidden="true">
        {/* The dashed 3/4 loop turns with the plane, so it always trails behind it. */}
        <div className="pp-arc-spin">
          <svg className="pp-arc" viewBox="-46 -46 92 92">
            <path d="M0 44A44 44 0 1 1 44 0" />
          </svg>
        </div>
        <div className="pp-fly">
          <svg className="pp-trail">
            <line x1="0" y1="2" x2="100%" y2="2" />
          </svg>
          <div className="pp-spin">
            <svg className="pp-plane" viewBox="0 0 160 150">
              <path d="M158.4 0 0 64.8l57.6 23.4Z" fill="#7fa2f7" />
              <path d="M158.4 0 57.6 88.2 72 147.6Z" fill="#2259ed" />
              <path d="M158.4 0 72 147.6l19.8-43.2Z" fill="#102b68" />
              <path d="m158.4 0-66.6 104.4 45 18Z" fill="#eef3ff" />
            </svg>
          </div>
        </div>
      </div>
      {/* Below the loop, out of the flow, so the sleeping-server note can appear without moving it. */}
      <div className="pp-text">
        <p className="font-semibold text-ink">{shown?.label}</p>
        {shown?.hint ? <p className="max-w-xs text-sm text-ink-muted">{shown.hint}</p> : <ColdStartHint />}
      </div>
    </div>
  )
}
