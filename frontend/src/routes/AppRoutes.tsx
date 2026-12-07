import { Route, Routes } from 'react-router-dom'
import { SignupForm } from '../features/signup/SignupForm'
import { AuthLayout } from '../features/auth/AuthLayout'
import { AuthBoundary } from '../features/auth/AuthBoundary'
import LoginPage from '../pages/auth/LoginPage'
import EntryPage from '../pages/entry/EntryPage'
import BirthDatePage from '../pages/saju/BirthDatePage'
import BirthTimePage from '../pages/saju/BirthTimePage'
import ConfirmPage from '../pages/saju/ConfirmPage'
import PurchasePage from '../pages/purchase/PurchasePage'
import SplashPage from '../pages/splash/SplashPage'
import SajuPreviewPage from '../pages/saju/SajuPreviewPage'
import SajuAnalysisPage from '../pages/saju/SajuAnalysisPage'

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<SplashPage />} />
      <Route element={<AuthLayout />}>
        <Route path="/entry" element={<EntryPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signup" element={<SignupForm />} />
        <Route
          path="/purchase"
          element={
            <AuthBoundary redirectOnSessionExpiry>
              <PurchasePage />
            </AuthBoundary>
          }
        />
        <Route path="/saju" element={<BirthDatePage />} />
        <Route path="/saju/birth-time" element={<BirthTimePage />} />
        <Route path="/saju/confirm" element={<ConfirmPage />} />
        <Route path="/saju/preview" element={<SajuPreviewPage />} />
        <Route
          path="/saju/analysis"
          element={
            <AuthBoundary>
              <SajuAnalysisPage />
            </AuthBoundary>
          }
        />
      </Route>
    </Routes>
  )
}
