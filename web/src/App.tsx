import { Navigate, Route, Routes } from 'react-router-dom';
import AppShell from './components/AppShell';
import RequireAuth, { PublicOnly } from './auth/RequireAuth';
import AuthPage from './pages/AuthPage';
import CommentsPage from './pages/CommentsPage';
import CreatePage from './pages/CreatePage';
import EditProfilePage from './pages/EditProfilePage';
import ExplorePage from './pages/ExplorePage';
import HomePage from './pages/HomePage';
import NotFoundPage from './pages/NotFoundPage';
import WorldsPage from './pages/WorldsPage';
import NotificationsPage from './pages/NotificationsPage';
import EarthPage from './pages/EarthPage';
import EarthMissionPage from './pages/EarthMissionPage';
import HumanityPage from './pages/HumanityPage';
import HumanitySpacePage from './pages/HumanitySpacePage';
import HumanityEntryPage from './pages/HumanityEntryPage';
import LifePage from './pages/LifePage';
import LifeJourneyPage from './pages/LifeJourneyPage';
import WorldDetailPage from './pages/WorldDetailPage';
import ScenarioPage from './pages/ScenarioPage';
import { MyProfilePage, UserProfilePage } from './pages/ProfilePage';

export default function App() {
  return (
    <Routes>
      <Route element={<PublicOnly />}>
        <Route path="/login" element={<AuthPage mode="login" />} />
        <Route path="/register" element={<AuthPage mode="register" />} />
      </Route>

      <Route element={<RequireAuth />}>
        <Route element={<AppShell />}>
          <Route index element={<HomePage />} />
          <Route path="explore" element={<ExplorePage />} />
          <Route path="create" element={<CreatePage />} />
          <Route path="posts/:postId/comments" element={<CommentsPage />} />
          <Route path="worlds" element={<WorldsPage />} />
          <Route path="worlds/:worldId" element={<WorldDetailPage />} />
          <Route path="worlds/:worldId/scenarios/:scenarioId" element={<ScenarioPage />} />
          <Route path="notifications" element={<NotificationsPage />} />
          <Route path="earth" element={<EarthPage />} />
          <Route path="earth/:missionId" element={<EarthMissionPage />} />
          <Route path="humanity" element={<HumanityPage />} />
          <Route path="humanity/entries/:entryId" element={<HumanityEntryPage />} />
          <Route path="humanity/:spaceId" element={<HumanitySpacePage />} />
          <Route path="life" element={<LifePage />} />
          <Route path="life/:journeyId" element={<LifeJourneyPage />} />
          <Route path="profile" element={<MyProfilePage />} />
          <Route path="profile/edit" element={<EditProfilePage />} />
          <Route path="u/:userId" element={<UserProfilePage />} />
          <Route path="home" element={<Navigate to="/" replace />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>
    </Routes>
  );
}
