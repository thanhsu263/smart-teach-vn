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
import { DynamicSky, Stage } from './Stages'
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
      <main id="main" tabIndex={-1} className="lp-main relative isolate overflow-x-clip outline-none">
        <DynamicSky />
        <Hero />
        <Stage name="1-bien-may">
          <StatsBand />
          <FeaturesSection />
        </Stage>
        <Stage name="2-tren-may">
          <TeacherSpaceSection />
          <WhySection />
          <HowItWorksSection />
        </Stage>
        <Stage name="3-hoang-hon">
          <DuskZone />
        </Stage>
        <Stage name="4-dem">
          <LiveQuizSection />
        </Stage>
        <Stage name="5-binh-minh">
          <DawnZone />
        </Stage>
        <Stage name="6-ban-ngay">
          <AudiencesSection />
          <PricingSection />
          <FaqSection />
        </Stage>
        <Stage name="7-ha-canh" last>
          <FinalCta />
        </Stage>
      </main>
      <LandingFooter />
      <ScrollRail />
      <MobileCtaBar />
      <ScrollTopButton />
    </div>
  )
}
