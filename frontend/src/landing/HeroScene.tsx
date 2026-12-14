import type { CSSProperties } from 'react'
import far from './hero/far.svg?raw'
import fg from './hero/fg.svg?raw'
import mid from './hero/mid.svg?raw'
import near from './hero/near.svg?raw'
import sky from './hero/sky.svg?raw'

// Layers exported from Figma ("Landing parallax", hero-layer-2..5), drawn on a 1440×1100 canvas.
// Every layer only moves down while the page scrolls, so the canvas below y = 900 never shows:
// each file's viewBox is cropped to y 0–900 and the empty band at the top is cut too (`top`).
type Layer = { name: string; top: number; height: number; speed: number }

const BACK: Layer[] = [
  { name: 'far', top: 375, height: 525, speed: 0.4 },
  { name: 'mid', top: 90, height: 810, speed: 0.6 },
]

const FRONT: Layer[] = [
  { name: 'near', top: 645, height: 255, speed: 0.85 },
  { name: 'fg', top: 630, height: 270, speed: 1 },
]

const STAGE_HEIGHT = 900

function speed(v: number) {
  return { '--lp-speed': v } as CSSProperties
}

// SVG straight from the Figma vectors: about 22 KB gzip for all four layers, sharp at every width and
// pixel density, where WebP needed three sizes and 160 KB at 1440 px. The markup is inlined into the
// landing chunk instead of loaded with <img>: Chrome counts a large <img> as the page's LCP element,
// and the scenery should not be that, the heading should. Our own static files, so inner HTML is safe.
const ART: Record<string, string> = { sky, far, mid, near, fg }

function LayerArt({ name, top, layerSpeed }: { name: string; top: number; layerSpeed: number }) {
  return (
    <div
      className="lp-layer lp-art"
      style={{ ...speed(layerSpeed), top: `${(top / STAGE_HEIGHT) * 100}%` }}
      dangerouslySetInnerHTML={{ __html: ART[name] }}
    />
  )
}

/** Sky, sun, clouds and the two far layers: painted behind the hero text. */
export function HeroSceneBack() {
  return (
    <div className="pointer-events-none absolute inset-0 -z-10" aria-hidden="true">
      <div className="lp-layer lp-sky" style={speed(0.2)} />
      <div className="lp-stage">
        <LayerArt name="sky" top={0} layerSpeed={0.2} />
        {BACK.map((layer) => (
          <LayerArt key={layer.name} name={layer.name} top={layer.top} layerSpeed={layer.speed} />
        ))}
      </div>
      <HeroSun />
    </div>
  )
}

/** Pencils, notebook and desk: painted over the hero text so they cover it while the page scrolls. */
export function HeroSceneFront() {
  return (
    <div className="pointer-events-none absolute inset-0 z-10" aria-hidden="true">
      <div className="lp-stage">
        {FRONT.map((layer) => (
          <LayerArt key={layer.name} name={layer.name} top={layer.top} layerSpeed={layer.speed} />
        ))}
      </div>
    </div>
  )
}

// Inline so it always sits in the top-right corner, even where the layers are cropped (375px).
// Only the part left of the page edge is drawn: the circle's centre is on the right edge, just below
// the nav. Painted after the sky clouds so none of them hides a ray. Speed 0: it stays where it is on
// screen while the hero scrolls away, so it never slides up under the nav; the cloud sea covers it.
function HeroSun() {
  return (
    <svg className="lp-layer lp-sun" style={speed(0)} viewBox="1230 -122 210 420">
      <defs>
        <radialGradient id="lp-sun-glow" cx="0" cy="0" r="1" gradientUnits="userSpaceOnUse" gradientTransform="translate(1440 88) scale(210)">
          <stop stopColor="#FFE9A3" stopOpacity="0.85" />
          <stop offset="0.35" stopColor="#FFE9A3" stopOpacity="0.85" />
          <stop offset="0.6" stopColor="#FFD453" stopOpacity="0.25" />
          <stop offset="1" stopColor="#FFD453" stopOpacity="0" />
        </radialGradient>
        <radialGradient id="lp-sun-disc" cx="0" cy="0" r="1" gradientUnits="userSpaceOnUse" gradientTransform="translate(1405 123) scale(133)">
          <stop stopColor="#FFF8D9" />
          <stop offset="0.55" stopColor="#FFD453" />
          <stop offset="1" stopColor="#F2B227" />
        </radialGradient>
        <filter id="lp-sun-shadow" x="1322" y="-14" width="224" height="224" filterUnits="userSpaceOnUse">
          <feDropShadow dx="-6" dy="10" stdDeviation="10.5" floodColor="#D98C0D" floodOpacity="0.25" />
        </filter>
      </defs>
      <circle cx="1440" cy="88" r="210" fill="url(#lp-sun-glow)" />
      <g className="lp-sun-rays" stroke="#FFC933" strokeWidth="7" strokeLinecap="round">
        <path d="M1429.2 191l-2.5 23.7M1406.3 186l-4.6 13.2M1385.1 175.9l-12.6 20.1M1366.7 161.3l-9.9 9.9M1352.1 142.9l-20.1 12.6M1342 121.7l-13.2 4.6M1337 98.8l-23.7 2.5" />
      </g>
      <circle cx="1440" cy="88" r="91" fill="url(#lp-sun-disc)" filter="url(#lp-sun-shadow)" />
      <path d="M1359 88a81 81 0 0 0 81 81" fill="none" stroke="#fff" strokeOpacity="0.35" strokeWidth="4" strokeLinecap="round" />
    </svg>
  )
}
