import { Route, Routes } from "react-router-dom";
import { AdminArticlesPage } from "./admin/AdminArticlesPage";
import { AdminCalendarPage } from "./admin/AdminCalendarPage";
import { AdminCoursesPage } from "./admin/AdminCoursesPage";
import { AdminDashboardPage } from "./admin/AdminDashboardPage";
import { AdminEnrollmentsPage } from "./admin/AdminEnrollmentsPage";
import { AdminSettingsPage } from "./admin/AdminSettingsPage";
import { AdminTrialBookingsPage } from "./admin/AdminTrialBookingsPage";
import { AdminLayout } from "./admin/AdminLayout";
import { AdminUsersPage } from "./admin/AdminUsersPage";
import { ProtectedRoute } from "./auth/ProtectedRoute";
import { Layout } from "./components/Layout";
import { ArticleDetailPage } from "./pages/ArticleDetailPage";
import { ArticlesPage } from "./pages/ArticlesPage";
import { ContactPage } from "./pages/ContactPage";
import { CourseDetailPage } from "./pages/CourseDetailPage";
import { CoursesPage } from "./pages/CoursesPage";
import { HomePage } from "./pages/HomePage";
import { LoginPage } from "./pages/LoginPage";
import { TrialBookingPage } from "./pages/TrialBookingPage";
import { StudentAssignmentPage } from "./student/StudentAssignmentPage";
import { StudentCoursePage } from "./student/StudentCoursePage";
import { StudentDashboardPage } from "./student/StudentDashboardPage";
import { StudentLayout } from "./student/StudentLayout";
import { StudentLessonPage } from "./student/StudentLessonPage";
import { TeacherCalendarPage } from "./teacher/TeacherCalendarPage";
import { TeacherCoursePage } from "./teacher/TeacherCoursePage";
import { TeacherDashboardPage } from "./teacher/TeacherDashboardPage";
import { TeacherGradingPage } from "./teacher/TeacherGradingPage";
import { TeacherSubmissionsPage } from "./teacher/TeacherSubmissionsPage";
import { TeacherLayout } from "./teacher/TeacherLayout";

export function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="courses" element={<CoursesPage />} />
        <Route path="courses/:slug" element={<CourseDetailPage />} />
        <Route path="articles" element={<ArticlesPage />} />
        <Route path="articles/:slug" element={<ArticleDetailPage />} />
        <Route path="trial" element={<TrialBookingPage />} />
        <Route path="contact" element={<ContactPage />} />
        <Route path="login" element={<LoginPage />} />
      </Route>

      <Route path="admin" element={<ProtectedRoute allowedRoles={["admin"]} />}>
        <Route element={<AdminLayout />}>
          <Route index element={<AdminDashboardPage />} />
          <Route path="users" element={<AdminUsersPage />} />
          <Route path="courses" element={<AdminCoursesPage />} />
          <Route path="articles" element={<AdminArticlesPage />} />
          <Route path="enrollments" element={<AdminEnrollmentsPage />} />
          <Route path="trial-bookings" element={<AdminTrialBookingsPage />} />
          <Route path="calendar" element={<AdminCalendarPage />} />
          <Route path="settings" element={<AdminSettingsPage />} />
        </Route>
      </Route>

      <Route path="teacher" element={<ProtectedRoute allowedRoles={["teacher"]} />}>
        <Route element={<TeacherLayout />}>
          <Route index element={<TeacherDashboardPage />} />
          <Route path="calendar" element={<TeacherCalendarPage />} />
          <Route path="courses/:courseId" element={<TeacherCoursePage />} />
          <Route path="assignments/:assignmentId/submissions" element={<TeacherSubmissionsPage />} />
          <Route path="attempts/:attemptId" element={<TeacherGradingPage />} />
        </Route>
      </Route>

      <Route path="student" element={<ProtectedRoute allowedRoles={["student"]} />}>
        <Route element={<StudentLayout />}>
          <Route index element={<StudentDashboardPage />} />
          <Route path="courses/:courseId" element={<StudentCoursePage />} />
          <Route path="lessons/:lessonId" element={<StudentLessonPage />} />
          <Route path="assignments/:assignmentId" element={<StudentAssignmentPage />} />
        </Route>
      </Route>
    </Routes>
  );
}
