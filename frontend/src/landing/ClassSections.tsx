import { Link } from 'react-router'
import { Icon } from '../components/Icon'
import { SectionScene } from './Journey'
import { SectionHeading } from './ProductSections'

// A podium drawn in HTML to show what the end of a live quiz looks like; names are sample nicknames.
const podium = [
  { place: 2, nick: 'Sóc Nâu', height: 'h-24' },
  { place: 1, nick: 'Mèo Ú', height: 'h-32' },
  { place: 3, nick: 'Cá Heo', height: 'h-16' },
]

export function LiveQuizSection() {
  return (
    // A full screen, so the night scene behind it has room for the moon and the clouds.
    <section className="relative grid min-h-svh content-center py-20 md:py-28" aria-labelledby="live-title">
      <SectionScene name="night" />
      <div className="lp-cv mx-auto w-full max-w-6xl px-4 md:px-6">
        <div className="lp-reveal grid items-center gap-10 lg:grid-cols-2">
          <div>
            <SectionHeading
              eyebrow="Quiz trực tiếp"
              title={<span id="live-title">Không chỉ đúng đáp án. Cả lớp cùng bật mood!</span>}
              lead="Thầy cô chiếu mã PIN, các em vào bằng điện thoại với biệt danh riêng. Trả lời đúng và nhanh thì điểm cao hơn."
              invert
            />
            <Link
              to="/play"
              className="lp-press mt-8 inline-flex h-12 items-center gap-2 rounded-sm bg-surface px-5 font-semibold text-brand hover:bg-primary-tint"
            >
              Thử vào phòng bằng PIN
              <Icon name="next" className="size-4" />
            </Link>
          </div>
          <div aria-hidden="true" className="mx-auto w-full max-w-sm">
            <p className="text-center font-mono text-sm font-semibold tracking-widest text-on-primary-muted">PIN 482 915</p>
            <div className="mt-6 grid grid-cols-3 items-end gap-3">
              {podium.map((spot) => (
                <div key={spot.place} className="text-center">
                  <span className="mx-auto grid size-12 place-items-center rounded-full bg-surface text-lg font-extrabold text-brand">
                    {spot.nick.slice(0, 1)}
                  </span>
                  <p className="mt-2 truncate text-sm font-semibold text-white">{spot.nick}</p>
                  <div
                    className={`mt-2 grid ${spot.height} place-items-start justify-center rounded-t-md pt-2 text-2xl font-extrabold ${
                      spot.place === 1 ? 'bg-accent text-ink' : 'bg-primary text-white'
                    }`}
                  >
                    {spot.place}
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}

const audiences = [
  {
    title: 'Thầy cô nhẹ việc',
    icon: 'classes' as const,
    tone: 'bg-primary-tint text-primary',
    points: [
      'Soạn quiz một lần, giao cho nhiều lớp',
      'Trắc nghiệm tự chấm, có điểm ngay khi nộp',
      'Biết câu nào cả lớp sai nhiều để dạy lại',
      'Xuất bảng điểm ra Excel',
    ],
  },
  {
    title: 'Học trò chủ động',
    icon: 'users' as const,
    tone: 'bg-accent-tint text-brand',
    points: [
      'Vào bài bằng mã, không cần tài khoản',
      'Câu trả lời được lưu tự động từng câu',
      'Xem lại kết quả khi thầy cô cho phép',
      'Chơi quiz trực tiếp cùng cả lớp',
    ],
  },
]

export function AudiencesSection() {
  return (
    <section className="relative py-20 md:py-28" aria-labelledby="audience-title">
      <SectionScene name="audiences" />
      <div className="lp-cv mx-auto max-w-6xl px-4 md:px-6">
        <SectionHeading eyebrow="Cho cả hai phía" title={<span id="audience-title">Thầy cô nhẹ việc. Học trò chủ động.</span>} center />
        <div className="mt-12 grid gap-5 md:grid-cols-2">
          {audiences.map((group) => (
            <article key={group.title} className="lp-reveal rounded-lg border border-border bg-page p-6 md:p-8">
              <div className="flex items-center gap-3">
                <span className={`grid size-12 place-items-center rounded-md ${group.tone}`}>
                  <Icon name={group.icon} />
                </span>
                <h3 className="text-heading text-ink">{group.title}</h3>
              </div>
              <ul className="mt-5 space-y-3">
                {group.points.map((point) => (
                  <li key={point} className="flex gap-3 text-ink">
                    <Icon name="check" className="mt-0.5 size-5 shrink-0 text-success" />
                    {point}
                  </li>
                ))}
              </ul>
            </article>
          ))}
        </div>
      </div>
    </section>
  )
}
