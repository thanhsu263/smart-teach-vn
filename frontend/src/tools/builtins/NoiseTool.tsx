import { useEffect, useRef, useState } from 'react'
import { Icon } from '../../components/Icon'
import { button, card, label, muted } from '../../components/ui'
import { useStoredState } from '../lib'
import { FullscreenBox } from '../shared'

/**
 * Loudness from the microphone, 0–100. The sound is analysed in the browser and never recorded or sent.
 * The level is the RMS of the waveform in decibels, mapped from -60 dB (quiet room) to 0 dB.
 */
export default function NoiseTool() {
  const [threshold, setThreshold] = useStoredState('noise.threshold', 60)
  const [level, setLevel] = useState(0)
  const [listening, setListening] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const stopRef = useRef<() => void>(() => {})

  // Release the microphone when the page is left.
  useEffect(() => () => stopRef.current(), [])

  const start = async () => {
    setError(null)
    let stream: MediaStream
    try {
      stream = await navigator.mediaDevices.getUserMedia({ audio: true })
    } catch {
      setError('Không mở được micro. Hãy cho phép trang dùng micro trong cài đặt trình duyệt.')
      return
    }
    const ctx = new AudioContext()
    const analyser = ctx.createAnalyser()
    analyser.fftSize = 1024
    ctx.createMediaStreamSource(stream).connect(analyser)
    const samples = new Float32Array(analyser.fftSize)
    let smooth = 0
    let frame = 0

    const tick = () => {
      analyser.getFloatTimeDomainData(samples)
      let sum = 0
      for (const s of samples) sum += s * s
      const db = 20 * Math.log10(Math.sqrt(sum / samples.length) || 1e-6)
      const value = Math.max(0, Math.min(100, ((db + 60) / 60) * 100))
      // Smooth the needle so it does not jump on every clap.
      smooth = smooth * 0.85 + value * 0.15
      setLevel(Math.round(smooth))
      frame = requestAnimationFrame(tick)
    }
    tick()

    stopRef.current = () => {
      cancelAnimationFrame(frame)
      stream.getTracks().forEach((track) => track.stop())
      void ctx.close()
      stopRef.current = () => {}
    }
    setListening(true)
  }

  const stop = () => {
    stopRef.current()
    setListening(false)
    setLevel(0)
  }

  const loud = listening && level >= threshold
  const status = !listening ? 'Chưa đo' : loud ? 'Ồn quá!' : level >= threshold * 0.75 ? 'Hơi ồn' : 'Yên lặng'

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_18rem]">
      <FullscreenBox
        className={`${card} grid place-items-center gap-6 py-10 transition-colors ${loud ? 'bg-danger/10' : ''}`}
      >
        <p className={`text-[clamp(3rem,10vw,7rem)] leading-none font-bold ${loud ? 'text-danger' : 'text-ink'}`}>
          {status}
        </p>
        <div className="w-full max-w-xl space-y-2">
          <div
            role="meter"
            aria-label="Độ ồn"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={level}
            className="relative h-8 overflow-hidden rounded-full bg-page ring-1 ring-border"
          >
            <div
              className={`h-full rounded-full ${loud ? 'bg-danger' : level >= threshold * 0.75 ? 'bg-accent' : 'bg-success'}`}
              style={{ width: `${level}%` }}
            />
            <div aria-hidden="true" className="absolute inset-y-0 w-0.5 bg-ink" style={{ left: `${threshold}%` }} />
          </div>
          <p className={`${muted} text-center tabular-nums`}>
            Mức hiện tại {level} / ngưỡng {threshold}
          </p>
        </div>
        {listening ? (
          <button type="button" onClick={stop} className={button('secondary')}>
            Dừng đo
          </button>
        ) : (
          <button type="button" onClick={() => void start()} className={button()}>
            <Icon name="volume" />
            Bắt đầu đo
          </button>
        )}
        {error && (
          <p role="alert" className="text-sm text-danger">
            {error}
          </p>
        )}
      </FullscreenBox>

      <div className="space-y-4">
        <div className="space-y-1.5">
          <label htmlFor="noise-threshold" className={label}>
            Ngưỡng báo ồn: {threshold}
          </label>
          <input
            id="noise-threshold"
            type="range"
            min={10}
            max={95}
            value={threshold}
            onChange={(e) => setThreshold(Number(e.target.value))}
            className="w-full accent-primary"
          />
        </div>
        <p className={muted}>
          Âm thanh chỉ được phân tích trên máy này, không ghi âm và không gửi đi đâu. Mỗi micro một khác, hãy chỉnh
          ngưỡng khi lớp đang yên lặng.
        </p>
      </div>
    </div>
  )
}
