import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import MainLayout from './layouts/MainLayout';
import StrategyList from './pages/strategy/StrategyList';
import StrategyEdit from './pages/strategy/StrategyEdit';
import VersionHistory from './pages/version/VersionHistory';
import VersionDiff from './pages/version/VersionDiff';
import GrayList from './pages/gray/GrayList';
import GrayMonitor from './pages/gray/GrayMonitor';
import ExperimentList from './pages/experiment/ExperimentList';
import ExperimentCreate from './pages/experiment/ExperimentCreate';
import ExperimentReport from './pages/experiment/ExperimentReport';
import RuleSetList from './pages/ruleset/RuleSetList';
import RuleSetEdit from './pages/ruleset/RuleSetEdit';

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<MainLayout />}>
          <Route index element={<Navigate to="/strategies" replace />} />
          <Route path="strategies" element={<StrategyList />} />
          <Route path="strategies/new" element={<StrategyEdit />} />
          <Route path="strategies/:strategyId/edit" element={<StrategyEdit />} />
          <Route path="strategies/:strategyId" element={<StrategyEdit />} />
          <Route path="versions/:strategyId" element={<VersionHistory />} />
          <Route path="versions/:strategyId/diff/:v1/:v2" element={<VersionDiff />} />
          <Route path="gray" element={<GrayList />} />
          <Route path="gray/:grayId" element={<GrayMonitor />} />
          <Route path="experiments" element={<ExperimentList />} />
          <Route path="experiments/new" element={<ExperimentCreate />} />
          <Route path="experiments/:experimentId/report" element={<ExperimentReport />} />
          <Route path="rule-sets" element={<RuleSetList />} />
          <Route path="rule-sets/new" element={<RuleSetEdit />} />
          <Route path="rule-sets/:ruleSetId/edit" element={<RuleSetEdit />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
