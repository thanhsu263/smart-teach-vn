import { createBrowserRouter, Navigate, RouterProvider } from 'react-router'
import { GuestOnly, RequireAuth } from './auth/RequireAuth'
import { PaperPlaneLoader } from './components/PaperPlaneLoader'

// Every page loads on demand, so the main bundle holds only React, the router, the session and the
// loader. Forms (react-hook-form, zod) and the app shell are not downloaded on the landing page;
// login or a student's code link costs one more small request instead.
const pages = {
  landing: () => import('./landing/LandingPage').then((m) => ({ Component: m.LandingPage })),
  dashboard: () => import('./dashboard/DashboardPage').then((m) => ({ Component: m.DashboardPage })),
  classes: () => import('./classes/ClassesPage').then((m) => ({ Component: m.ClassesPage })),
  classDetail: () => import('./classes/ClassDetailPage').then((m) => ({ Component: m.ClassDetailPage })),
  quizzes: () => import('./quizzes/QuizzesPage').then((m) => ({ Component: m.QuizzesPage })),
  aiGenerate: () => import('./ai/AiGeneratePage').then((m) => ({ Component: m.AiGeneratePage })),
  quizEditor: () => import('./quizzes/QuizEditorPage').then((m) => ({ Component: m.QuizEditorPage })),
  assignments: () => import('./assignments/AssignmentsPage').then((m) => ({ Component: m.AssignmentsPage })),
  assignmentEditor: () =>
    import('./assignments/AssignmentEditorPage').then((m) => ({ Component: m.AssignmentEditorPage })),
  assignmentDetail: () =>
    import('./assignments/AssignmentDetailPage').then((m) => ({ Component: m.AssignmentDetailPage })),
  attemptReview: () =>
    import('./assignments/AttemptReviewPage').then((m) => ({ Component: m.AttemptReviewPage })),
  account: () => import('./pages/AccountPage').then((m) => ({ Component: m.AccountPage })),
  admin: () => import('./admin/AdminPage').then((m) => ({ Component: m.AdminPage })),
  host: () => import('./live/HostPage').then((m) => ({ Component: m.HostPage })),
  play: () => import('./live/PlayPage').then((m) => ({ Component: m.PlayPage })),
  tools: () => import('./tools/ToolsPage').then((m) => ({ Component: m.ToolsPage })),
  tool: () => import('./tools/ToolPage').then((m) => ({ Component: m.ToolPage })),
  pricing: () => import('./billing/PricingPage').then((m) => ({ Component: m.PricingPage })),
  checkout: () => import('./billing/CheckoutPage').then((m) => ({ Component: m.CheckoutPage })),
  documents: () => import('./rag/DocumentsPage').then((m) => ({ Component: m.DocumentsPage })),
  login: () => import('./pages/LoginPage').then((m) => ({ Component: m.LoginPage })),
  register: () => import('./pages/RegisterPage').then((m) => ({ Component: m.RegisterPage })),
  forgotPassword: () => import('./pages/ForgotPasswordPage').then((m) => ({ Component: m.ForgotPasswordPage })),
  resetPassword: () => import('./pages/ResetPasswordPage').then((m) => ({ Component: m.ResetPasswordPage })),
  start: () => import('./student/StartPage').then((m) => ({ Component: m.StartPage })),
  attempt: () => import('./student/AttemptPage').then((m) => ({ Component: m.AttemptPage })),
  appLayout: () => import('./components/AppLayout').then((m) => ({ Component: m.AppLayout })),
  toolsLayout: () => import('./tools/ToolsLayout').then((m) => ({ Component: m.ToolsLayout })),
}

const router = createBrowserRouter([
  {
    // Shown only while the code for a lazy page opened directly is downloading.
    hydrateFallbackElement: <div className="min-h-screen" />,
    children: [
      // Public home page; a signed-in teacher is sent on to their dashboard.
      { path: '/', lazy: pages.landing },
      {
        element: <GuestOnly />,
        children: [
          { path: '/login', lazy: pages.login },
          { path: '/register', lazy: pages.register },
        ],
      },
      {
        element: <RequireAuth />,
        children: [
          {
            lazy: pages.appLayout,
            children: [
              { path: '/dashboard', lazy: pages.dashboard },
              { path: '/classes', lazy: pages.classes },
              { path: '/classes/:id', lazy: pages.classDetail },
              { path: '/quizzes', lazy: pages.quizzes },
              { path: '/quizzes/new', lazy: pages.quizEditor },
              { path: '/quizzes/ai', lazy: pages.aiGenerate },
              { path: '/quizzes/:id', lazy: pages.quizEditor },
              { path: '/assignments', lazy: pages.assignments },
              { path: '/assignments/new', lazy: pages.assignmentEditor },
              { path: '/assignments/:id', lazy: pages.assignmentDetail },
              { path: '/assignments/:id/edit', lazy: pages.assignmentEditor },
              { path: '/assignments/:id/attempts/:attemptId', lazy: pages.attemptReview },
              { path: '/account', lazy: pages.account },
              { path: '/pricing', lazy: pages.pricing },
              { path: '/billing/checkout/:code', lazy: pages.checkout },
              { path: '/documents', lazy: pages.documents },
              { path: '/admin', lazy: pages.admin },
            ],
          },
          // Full screen for the projector, without the app menu.
          { path: '/live/:pin', lazy: pages.host },
        ],
      },
      // Opened from the reset mail, so they work whether or not someone is logged in on this browser.
      { path: '/forgot-password', lazy: pages.forgotPassword },
      { path: '/reset-password', lazy: pages.resetPassword },
      // Students: no account, open even when a teacher is logged in on the same browser.
      { path: '/s', lazy: pages.start },
      { path: '/s/:code', lazy: pages.start },
      { path: '/attempts/:id', lazy: pages.attempt },
      { path: '/play', lazy: pages.play },
      { path: '/play/:pin', lazy: pages.play },
      // Classroom tools: open to everyone, inside the app shell for a signed-in teacher.
      {
        lazy: pages.toolsLayout,
        children: [
          { path: '/tools', lazy: pages.tools },
          { path: '/tools/:slug', lazy: pages.tool },
        ],
      },
      { path: '*', element: <Navigate to="/" replace /> },
    ],
  },
])

export default function App() {
  return (
    <>
      <RouterProvider router={router} />
      <PaperPlaneLoader />
    </>
  )
}
