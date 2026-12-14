import type { CSSProperties } from 'react'
import sea from './journey/sea.svg?raw'

// Scenery for the whole landing page ("Hành trình bay" in docs/design/SMARTTEACH_UI_REDESIGN.md).
// Shapes and positions come from the Figma frame journey-overview, which is 1440 px wide. All of it
// is decoration: aria-hidden, painted behind the content, and moved only by CSS (landing.css).
//
// <main> is one stacking context. Every section paints its slice of the sky at z -20 and its clouds
// at z -10, so a cloud that drifts past the bottom of its section still shows over the next slice.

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
      {name === 'night' && <NightSky />}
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

// Night sky dots from Figma: cx, cy, r, opacity in a 1440×581 box.
const dots =
  '40,514,1.5,.47 1032,312,1.5,.76 1067,317.5,2,.7 1151,161,1.5,.74 989.5,63,2,.61 1294.5,455,1,.63 1295.5,393,2,.67 ' +
  '1280.5,507.5,1.5,.53 1178.5,208,1,.51 622.5,188.5,2.5,.66 1032,491.5,1,.5 802.5,299.5,1.5,.46 1276,63.5,1.5,.54 ' +
  '943.5,515.5,1.5,.44 591.5,182.5,1.5,.58 492.5,311.5,2,.48 1273,273,2.5,.7 902.5,303.5,1.5,.73 1318,241.5,2,.49 ' +
  '838,217.5,1.5,.57 1121,491.5,1,.8 145.5,246.5,1,.39 1395,149.5,2,.43 661.5,343.5,1,.86 1243,498,2.5,.85 1075,178,1,.49 ' +
  '143.5,36,2,.48 1048,289.5,2,.48 1239.5,157.5,1.5,.84 201,289.5,1,.85 906,514.5,1,.85 296,538.5,2,.72 402,151,1,.66 ' +
  '111,435,2,.74 717.5,52,1,.86 218,392.5,2.5,.37 1241,483,2.5,.87 1080,253,1,.75 1240,242,1,.57 1246.5,325.5,1.5,.69 ' +
  '1039.5,209,2,.58 310,197,2.5,.9 900,488.5,2.5,.46 917.5,105.5,1.5,.66 1089,527,1.5,.45 647.5,121.5,2,.64'

// Four-point stars: [cx, cy, half size]. The one next to the moon is drawn with it.
const moonStar = [640, 105, 9]
const stars = [
  [1380, 205, 7],
  [560, 485, 6],
  [60, 125, 7],
  [1240, 515, 8],
]

function star([x, y, s]: number[]) {
  const k = s * 0.55
  return `M${x} ${y - s}C${x + s * 0.11} ${y - k} ${x + k} ${y - s * 0.11} ${x + s} ${y}C${x + k} ${y + s * 0.11} ${x + s * 0.11} ${y + k} ${x} ${y + s}C${x - s * 0.11} ${y + k} ${x - k} ${y + s * 0.11} ${x - s} ${y}C${x - k} ${y - s * 0.11} ${x - s * 0.11} ${y - k} ${x} ${y - s}Z`
}

function NightSky() {
  return (
    <svg
      viewBox="0 0 1440 581"
      preserveAspectRatio="xMidYMid slice"
      className="lp-far absolute inset-0 -z-10 size-full"
      fill="#fff"
    >
      {dots.split(' ').map((dot) => {
        const [cx, cy, r, opacity] = dot.split(',')
        return <circle key={dot} cx={cx} cy={cy} r={r} opacity={opacity} />
      })}
      <path opacity="0.85" d={stars.map(star).join('')} />
      {/* Crescent moon: a pale disc with a night-coloured disc over it. Phones only see the middle of
          the sky, where the moon and its star would sit behind the heading, so they are hidden there. */}
      <g className="max-md:hidden">
        <path opacity="0.85" d={star(moonStar)} />
        <circle cx="700" cy="105" r="26" fill="#f0f5ff" />
        <circle cx="712" cy="97" r="23" fill="#102b68" />
      </g>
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

/** 120 px of dusk before the night section: light sky turning navy, three rows of cloud. */
export function DuskZone() {
  return (
    <div className="relative h-20 md:h-30" aria-hidden="true">
      <div className="lp-dusk-sky absolute inset-0 -z-20" />
      <img src="/journey/dusk.svg" alt="" loading="lazy" className="lp-wide lp-band lp-dusk pointer-events-none -z-10" />
    </div>
  )
}

/** 160 px of second dawn after the night section: navy clouds hanging down, sky getting light. */
export function DawnZone() {
  return (
    <div className="relative h-25 md:h-40" aria-hidden="true">
      <div className="lp-dawn-sky absolute inset-0 -z-20" />
      <img src="/journey/dawn.svg" alt="" loading="lazy" className="lp-wide lp-band lp-dawn pointer-events-none -z-10" />
    </div>
  )
}

// Four ranges, back to front. --lp-rise is how many steps (20 px, 10 px on phones) a range starts
// below its place; they all settle as the footer comes into view.
const ranges = [
  { fill: '#c9d8ff', rise: 3, d: 'M-20 270L0 130L160 40L300 110L470 10L620 100L780 0L940 90L1100 10L1260 100L1440 30L1460 270Z' },
  { fill: '#7fa2f7', rise: 2, d: 'M-20 270L0 170L220 90L400 160L600 70L820 160L1000 80L1200 160L1440 100L1460 270Z' },
  { fill: '#2f55c8', rise: 1, d: 'M-20 270L0 210L180 150L360 210L560 140L760 210L980 150L1180 215L1440 160L1460 270Z' },
  { fill: '#102b68', rise: 0, d: 'M-20 240L0 230L260 190L520 230L800 185L1080 230L1440 195L1460 240V275H-20Z' },
]

/** Mountains behind the bottom of the final call to action; the last range is the footer's navy. */
export function Mountains() {
  return (
    <svg
      viewBox="0 0 1440 275"
      preserveAspectRatio="none"
      aria-hidden="true"
      className="lp-wide lp-mountains pointer-events-none bottom-0 -z-10"
    >
      {ranges.map((range) => (
        <path
          key={range.fill}
          className="lp-range"
          style={{ '--lp-rise': range.rise } as CSSProperties}
          fill={range.fill}
          d={range.d}
        />
      ))}
    </svg>
  )
}
