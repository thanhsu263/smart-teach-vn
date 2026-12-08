import { useId } from 'react'

/**
 * Logo C from the Figma page "Brand — Paper plane": a white paper plane in a rounded blue tile, with a
 * yellow sun. Drawn inline so the header has no extra request; public/brand/brand-mark-tile.svg is
 * the same drawing as a file.
 */
export function BrandMark({ className = 'size-9' }: { className?: string }) {
  const gradient = useId()
  return (
    <svg viewBox="0 0 180 180" aria-hidden="true" className={`shrink-0 ${className}`}>
      <defs>
        <linearGradient id={gradient} x1="0" y1="0" x2="180" y2="180" gradientUnits="userSpaceOnUse">
          <stop stopColor="#3b6ef5" />
          <stop offset="1" stopColor="#1948ca" />
        </linearGradient>
      </defs>
      <rect width="180" height="180" rx="43.2" fill={`url(#${gradient})`} />
      <circle cx="43.2" cy="46.8" r="16.2" fill="#ffd453" />
      <path d="M136.9 41.9 32.3 84.7l38 15.4Z" fill="#fff" />
      <path d="M136.9 41.9 70.3 100.1l9.5 39.2Z" fill="#c9d8ff" />
      <path d="M136.9 41.9 79.8 139.3l13.1-28.5Z" fill="#9cb6f5" />
      <path d="M136.9 41.9 92.9 110.8l29.7 11.9Z" fill="#fff" />
    </svg>
  )
}

/** Mark and wordmark: "SmartTeach" in ink, "VN" in blue (a lighter blue on navy, for contrast). */
export function Wordmark({ inverse = false }: { inverse?: boolean }) {
  return (
    <span className={`font-extrabold ${inverse ? 'text-white' : 'text-ink'}`}>
      SmartTeach<span className={inverse ? 'text-[#9cb6f5]' : 'text-primary'}>VN</span>
    </span>
  )
}
