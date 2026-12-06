// Sections the header links to, in page order. The footer reuses them.
export const navItems = [
  { id: 'features', label: 'Tính năng' },
  { id: 'how', label: 'Cách dùng' },
  { id: 'pricing', label: 'Bảng giá' },
  { id: 'faq', label: 'Hỏi đáp' },
] as const

export type SectionId = (typeof navItems)[number]['id']
