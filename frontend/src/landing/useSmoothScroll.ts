import type Lenis from 'lenis'
import { useEffect } from 'react'

// Lenis smooths the mouse wheel only; touch, keyboard and reduced motion keep native scrolling.
const smoothWheelMedia = '(hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference)'
const scrollKeys = new Set(['ArrowUp', 'ArrowDown', 'PageUp', 'PageDown', 'Home', 'End', ' '])

export function useSmoothScroll() {
  useEffect(() => {
    const media = matchMedia(smoothWheelMedia)
    let smoother: Lenis | undefined
    let disposed = false
    let loading = false

    function sync() {
      if (!media.matches) {
        smoother?.destroy()
        smoother = undefined
        return
      }
      if (smoother || loading) return
      loading = true
      import('lenis')
        .then(({ default: Lenis }) => {
          if (disposed || !media.matches) return
          smoother = new Lenis({
            autoRaf: true,
            duration: 1.1,
            syncTouch: false,
            stopInertiaOnNavigate: true,
            anchors: true,
            prevent: (element) => element.matches('dialog, [data-lenis-prevent]'),
            virtualScroll: ({ event, deltaX, deltaY }) =>
              event.type === 'wheel' && !(event as WheelEvent).shiftKey && Math.abs(deltaY) > Math.abs(deltaX),
          })
        })
        // Native scrolling stays if the enhancement cannot load.
        .catch(() => {})
        .finally(() => {
          loading = false
        })
    }

    // Keyboard and focus moves must not fight a wheel glide still in progress.
    function stopInertia() {
      if (smoother?.isScrolling !== 'smooth') return
      smoother.stop()
      smoother.start()
    }

    function onKeyDown(event: KeyboardEvent) {
      if (event.key === 'Tab' || scrollKeys.has(event.key)) stopInertia()
    }

    media.addEventListener('change', sync)
    document.addEventListener('keydown', onKeyDown)
    document.addEventListener('focusin', stopInertia)
    window.addEventListener('hashchange', stopInertia)
    sync()
    return () => {
      disposed = true
      media.removeEventListener('change', sync)
      document.removeEventListener('keydown', onKeyDown)
      document.removeEventListener('focusin', stopInertia)
      window.removeEventListener('hashchange', stopInertia)
      smoother?.destroy()
    }
  }, [])
}
