import { useEffect } from 'react'
import { Navigate } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { AudiencesSection, LiveQuizSection } from './ClassSections'
import { FaqSection, FinalCta, LandingFooter, MobileCtaBar, ScrollTopButton } from './ClosingSections'
import { Hero } from './Hero'
import { DawnZone, DuskZone } from './Journey'
import { LandingHeader } from './LandingHeader'
import { PricingSection } from './PricingSection'
import { ScrollRail } from './ScrollRail'
import {
  FeaturesSection,
  HowItWorksSection,
  StatsBand,
  TeacherSpaceSection,
  WhySection,
} from './ProductSections'
import './landing.css'

// Public home page. It renders straight away for everyone; once the session refresh finds a signed-in
// teacher, it sends them on to their dashboard.
export function LandingPage() {
  const { user } = useAuth()

  useEffect(() => {
    const previous = document.title
    document.title = 'SmartTeach – Lớp học, quiz và bài tập cho giáo viên THPT'
    return () => {
      document.title = previous
    }
  }, [])

  if (user) return <Navigate to="/dashboard" replace />

  return (
    <div className="bg-page text-ink">
      <a
        href="#main"
        className="sr-only z-50 rounded-sm bg-surface px-4 py-2 font-semibold text-primary focus:not-sr-only focus:fixed focus:top-3 focus:left-3"
      >
        Bỏ qua tới nội dung chính
      </a>
      <LandingHeader />
      <main id="main" tabIndex={-1} className="relative isolate overflow-x-clip outline-none">
        <Hero />
        <StatsBand />
        <FeaturesSection />
        <TeacherSpaceSection />
        <WhySection />
        <HowItWorksSection />
        <DuskZone />
        <LiveQuizSection />
        <DawnZone />
        <AudiencesSection />
        <PricingSection />
        <FaqSection />
        <FinalCta />
      </main>
      <LandingFooter />
      <ScrollRail />
      <MobileCtaBar />
      <ScrollTopButton />
    </div>
  )
}
