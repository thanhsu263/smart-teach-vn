import QRCode from 'qrcode'
import { useEffect, useRef, useState } from 'react'
import { Icon } from '../../components/Icon'
import { button, card, input, label, muted } from '../../components/ui'
import { useStoredState } from '../lib'
import { FullscreenBox } from '../shared'

export default function QrTool() {
  const [text, setText] = useStoredState('qr.text', '')
  const [error, setError] = useState(false)
  const canvasRef = useRef<HTMLCanvasElement>(null)
  const value = text.trim()

  useEffect(() => {
    const canvas = canvasRef.current
    if (!canvas || !value) return
    // Drawn large and shrunk with CSS, so it stays sharp on a projector in full screen.
    QRCode.toCanvas(canvas, value, { width: 1024, margin: 2 })
      .then(() => setError(false))
      .catch(() => setError(true))
  }, [value])

  const download = () => {
    const link = document.createElement('a')
    link.href = canvasRef.current?.toDataURL('image/png') ?? ''
    link.download = 'ma-qr.png'
    link.click()
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[20rem_1fr]">
      <div className="space-y-4">
        <div className="space-y-1.5">
          <label htmlFor="qr-text" className={label}>
            Đường link hoặc nội dung
          </label>
          <input
            id="qr-text"
            value={text}
            onChange={(e) => setText(e.target.value)}
            placeholder="https://..."
            maxLength={1000}
            className={input}
          />
        </div>
        {error && (
          <p role="alert" className="text-sm text-danger">
            Nội dung quá dài để tạo mã QR.
          </p>
        )}
        <button type="button" onClick={download} disabled={!value || error} className={button('secondary')}>
          <Icon name="download" />
          Tải ảnh PNG
        </button>
        <p className={muted}>Mã được tạo ngay trên trình duyệt, nội dung không gửi lên máy chủ.</p>
      </div>

      <FullscreenBox className={`${card} grid min-h-72 place-items-center`}>
        <canvas
          ref={canvasRef}
          aria-label={value ? `Mã QR cho ${value}` : undefined}
          className={`aspect-square w-full max-w-[min(32rem,80vh)] ${value && !error ? '' : 'hidden'}`}
        />
        {!value && <p className={muted}>Nhập đường link để tạo mã QR.</p>}
      </FullscreenBox>
    </div>
  )
}
