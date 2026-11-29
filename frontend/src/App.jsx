import { Navigate, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './context/AuthProvider.jsx'
import { ToastProvider } from './context/ToastProvider.jsx'
import { RequireAdmin, RequireAuth } from './components/RouteGuards.jsx'
import ErrorBoundary from './components/ErrorBoundary.jsx'
import AppLayout from './layouts/AppLayout.jsx'
import LoginPage from './pages/LoginPage.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import DashboardPage from './pages/DashboardPage.jsx'
import RecordsPage from './pages/RecordsPage.jsx'
import RecordFormPage from './pages/RecordFormPage.jsx'
import RecordDetailPage from './pages/RecordDetailPage.jsx'
import ReviewQueuePage from './pages/ReviewQueuePage.jsx'
import EmployeesPage from './pages/EmployeesPage.jsx'
import EmployeeDetailPage from './pages/EmployeeDetailPage.jsx'
import CatalogPage from './pages/CatalogPage.jsx'
import HelpPage from './pages/HelpPage.jsx'
import ProfilePage from './pages/ProfilePage.jsx'
import MySkillsPage from './pages/MySkillsPage.jsx'
import RequirementsPage from './pages/RequirementsPage.jsx'
import MyTrainingPage from './pages/MyTrainingPage.jsx'
import AssignmentsPage from './pages/AssignmentsPage.jsx'
import NotFoundPage from './pages/NotFoundPage.jsx'
import ForgotPasswordPage from './pages/ForgotPasswordPage.jsx'
import AnalyticsPage from './pages/AnalyticsPage.jsx'

export default function App() {
  return (
    <ErrorBoundary>
      <ToastProvider>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            <Route element={<RequireAuth />}>
              <Route element={<AppLayout />}>
                <Route index element={<DashboardPage />} />
                <Route path="records" element={<RecordsPage />} />
                <Route path="records/new" element={<RecordFormPage />} />
                <Route path="records/:id" element={<RecordDetailPage />} />
                <Route path="records/:id/edit" element={<RecordFormPage />} />
                <Route path="training" element={<MyTrainingPage />} />
                <Route path="skills" element={<MySkillsPage />} />
                <Route path="catalog" element={<CatalogPage />} />
                <Route path="help" element={<HelpPage />} />
                <Route path="profile" element={<ProfilePage />} />
                <Route element={<RequireAdmin />}>
                  <Route path="analytics" element={<AnalyticsPage />} />
                  <Route path="review" element={<ReviewQueuePage />} />
                  <Route path="requirements" element={<RequirementsPage />} />
                  <Route path="assignments" element={<AssignmentsPage />} />
                  <Route path="employees" element={<EmployeesPage />} />
                  <Route path="employees/:employeeId" element={<EmployeeDetailPage />} />
                </Route>
                <Route path="*" element={<NotFoundPage />} />
              </Route>
            </Route>
            <Route path="*" element={<Navigate to="/login" replace />} />
          </Routes>
        </AuthProvider>
      </ToastProvider>
    </ErrorBoundary>
  )
}
