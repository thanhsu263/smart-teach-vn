import type { CSSProperties } from 'react'
import sea from './journey/sea.svg?raw'

// Scenery for the whole landing page ("Hành trình bay" in docs/design/SMARTTEACH_UI_REDESIGN.md).
// Shapes and positions come from the Figma frame journey-overview, which is 1440 px wide. All of it
// is decoration: aria-hidden, painted behind the content, and moved only by CSS (landing.css).
//
// <main> is one stacking context. Every section paints its slice of the sky at z -20 and its clouds
// at z -10, so a cloud that drifts past the bottom of its section still shows over the next slice.
// The fixed sky (z -15) and the stage scenes (z -5) are in Stages.tsx.

type Spot = [x: number, top: number, width: number] // Figma x, % of the section height, px

type Scene = { sky: [top: string, bottom: string]; far?: Spot[]; mid?: Spot[] }

// Figma sections mapped to ours: teaching tools → features, organized classroom → teacher,
// how it works → why, library → how, better experience → audiences, plans → pricing.
const scenes = {
  features: {
    sky: ['#f5f8ff', '#eef3ff'],
    far: [[200, 29, 120], [1100, 82, 140]],
    mid: [[-50, 42, 240], [1240, 69, 230]],
  },
  teacher: { sky: ['#eef3ff', '#f4f8ff'], far: [[520, 43, 110]], mid: [[-70, 18, 280], [1230, 68, 250]] },
  why: { sky: ['#f4f8ff', '#ecf3ff'], far: [[980, 31, 130], [300, 87, 120]], mid: [[-40, 28, 220], [1260, 76, 240]] },
  how: { sky: ['#ecf3ff', '#d6e2fc'], mid: [[-60, 30, 250]] },
  night: { sky: ['#102b68', '#102b68'] },
  audiences: { sky: ['#dce6fb', '#f0f5ff'], far: [[1150, 75, 120]], mid: [[1250, 51, 240]] },
  pricing: { sky: ['#f0f5ff', '#f7f9ff'], far: [[420, 30, 130], [900, 81, 110]], mid: [[-60, 12, 260], [1250, 58, 230]] },
  faq: { sky: ['#f7f9ff', '#eef3ff'], far: [[250, 44, 120]], mid: [[-50, 9, 250], [1240, 67, 260]] },
  cta: { sky: ['#eef3ff', '#e3ecff'], far: [[1050, 20, 120]] },
} satisfies Record<string, Scene>

export type SceneName = keyof typeof scenes

/** Sky slice and cloud layers for one section. The section needs `relative`. */
export function SectionScene({ name }: { name: SceneName }) {
  const scene: Scene = scenes[name]
  const sky = { '--sky-top': scene.sky[0], '--sky-bottom': scene.sky[1] } as CSSProperties
  return (
    <div className="pointer-events-none" aria-hidden="true">
      <div className="lp-sky-slice absolute inset-0 -z-20" style={sky} />
      {scene.far && (
        <div className="lp-far absolute inset-0 -z-10 opacity-70">
          {scene.far.map((spot) => (
            <Cloud key={spot.join()} spot={spot} />
          ))}
        </div>
      )}
      {scene.mid && (
        <div className="lp-mid absolute inset-0 -z-10 hidden md:block">
          {scene.mid.map((spot) => (
            <Cloud key={spot.join()} spot={spot} />
          ))}
        </div>
      )}
    </div>
  )
}

/** Every cloud in the Figma file is this one shape, scaled. */
function Cloud({ spot: [x, top, width] }: { spot: Spot }) {
  return (
    <svg
      viewBox="0 0 120 62.5"
      fill="#fff"
      className="absolute h-auto"
      style={{ left: `${(x / 1440) * 100}%`, top: `${top}%`, width }}
    >
      <circle cx="24" cy="40" r="20.5" />
      <circle cx="48" cy="31" r="31" />
      <circle cx="75.5" cy="32.5" r="26.5" />
      <circle cx="98.5" cy="40" r="18" />
      <rect y="38.5" width="120" height="16" rx="8" />
    </svg>
  )
}

/** Cloud sea just below the hero (only its cloud tops cross the edge); the stats band sits on it.
 * First screen, so not lazy. Inline rather than an <img> so Chrome does not take this wide band as
 * the LCP element instead of the heading. */
export function CloudSea() {
  return (
    <div
      aria-hidden="true"
      className="lp-wide lp-band lp-sea pointer-events-none -z-10"
      dangerouslySetInnerHTML={{ __html: sea }}
    />
  )
}

/** Dusk interlude before the night section. Its scroll position drives the sky's change to night
 * (Stages.tsx, landing.css); the gradient here is only the fallback for browsers without that. */
export function DuskZone() {
  return (
    <div className="lp-dusk-zone relative h-[70svh]" aria-hidden="true">
      <div className="lp-dusk-sky absolute inset-0 -z-20" />
    </div>
  )
}

/** Dawn interlude after the night section, driving the sky back to day. */
export function DawnZone() {
  return (
    <div className="lp-dawn-zone relative h-[70svh]" aria-hidden="true">
      <div className="lp-dawn-sky absolute inset-0 -z-20" />
    </div>
  )
}
