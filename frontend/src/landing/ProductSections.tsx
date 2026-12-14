import type { ReactNode } from 'react'
import { Icon, type IconName } from '../components/Icon'
import { CloudSea, SectionScene } from './Journey'

// Facts here match the app: 5 question kinds, up to 100 students a class, grading on submit.
const stats = [
  { value: '5', label: 'loại câu hỏi' },
  { value: '100', label: 'học sinh tối đa mỗi lớp' },
  { value: 'Ngay', label: 'có điểm khi các em nộp bài' },
  { value: '0', label: 'cài đặt, chạy trên trình duyệt' },
]

export function SectionHeading({ eyebrow, title, lead, center = false, invert = false }: {
  eyebrow: string
  title: ReactNode
  lead?: string
  center?: boolean
  invert?: boolean
}) {
  return (
    <div className={`lp-reveal max-w-2xl ${center ? 'mx-auto text-center' : ''}`}>
      <p className={`text-sm font-bold tracking-wider uppercase ${invert ? 'text-accent' : 'text-primary'}`}>{eyebrow}</p>
      <h2 className={`mt-2 text-3xl leading-tight font-extrabold md:text-4xl ${invert ? 'text-white' : 'text-brand'}`}>
        {title}
      </h2>
      {lead && <p className={`mt-4 text-lg ${invert ? 'text-on-primary-muted' : 'text-ink-muted'}`}>{lead}</p>}
    </div>
  )
}

// Starts at the bottom of the hero, so the whole hero scene shows; only the sea's cloud tops reach a
// few px up into it. The background is the sea's lowest colour, for when the sea rises on scroll.
export function StatsBand() {
  return (
    <div className="relative z-10 bg-[#f5f8ff] pt-12 md:pt-16">
      <CloudSea />
      <div className="mx-auto max-w-6xl px-4 md:px-6">
        <dl className="grid grid-cols-2 gap-y-6 rounded-lg bg-primary px-4 py-7 text-white shadow-float md:grid-cols-4 md:px-8 md:py-9">
          {stats.map((stat) => (
            <div key={stat.label} className="px-2 text-center md:border-l md:border-white/20 md:first:border-l-0">
              <dt className="sr-only">{stat.label}</dt>
              <dd>
                <span className="block text-3xl font-extrabold md:text-4xl">{stat.value}</span>
                <span className="mt-1 block text-sm text-on-primary-muted">{stat.label}</span>
              </dd>
            </div>
          ))}
        </dl>
      </div>
    </div>
  )
}

/* ---------- Features: four cards, each with a small HTML mockup of the real screen ---------- */

function MockClass() {
  const rows = [
    ['Nguyễn An', '…7F2A'],
    ['Trần Bình', '…C41D'],
    ['Lê Chi', '…09B8'],
  ]
  return (
    <ul className="space-y-1.5 text-xs">
      {rows.map(([name, hint], i) => (
        <li key={name} className="flex items-center gap-2 rounded-sm bg-surface px-2.5 py-1.5">
          <span className="w-4 text-ink-muted">{i + 1}</span>
          <span className="font-semibold text-ink">{name}</span>
          <span className="ml-auto font-mono text-ink-muted">{hint}</span>
        </li>
      ))}
    </ul>
  )
}

function MockQuiz() {
  return (
    <div className="space-y-1.5 text-xs">
      <p className="rounded-sm bg-surface px-2.5 py-1.5 font-semibold text-ink">Câu 3 · Chọn nhiều đáp án</p>
      <div className="grid grid-cols-2 gap-1.5">
        {['H₂O', 'CO₂', 'NaCl', 'O₂'].map((option, i) => (
          <span
            key={option}
            className={`rounded-sm px-2.5 py-1.5 ${i % 3 === 0 ? 'bg-success/10 font-semibold text-success' : 'bg-surface text-ink'}`}
          >
            {option}
          </span>
        ))}
      </div>
    </div>
  )
}

function MockGrading() {
  const bars = [92, 74, 58, 81]
  return (
    <div className="space-y-1.5 text-xs">
      {bars.map((value, i) => (
        <div key={i} className="flex items-center gap-2">
          <span className="w-10 text-ink-muted">Câu {i + 1}</span>
          <span className="h-2 flex-1 overflow-hidden rounded-full bg-surface">
            <span className="block h-full rounded-full bg-primary" style={{ width: `${value}%` }} />
          </span>
        </div>
      ))}
      <p className="pt-1 text-ink-muted">Tỉ lệ đúng từng câu</p>
    </div>
  )
}

function MockLive() {
  return (
    <div className="text-center text-xs">
      <p className="text-ink-muted">Mã phòng</p>
      <p className="font-mono text-2xl font-extrabold tracking-widest text-brand">482 915</p>
      <div className="mt-2 flex flex-wrap justify-center gap-1.5">
        {['Mèo Ú', 'Sóc Nâu', 'Cá Heo', '+ 24'].map((nick) => (
          <span key={nick} className="rounded-full bg-surface px-2 py-0.5 font-semibold text-ink">
            {nick}
          </span>
        ))}
      </div>
    </div>
  )
}

const features: { icon: IconName; title: string; text: string; mock: ReactNode }[] = [
  {
    icon: 'classes',
    title: 'Lớp học',
    text: 'Nhập danh sách từ file Excel là có lớp. Mỗi em nhận một mã riêng để vào làm bài.',
    mock: <MockClass />,
  },
  {
    icon: 'quiz',
    title: 'Quiz',
    text: 'Một đáp án, nhiều đáp án, đúng/sai, trả lời ngắn, tự luận. Soạn một lần, dùng cho nhiều lớp.',
    mock: <MockQuiz />,
  },
  {
    icon: 'assignment',
    title: 'Bài tập + chấm điểm',
    text: 'Giao bài có hạn nộp. Câu trắc nghiệm được chấm ngay khi các em nộp.',
    mock: <MockGrading />,
  },
  {
    icon: 'play',
    title: 'Quiz trực tiếp',
    text: 'Chiếu mã PIN lên bảng, cả lớp vào bằng điện thoại và trả lời cùng lúc.',
    mock: <MockLive />,
  },
]

export function FeaturesSection() {
  return (
    <section id="features" className="relative scroll-mt-20 py-20 md:py-28" aria-labelledby="features-title">
      <SectionScene name="features" />
      <div className="lp-cv mx-auto max-w-6xl px-4 md:px-6">
        <SectionHeading
          eyebrow="Tính năng"
          title={<span id="features-title">Mọi điều lớp học cần. Trong một nơi.</span>}
          lead="Từ danh sách lớp tới bảng điểm, thầy cô không phải chuyển qua lại giữa nhiều công cụ."
          center
        />
        <div className="mt-12 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {features.map((feature) => (
            <article
              key={feature.title}
              className="lp-reveal lp-lift flex flex-col rounded-lg border border-border bg-surface p-5 shadow-card"
            >
              <div className="rounded-md bg-page p-3" aria-hidden="true">
                {feature.mock}
              </div>
              <span className="mt-5 grid size-11 place-items-center rounded-sm bg-primary-tint text-primary">
                <Icon name={feature.icon} />
              </span>
              <h3 className="mt-3 text-heading text-ink">{feature.title}</h3>
              <p className="mt-2 text-ink-muted">{feature.text}</p>
            </article>
          ))}
        </div>
      </div>
    </section>
  )
}

/* ---------- Teacher space: a real screenshot of the analytics page ---------- */

const teacherPoints = [
  'Điểm trung bình của lớp và điểm từng em',
  'Tỉ lệ đúng từng câu, để biết phần nào cần dạy lại',
  'Danh sách em chưa làm, chưa nộp',
  'Xuất bảng điểm ra Excel chỉ với một nút',
]

export function TeacherSpaceSection() {
  return (
    <section className="relative py-20 md:py-28" aria-labelledby="teacher-title">
      <SectionScene name="teacher" />
      <div className="lp-cv mx-auto grid max-w-6xl items-center gap-12 px-4 md:px-6 lg:grid-cols-[1.25fr_1fr]">
        <figure className="lp-reveal overflow-hidden rounded-lg border border-border bg-page shadow-float">
          <img
            src="/landing/assignment-analytics.webp"
            alt="Trang thống kê một bài tập trong SmartTeach: điểm trung bình, tỉ lệ đúng từng câu và danh sách học sinh"
            width={1280}
            height={800}
            loading="lazy"
            decoding="async"
            className="block h-auto w-full"
          />
        </figure>
        <div>
          <SectionHeading
            eyebrow="Không gian giáo viên"
            title={<span id="teacher-title">Nắm nhịp cả lớp. Chạm tới từng em.</span>}
            lead="Ngay khi học sinh nộp bài, bảng thống kê cập nhật. Phần trắc nghiệm không cần tự chấm, không cần tự cộng điểm."
          />
          <ul className="lp-reveal mt-6 space-y-3">
            {teacherPoints.map((point) => (
              <li key={point} className="flex gap-3 text-ink">
                <span className="mt-0.5 grid size-6 shrink-0 place-items-center rounded-full bg-success/10 text-success">
                  <Icon name="check" className="size-4" />
                </span>
                {point}
              </li>
            ))}
          </ul>
        </div>
      </div>
    </section>
  )
}

/* ---------- Why SmartTeach: 3×2 grid ---------- */

const reasons: { icon: IconName; title: string; text: string; tone: string }[] = [
  {
    icon: 'lock',
    title: 'Dữ liệu tách riêng',
    text: 'Mỗi giáo viên chỉ thấy lớp, quiz và bài làm của mình. Bài làm cũ tự xoá sau 90 ngày.',
    tone: 'bg-primary text-white',
  },
  {
    icon: 'qr',
    title: 'Mã học sinh thay tài khoản',
    text: 'Học sinh không cần email hay mật khẩu. Mất mã thì thầy cô cấp lại trong một giây.',
    tone: 'bg-accent text-ink',
  },
  {
    icon: 'download',
    title: 'Nhập, xuất Excel',
    text: 'Nhập danh sách lớp và quiz từ Excel, xuất bảng điểm ra Excel để nộp nhà trường.',
    tone: 'bg-brand text-white',
  },
  {
    icon: 'window',
    title: 'Biết khi các em rời bài',
    text: 'Số lần chuyển tab được ghi lại để thầy cô tham khảo, không tự trừ điểm.',
    tone: 'bg-brand text-white',
  },
  {
    icon: 'sparkle',
    title: 'AI soạn nháp',
    text: 'Nhập chủ đề, AI soạn bản nháp câu hỏi. Thầy cô sửa lại rồi mới lưu.',
    tone: 'bg-primary text-white',
  },
  {
    icon: 'phone',
    title: 'Chạy tốt trên điện thoại',
    text: 'Học sinh làm bài trên điện thoại; thầy cô xem kết quả ngay trên lớp.',
    tone: 'bg-accent text-ink',
  },
]

export function WhySection() {
  return (
    <section className="relative py-20 md:py-28" aria-labelledby="why-title">
      <SectionScene name="why" />
      <div className="lp-cv mx-auto max-w-6xl px-4 md:px-6">
        <SectionHeading eyebrow="Vì sao chọn SmartTeach" title={<span id="why-title">Gọn cho thầy cô, an toàn cho học sinh.</span>} center />
        <div className="mt-12 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {reasons.map((reason) => (
            <article key={reason.title} className="lp-reveal lp-lift rounded-lg border border-border bg-surface p-6 shadow-card">
              <span className={`grid size-12 place-items-center rounded-md ${reason.tone}`}>
                <Icon name={reason.icon} />
              </span>
              <h3 className="mt-4 text-heading text-ink">{reason.title}</h3>
              <p className="mt-2 text-ink-muted">{reason.text}</p>
            </article>
          ))}
        </div>
      </div>
    </section>
  )
}

/* ---------- How it works ---------- */

const steps = [
  { title: 'Tạo lớp', text: 'Nhập danh sách học sinh. Mỗi em có ngay mã riêng để in hoặc gửi.' },
  { title: 'Giao bài', text: 'Chọn quiz, đặt giờ mở và hạn nộp, gửi đường link cho cả lớp.' },
  { title: 'Xem kết quả', text: 'Điểm có ngay khi các em nộp. Xem câu nào sai nhiều, em nào chưa làm.' },
]

export function HowItWorksSection() {
  return (
    <section id="how" className="relative scroll-mt-20 py-20 md:py-28" aria-labelledby="how-title">
      <SectionScene name="how" />
      <div className="lp-cv mx-auto max-w-6xl px-4 md:px-6">
        <SectionHeading eyebrow="Cách dùng" title={<span id="how-title">Ba bước, một tiết học.</span>} center />
        <ol className="lp-steps lp-reveal mt-12 grid gap-8 rounded-lg border border-border bg-surface p-6 shadow-card md:grid-cols-3 md:p-10">
          {steps.map((step, i) => (
            <li key={step.title} className="relative text-center">
              <span className="relative mx-auto grid size-16 place-items-center rounded-full border-4 border-surface bg-primary text-xl font-extrabold text-white shadow-raised">
                {String(i + 1).padStart(2, '0')}
              </span>
              <h3 className="mt-4 text-heading text-ink">{step.title}</h3>
              <p className="mx-auto mt-2 max-w-xs text-ink-muted">{step.text}</p>
            </li>
          ))}
        </ol>
      </div>
    </section>
  )
}
