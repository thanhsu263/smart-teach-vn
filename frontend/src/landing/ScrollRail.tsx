import { useEffect, useRef } from 'react'

// Frame scroll-rail-paper-plane in Figma: a paper plane sticker rides a dashed wavy line down the
// right edge as the page scrolls, and lands at the bottom at the end. Decoration only: desktop
// (≥ 1024 px), no pointer events, moved by transform and opacity.
//
// The plane follows a spring (stiffness 120, damping 24) towards the scroll progress, so it glides
// instead of jumping with each wheel step. The spring is a few lines here instead of a motion library.

const X = 40 // 100vw − 56 px, inside the 96 px wide layer
const TOP = 250
const BOTTOM_GAP = 110 // stays above the back-to-top button
const AMPLITUDE = 16
const PERIODS = 2
const NOSE = 46 // the sticker's nose points 46° above the x axis

const clamp = (value: number, min: number, max: number) => Math.min(max, Math.max(min, value))

function wave(height: number) {
  const bottom = Math.max(TOP + 100, height - BOTTOM_GAP)
  const points = []
  for (let i = 0; i <= 64; i++) {
    const y = TOP + ((bottom - TOP) * i) / 64
    const x = X + AMPLITUDE * Math.sin((2 * Math.PI * PERIODS * i) / 64)
    points.push(`${x.toFixed(1)} ${y.toFixed(1)}`)
  }
  return `M${points.join('L')}`
}

export function ScrollRail() {
  const layerRef = useRef<HTMLDivElement>(null)
  const pathRef = useRef<SVGPathElement>(null)
  const planeRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const desktop = matchMedia('(min-width: 1024px)')
    const reduce = matchMedia('(prefers-reduced-motion: reduce)')
    const layer = layerRef.current!
    const path = pathRef.current!
    const plane = planeRef.current!

    let target = 0
    let position = 0
    let velocity = 0
    let last = 0
    let frame = 0
    let length = 0

    const progress = () => {
      const max = document.documentElement.scrollHeight - innerHeight
      return max > 0 ? clamp(scrollY / max, 0, 1) : 0
    }

    const place = (p: number) => {
      const at = clamp(p, 0, 1) * length
      const a = path.getPointAtLength(Math.max(0, at - 0.5))
      const b = path.getPointAtLength(Math.min(length, at + 0.5))
      const heading = (Math.atan2(b.y - a.y, b.x - a.x) * 180) / Math.PI
      const point = path.getPointAtLength(at)
      // Banks up to 8° in the bends, which are where the wave is furthest from its middle.
      const bank = reduce.matches ? 0 : (-8 * (point.x - X)) / AMPLITUDE
      plane.style.transform = `translate(${point.x.toFixed(1)}px, ${point.y.toFixed(1)}px)`
      plane.style.setProperty('--lp-rail-turn', `${(heading + NOSE + bank).toFixed(1)}deg`)
      // The line fades in between 8% and 15% of the page.
      path.style.opacity = String(clamp((p - 0.08) / 0.07, 0, 1))
      plane.dataset.shown = String(target >= 0.08)
    }

    const step = (now: number) => {
      const dt = Math.min(0.05, (now - last) / 1000)
      last = now
      velocity += (120 * (target - position) - 24 * velocity) * dt
      position += velocity * dt
      if (Math.abs(target - position) < 1e-4 && Math.abs(velocity) < 1e-3) {
        position = target
        velocity = 0
        frame = 0
      } else {
        frame = requestAnimationFrame(step)
      }
      place(position)
    }

    const onScroll = () => {
      target = progress()
      // Reduced motion: the plane waits, still, at the top of the rail.
      if (reduce.matches) return place(0)
      if (!frame) {
        last = performance.now()
        frame = requestAnimationFrame(step)
      }
    }

    const layout = () => {
      path.setAttribute('d', wave(layer.clientHeight))
      length = path.getTotalLength()
      target = progress()
      position = reduce.matches ? 0 : target
      velocity = 0
      place(position)
    }

    const start = () => {
      if (!desktop.matches) return
      layout()
      addEventListener('scroll', onScroll, { passive: true })
      addEventListener('resize', layout)
    }
    const stop = () => {
      cancelAnimationFrame(frame)
      frame = 0
      removeEventListener('scroll', onScroll)
      removeEventListener('resize', layout)
    }
    const restart = () => {
      stop()
      start()
    }

    start()
    desktop.addEventListener('change', restart)
    reduce.addEventListener('change', restart)
    return () => {
      stop()
      desktop.removeEventListener('change', restart)
      reduce.removeEventListener('change', restart)
    }
  }, [])

  return (
    <div ref={layerRef} className="lp-rail" aria-hidden="true">
      <svg className="lp-rail-line">
        <path ref={pathRef} />
      </svg>
      <div ref={planeRef} className="lp-rail-plane" data-shown="false">
        <div className="lp-rail-pop">
          <svg viewBox="0 0 170 160" className="lp-rail-shadow">
            <path d={DECAL} fill="#102b68" stroke="#102b68" />
          </svg>
          <svg viewBox="0 0 170 160" className="lp-rail-sticker">
            <path d={DECAL} fill="#fff" stroke="#fff" />
            <path d="M159.8 10.2 10.2 71.4l54.4 22.1Z" fill="#7fa2f7" />
            <path d="m159.8 10.2-95.2 83.3 13.6 56.1Z" fill="#2259ed" />
            <path d="m159.8 10.2-81.6 139.4 18.7-40.8Z" fill="#102b68" />
            <path d="m159.8 10.2-62.9 98.6 42.5 17Z" fill="#c9d8ff" />
          </svg>
        </div>
      </div>
    </div>
  )
}

// Outline of the plane; drawn with a thick round stroke it makes the white decal edge and the shadow.
const DECAL = 'M159.8 10.2 10.2 71.4l54.4 22.1 13.6 56.1 18.7-40.8 42.5 17Z'
