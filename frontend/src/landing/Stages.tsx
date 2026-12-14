import type { ReactNode } from 'react'

// Parallax scenes behind the whole landing page, one per stage of the flight: above the cloud sea,
// on the clouds, dusk, night, dawn, daylight and landing. Each stage is 3–4 layers painted 1440×900
// in Figma, plus one 390×844 layer drawn for phones. Phones skip the middle layers and get half the
// movement (landing.css), so they stay light.

type Layer = '1-far' | '2-mid' | '3-near-top' | '3-near' | '4-near'

const four: Layer[] = ['1-far', '2-mid', '3-near-top', '4-near']
const three: Layer[] = ['1-far', '2-mid', '3-near']
const noTop: Layer[] = ['1-far', '2-mid', '4-near']

const stages = {
  '1-bien-may': noTop,
  '2-tren-may': noTop,
  '3-hoang-hon': three,
  '4-dem': four,
  '5-binh-minh': noTop,
  '6-ban-ngay': three,
  '7-ha-canh': four,
}

// The digit is the depth (1 far .. 4 near): it sets how far a layer travels and how late it fades in.
const layerClass: Record<Layer | 'p-phone', string> = {
  '1-far': 'lp-depth-1',
  '2-mid': 'lp-depth-2 max-md:hidden',
  '3-near-top': 'lp-depth-3 max-md:hidden',
  '3-near': 'lp-depth-3',
  '4-near': 'lp-depth-4',
  'p-phone': 'lp-depth-p md:hidden',
}

type StageProps = { name: keyof typeof stages; last?: boolean; children: ReactNode }

/** Wraps the sections one stage covers; its scene reaches 18vh past them and fades out there. */
export function Stage({ name, last = false, children }: StageProps) {
  return (
    <div className="relative">
      <div className={last ? 'lp-scene lp-scene-last' : 'lp-scene'} aria-hidden="true">
        <div className="lp-scene-pin">
          {[...stages[name], 'p-phone' as const].map((layer) => (
            // Lazy images under display:none are never fetched, so each screen size loads only its layers.
            <img
              key={layer}
              src={`/journey/stages/${name}-${layer}.svg`}
              alt=""
              loading="lazy"
              decoding="async"
              className={layerClass[layer]}
            />
          ))}
        </div>
      </div>
      {children}
    </div>
  )
}

/** One sky fixed behind the page. The dusk and dawn interludes cross-fade it: day, sunset, night,
 * sunrise, day again. Only browsers with scroll-driven animations show it; others keep the per-section
 * sky slices. */
export function DynamicSky() {
  return (
    <div className="lp-fixed-sky" aria-hidden="true">
      <div className="lp-fixed-sky-day" />
      <div className="lp-fixed-sky-sunset" />
      <div className="lp-fixed-sky-night" />
      <div className="lp-fixed-sky-sunrise" />
      <div className="lp-fixed-sky-morning" />
    </div>
  )
}
