import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import EmptyState from '../../components/ui/EmptyState';
import ErrorState from '../../components/ui/ErrorState';
import Button from '../../components/Button';
import CandidateRecommendationCard from '../../components/recommendations/CandidateRecommendationCard';
import EmployeeRecommendationCard from '../../components/recommendations/EmployeeRecommendationCard';
import ReadinessCard from '../../components/recommendations/ReadinessCard';
import RecommendationFeedbackModal from '../../components/recommendations/RecommendationFeedbackModal';
import PortfolioDeliveryHealthSummary from '../../components/intelligence/PortfolioDeliveryHealthSummary';
import recommendationService, {
  RECOMMENDATION_FEEDBACK_STATUSES,
  getFeedbackStatusLabel,
  getFeedbackStatusBadgeClass,
} from '../../services/recommendationService';
import workforceIntelligenceService from '../../services/workforceIntelligenceService';
import jobService from '../../services/jobService';
import taskService from '../../services/taskService';
import { formatDate, formatDateTime } from '../../utils/formatters';
import { handleTabListKeyDown } from '../../utils/tabKeyboard';

export default function RecommendationsPage() {
  const { user } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();

  const role = user?.role;
  const visibleTabs = useMemo(() => {
    if (role === 'HR') {
      return [
        { id: 'candidates', label: 'Candidate Match' },
        { id: 'readiness', label: 'AI Strategy Readiness' },
        { id: 'history', label: 'Recommendation History' },
      ];
    }
    if (role === 'MANAGER') {
      return [
        { id: 'employees', label: 'Task Staffing' },
        { id: 'health', label: 'Delivery Risk & Health' },
        { id: 'history', label: 'Recommendation History' },
      ];
    }
    return [
      { id: 'candidates', label: 'Candidate Match' },
      { id: 'employees', label: 'Task Staffing' },
      { id: 'history', label: 'Recommendation History' },
      { id: 'readiness', label: 'AI Strategy Readiness' },
      { id: 'health', label: 'Delivery Risk & Health' },
    ];
  }, [role]);

  const defaultTab = role === 'MANAGER' ? 'employees' : 'candidates';
  const paramTab = searchParams.get('tab');
  const activeTab = visibleTabs.some((t) => t.id === paramTab) ? paramTab : defaultTab;

  const setActiveTab = (tabId) => {
    setSearchParams({ tab: tabId });
  };

  // ----------------------------------------------------
  // TAB 1: Candidate Recommendations State
  // ----------------------------------------------------
  const [candidateJobId, setCandidateJobId] = useState('');
  const [candidateLimit, setCandidateLimit] = useState(5);
  const [candidateMinExp, setCandidateMinExp] = useState('');
  const [candidateStrategyMode, setCandidateStrategyMode] = useState('STANDARD'); // STANDARD | KNN | EVALUATION
  const [candidateRecs, setCandidateRecs] = useState(null);
  const [knnRecs, setKnnRecs] = useState(null);
  const [evaluationRecs, setEvaluationRecs] = useState(null);
  const [isCandidateLoading, setIsCandidateLoading] = useState(false);
  const [candidateError, setCandidateError] = useState(null);

  // ----------------------------------------------------
  // TAB 2: Employee Task Recommendations State
  // ----------------------------------------------------
  const [taskRecTaskId, setTaskRecTaskId] = useState('');
  const [taskRecLimit, setTaskRecLimit] = useState(5);
  const [employeeRecs, setEmployeeRecs] = useState(null);
  const [taskAssignments, setTaskAssignments] = useState([]);
  const [isEmployeeLoading, setIsEmployeeLoading] = useState(false);
  const [employeeError, setEmployeeError] = useState(null);
  const [assigningEmployeeId, setAssigningEmployeeId] = useState(null);
  const [assignmentFeedback, setAssignmentFeedback] = useState(null);

  // ----------------------------------------------------
  // TAB 3: Recommendation History State
  // ----------------------------------------------------
  const [historyItems, setHistoryItems] = useState([]);
  const [historyFilterStatus, setHistoryFilterStatus] = useState('ALL');
  const [isHistoryLoading, setIsHistoryLoading] = useState(false);
  const [historyError, setHistoryError] = useState(null);

  // Feedback Modal
  const [feedbackModalOpen, setFeedbackModalOpen] = useState(false);
  const [selectedHistoryItem, setSelectedHistoryItem] = useState(null);

  // ----------------------------------------------------
  // TAB 4: Readiness & Governance State
  // ----------------------------------------------------
  const [readinessData, setReadinessData] = useState(null);
  const [readinessStrategy, setReadinessStrategy] = useState('CANDIDATE_JOB_KNN');
  const [readinessJobId, setReadinessJobId] = useState('');
  const [isReadinessLoading, setIsReadinessLoading] = useState(false);
  const [readinessError, setReadinessError] = useState(null);

  // ----------------------------------------------------
  // TAB 5: Delivery Health State
  // ----------------------------------------------------
  const [healthSummary, setHealthSummary] = useState(null);
  const [isHealthLoading, setIsHealthLoading] = useState(false);
  const [healthError, setHealthError] = useState(null);

  // Quick-load helpers for Jobs and Tasks selectors
  const [availableJobs, setAvailableJobs] = useState([]);
  const [availableTasks, setAvailableTasks] = useState([]);

  useEffect(() => {
    if (role !== 'MANAGER') {
      jobService
        .getAllJobs()
        .then((jobs) => setAvailableJobs(jobs || []))
        .catch(() => {});
    }

    if (role !== 'HR') {
      taskService
        .getAllTasks()
        .then((tasks) => setAvailableTasks(tasks || []))
        .catch(() => {});
    }
  }, [role]);

  // ----------------------------------------------------
  // Fetch Functions
  // ----------------------------------------------------
  const handleFetchCandidateRecommendations = useCallback(async () => {
    if (!candidateJobId) return;
    setIsCandidateLoading(true);
    setCandidateError(null);
    try {
      if (candidateStrategyMode === 'KNN') {
        const result = await recommendationService.getKnnCandidateRecommendations(
          candidateJobId,
          {
            limit: Number(candidateLimit),
            minExperience: candidateMinExp ? Number(candidateMinExp) : undefined,
          }
        );
        setKnnRecs(result);
        setCandidateRecs(null);
        setEvaluationRecs(null);
      } else if (candidateStrategyMode === 'EVALUATION') {
        const result = await recommendationService.evaluateCandidateRecommendations(
          candidateJobId,
          Number(candidateLimit)
        );
        setEvaluationRecs(result);
        setCandidateRecs(null);
        setKnnRecs(null);
      } else {
        const result = await recommendationService.getCandidateRecommendations(
          candidateJobId,
          {
            limit: Number(candidateLimit),
            minExperience: candidateMinExp ? Number(candidateMinExp) : undefined,
          }
        );
        setCandidateRecs(result);
        setKnnRecs(null);
        setEvaluationRecs(null);
      }
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to fetch candidate recommendations.';
      setCandidateError(msg);
    } finally {
      setIsCandidateLoading(false);
    }
  }, [candidateJobId, candidateLimit, candidateMinExp, candidateStrategyMode]);

  const handleFetchEmployeeRecommendations = useCallback(async () => {
    if (!taskRecTaskId) return;
    setIsEmployeeLoading(true);
    setEmployeeError(null);
    setAssignmentFeedback(null);
    try {
      const [recs, assignments] = await Promise.all([
        recommendationService.getEmployeeTaskRecommendations(
          taskRecTaskId,
          Number(taskRecLimit)
        ),
        taskService.getTaskAssignments(taskRecTaskId).catch(() => []),
      ]);
      setEmployeeRecs(recs);
      setTaskAssignments(assignments || []);
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to fetch employee recommendations.';
      setEmployeeError(msg);
    } finally {
      setIsEmployeeLoading(false);
    }
  }, [taskRecTaskId, taskRecLimit]);

  const handleAssignEmployee = async (employeeId) => {
    setAssigningEmployeeId(employeeId);
    setAssignmentFeedback(null);
    try {
      await taskService.assignEmployeeToTask(taskRecTaskId, employeeId);
      setAssignmentFeedback({
        type: 'success',
        message: `Employee #${employeeId} assigned successfully to Task #${taskRecTaskId}!`,
      });
      // Refresh assignments
      const updatedAssignments = await taskService.getTaskAssignments(taskRecTaskId);
      setTaskAssignments(updatedAssignments || []);
    } catch (err) {
      setAssignmentFeedback({
        type: 'error',
        message: err?.data?.error || err?.message || 'Failed to assign employee.',
      });
    } finally {
      setAssigningEmployeeId(null);
    }
  };

  const handleFetchHistory = useCallback(async () => {
    setIsHistoryLoading(true);
    setHistoryError(null);
    try {
      const items = await recommendationService.getRecommendationHistory({
        feedbackStatus: historyFilterStatus,
      });
      setHistoryItems(items || []);
    } catch (err) {
      setHistoryError(err?.data?.error || err?.message || 'Failed to load recommendation history.');
    } finally {
      setIsHistoryLoading(false);
    }
  }, [historyFilterStatus]);

  const handleFetchReadiness = useCallback(async () => {
    setIsReadinessLoading(true);
    setReadinessError(null);
    try {
      const res = await recommendationService.getRecommendationReadiness({
        strategy: readinessStrategy,
        jobId: readinessJobId || undefined,
        limit: 10,
      });
      setReadinessData(res);
    } catch (err) {
      setReadinessError(err?.data?.error || err?.message || 'Failed to evaluate strategy readiness.');
    } finally {
      setIsReadinessLoading(false);
    }
  }, [readinessStrategy, readinessJobId]);

  const handleFetchHealth = useCallback(async () => {
    setIsHealthLoading(true);
    setHealthError(null);
    try {
      const res = await workforceIntelligenceService.getDeliveryRiskSummary();
      setHealthSummary(res);
    } catch (err) {
      setHealthError(err?.data?.error || err?.message || 'Failed to load delivery health summary.');
    } finally {
      setIsHealthLoading(false);
    }
  }, []);

  // Effect to load data based on active tab
  useEffect(() => {
    if (activeTab === 'history') {
      handleFetchHistory();
    } else if (activeTab === 'readiness' && !readinessData) {
      handleFetchReadiness();
    } else if (activeTab === 'health' && !healthSummary) {
      handleFetchHealth();
    }
  }, [activeTab, handleFetchHistory, handleFetchReadiness, handleFetchHealth, readinessData, healthSummary]);

  return (
    <PageContainer>
      <PageHeader
        title="Recommendations & Workforce Intelligence"
        subtitle="AI-driven candidate matching, employee task allocation, strategy governance, and delivery risk monitoring."
      />

      {/* Tab Navigation */}
      <div className="border-b border-gray-200 mb-6">
        <nav
          aria-label="Recommendation views"
          className="flex space-x-4 overflow-x-auto"
        >
          {visibleTabs.map((tab) => {
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                aria-pressed={isActive}
                onClick={() => setActiveTab(tab.id)}
                onKeyDown={(e) =>
                  handleTabListKeyDown(e, visibleTabs, activeTab, setActiveTab)
                }
                className={`py-3 px-3 text-xs sm:text-sm font-semibold border-b-2 whitespace-nowrap focus:outline-none focus:ring-2 focus:ring-brand-500 transition-colors ${
                  isActive
                    ? 'border-brand-600 text-brand-600'
                    : 'border-transparent text-gray-600 hover:text-gray-800 hover:border-gray-300'
                }`}
              >
                {tab.label}
              </button>
            );
          })}
        </nav>
      </div>

      {/* ------------------------------------------------------------------ */}
      {/* TAB 1: CANDIDATE RECOMMENDATIONS                                   */}
      {/* ------------------------------------------------------------------ */}
      {activeTab === 'candidates' && (
        <div className="space-y-6">
          {/* Query Bar */}
          <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-xs">
            <h2 className="text-sm font-bold text-gray-900 mb-3">
              Candidate Recommendation Engine
            </h2>

            <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-3">
              {/* Job ID Selector */}
              <div>
                <label htmlFor="rec-candidate-job" className="block text-2xs font-semibold text-gray-700 mb-1">
                  Target Job Position <span className="text-rose-500" aria-hidden="true">*</span>
                </label>
                <select
                  id="rec-candidate-job"
                  value={candidateJobId}
                  onChange={(e) => setCandidateJobId(e.target.value)}
                  className="w-full px-3 py-2 text-xs border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-brand-500"
                >
                  <option value="">Select a job vacancy...</option>
                  {availableJobs.map((j) => (
                    <option key={j.id} value={j.id}>
                      #{j.id} — {j.title} ({j.status})
                    </option>
                  ))}
                </select>
              </div>

              {/* Strategy Engine Mode */}
              <div>
                <label htmlFor="rec-candidate-strategy" className="block text-2xs font-semibold text-gray-700 mb-1">
                  Engine Strategy
                </label>
                <select
                  id="rec-candidate-strategy"
                  value={candidateStrategyMode}
                  onChange={(e) => setCandidateStrategyMode(e.target.value)}
                  className="w-full px-3 py-2 text-xs border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-brand-500"
                >
                  <option value="STANDARD">Production Match (Standard)</option>
                  <option value="KNN">Experimental KNN Ranking</option>
                  <option value="EVALUATION">Comparative Evaluation</option>
                </select>
              </div>

              {/* Limit */}
              <div>
                <label htmlFor="rec-candidate-limit" className="block text-2xs font-semibold text-gray-700 mb-1">
                  Max Candidates (Top-K)
                </label>
                <select
                  id="rec-candidate-limit"
                  value={candidateLimit}
                  onChange={(e) => setCandidateLimit(e.target.value)}
                  className="w-full px-3 py-2 text-xs border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-brand-500"
                >
                  <option value="3">Top 3</option>
                  <option value="5">Top 5</option>
                  <option value="10">Top 10</option>
                  <option value="20">Top 20</option>
                </select>
              </div>

              {/* Action Button */}
              <div className="flex items-end">
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  onClick={handleFetchCandidateRecommendations}
                  disabled={!candidateJobId || isCandidateLoading}
                  isLoading={isCandidateLoading}
                  className="w-full"
                >
                  Generate Recommendations
                </Button>
              </div>
            </div>
          </div>

          {/* Results State */}
          {isCandidateLoading && <LoadingState message="Generating candidate rankings..." />}

          {candidateError && (
            <ErrorState
              title="Recommendation Query Failed"
              message={candidateError}
              onRetry={handleFetchCandidateRecommendations}
            />
          )}

          {/* Empty Prompt */}
          {!isCandidateLoading && !candidateError && !candidateRecs && !knnRecs && !evaluationRecs && (
            <EmptyState
              title="No Job Selected"
              message="Select an active job vacancy above and click 'Generate Recommendations' to review ranked candidate matches."
            />
          )}

          {/* Mode 1: Standard Production Results */}
          {!isCandidateLoading && candidateRecs && (
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="text-sm font-bold text-gray-900">
                    Ranked Candidates for Job #{candidateJobId}
                  </h3>
                  <p className="text-2xs text-gray-500">
                    Strategy: <span className="font-semibold text-gray-700">{candidateRecs.strategyName}</span> • Evaluated: {candidateRecs.totalEvaluated} candidates
                  </p>
                </div>
                <span className="text-2xs text-gray-600">
                  {candidateRecs.items?.length || 0} returned
                </span>
              </div>

              {candidateRecs.items?.length === 0 ? (
                <EmptyState
                  title="No Candidates Matched"
                  message="No candidates met the threshold qualifications for this job vacancy."
                />
              ) : (
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  {candidateRecs.items.map((item) => (
                    <CandidateRecommendationCard
                      key={item.subjectId}
                      candidate={item}
                      isKnn={false}
                    />
                  ))}
                </div>
              )}
            </div>
          )}

          {/* Mode 2: Experimental KNN Results */}
          {!isCandidateLoading && knnRecs && (
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <div className="flex items-center gap-2">
                    <h3 className="text-sm font-bold text-gray-900">
                      Experimental KNN Candidates for Job #{candidateJobId}
                    </h3>
                    <span className="px-2 py-0.5 rounded-full text-3xs font-bold bg-purple-50 text-purple-700 border border-purple-200">
                      KNN Metric: {knnRecs.metricName}
                    </span>
                  </div>
                  <p className="text-2xs text-gray-500">
                    Total Evaluated: {knnRecs.totalEvaluated} • K = {knnRecs.requestedK}
                  </p>
                </div>
                <span className="text-2xs text-gray-600">
                  {knnRecs.rankedCandidates?.length || 0} returned
                </span>
              </div>

              {knnRecs.rankedCandidates?.length === 0 ? (
                <EmptyState
                  title="No KNN Matches"
                  message="No candidates were identified by the KNN feature vector search."
                />
              ) : (
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  {knnRecs.rankedCandidates.map((item) => (
                    <CandidateRecommendationCard
                      key={item.candidateId}
                      candidate={item}
                      isKnn={true}
                    />
                  ))}
                </div>
              )}
            </div>
          )}

          {/* Mode 3: Comparative Evaluation */}
          {!isCandidateLoading && evaluationRecs && (
            <div className="space-y-4">
              <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs">
                <h3 className="text-sm font-bold text-gray-900 mb-1">
                  Strategy Comparison: {evaluationRecs.existingStrategyName} vs {evaluationRecs.knnStrategyName}
                </h3>
                <p className="text-2xs text-gray-500 mb-4">
                  Evaluated on Job #{candidateJobId} with sample size of {evaluationRecs.totalCandidatesEvaluated} candidates.
                </p>

                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs mb-4">
                  <div className="p-3 bg-gray-50 rounded-xl border border-gray-100">
                    <span className="text-2xs text-gray-600 block">Top Candidate Agreement</span>
                    <span className="text-sm font-bold text-gray-800">
                      {evaluationRecs.topCandidateAgreement ? '✅ Yes' : '❌ No'}
                    </span>
                  </div>

                  <div className="p-3 bg-gray-50 rounded-xl border border-gray-100">
                    <span className="text-2xs text-gray-600 block">Top-K Overlap</span>
                    <span className="text-sm font-bold text-gray-800">
                      {evaluationRecs.overlapAtK} ({Math.round(evaluationRecs.overlapRateAtK * 100)}%)
                    </span>
                  </div>

                  <div className="p-3 bg-gray-50 rounded-xl border border-gray-100">
                    <span className="text-2xs text-gray-600 block">Avg Rank Difference</span>
                    <span className="text-sm font-bold text-gray-800">
                      {Math.round(evaluationRecs.averageAbsoluteRankDifference * 10) / 10}
                    </span>
                  </div>

                  <div className="p-3 bg-gray-50 rounded-xl border border-gray-100">
                    <span className="text-2xs text-gray-600 block">Score Divergence</span>
                    <span className="text-sm font-bold text-gray-800">
                      {Math.round(evaluationRecs.averageScoreDifference * 10) / 10} pts
                    </span>
                  </div>
                </div>

                {/* Candidate Comparison Table */}
                {evaluationRecs.comparisons?.length > 0 && (
                  <div className="overflow-x-auto mt-4">
                    <table className="w-full text-left text-xs border border-gray-200 rounded-xl overflow-hidden">
                      <thead className="bg-gray-50 text-gray-700 text-2xs uppercase tracking-wider">
                        <tr>
                          <th className="p-2.5">Candidate ID</th>
                          <th className="p-2.5">Standard Rank</th>
                          <th className="p-2.5">Standard Score</th>
                          <th className="p-2.5">KNN Rank</th>
                          <th className="p-2.5">KNN Score</th>
                          <th className="p-2.5">Rank Diff</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-gray-100 text-gray-800">
                        {evaluationRecs.comparisons.map((c, i) => (
                          <tr key={i} className="hover:bg-gray-50">
                            <td className="p-2.5 font-bold">#{c.candidateId}</td>
                            <td className="p-2.5">{c.existingRank != null ? `#${c.existingRank}` : 'Unranked'}</td>
                            <td className="p-2.5">{c.existingScore != null ? `${Math.round(c.existingScore * 100)}%` : '-'}</td>
                            <td className="p-2.5">{c.knnRank != null ? `#${c.knnRank}` : 'Unranked'}</td>
                            <td className="p-2.5">{c.knnScore != null ? `${Math.round(c.knnScore)}%` : '-'}</td>
                            <td className="p-2.5 font-semibold">
                              {c.rankDifference != null ? c.rankDifference : '-'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          )}
        </div>
      )}

      {/* ------------------------------------------------------------------ */}
      {/* TAB 2: EMPLOYEE TASK RECOMMENDATIONS                               */}
      {/* ------------------------------------------------------------------ */}
      {activeTab === 'employees' && (
        <div className="space-y-6">
          {/* Query Bar */}
          <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-xs">
            <h2 className="text-sm font-bold text-gray-900 mb-3">
              Task Staffing & Employee Allocation
            </h2>

            <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3">
              {/* Task Selector */}
              <div>
                <label htmlFor="rec-task-id" className="block text-2xs font-semibold text-gray-700 mb-1">
                  Target Task <span className="text-rose-500" aria-hidden="true">*</span>
                </label>
                <select
                  id="rec-task-id"
                  value={taskRecTaskId}
                  onChange={(e) => setTaskRecTaskId(e.target.value)}
                  className="w-full px-3 py-2 text-xs border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-brand-500"
                >
                  <option value="">Select a task...</option>
                  {availableTasks.map((t) => (
                    <option key={t.id} value={t.id}>
                      #{t.id} — {t.title} ({t.priority}, {t.status})
                    </option>
                  ))}
                </select>
              </div>

              {/* Limit */}
              <div>
                <label htmlFor="rec-task-limit" className="block text-2xs font-semibold text-gray-700 mb-1">
                  Top Recommended Employees
                </label>
                <select
                  id="rec-task-limit"
                  value={taskRecLimit}
                  onChange={(e) => setTaskRecLimit(e.target.value)}
                  className="w-full px-3 py-2 text-xs border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-brand-500"
                >
                  <option value="3">Top 3</option>
                  <option value="5">Top 5</option>
                  <option value="10">Top 10</option>
                </select>
              </div>

              {/* Action Button */}
              <div className="flex items-end">
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  onClick={handleFetchEmployeeRecommendations}
                  disabled={!taskRecTaskId || isEmployeeLoading}
                  isLoading={isEmployeeLoading}
                  className="w-full"
                >
                  Find Best Employees
                </Button>
              </div>
            </div>
          </div>

          {/* Feedback banner */}
          {assignmentFeedback && (
            <div
              className={`p-3 rounded-xl border text-xs ${
                assignmentFeedback.type === 'success'
                  ? 'bg-emerald-50 text-emerald-800 border-emerald-200'
                  : 'bg-rose-50 text-rose-800 border-rose-200'
              }`}
            >
              {assignmentFeedback.message}
            </div>
          )}

          {/* Results State */}
          {isEmployeeLoading && <LoadingState message="Scoring employees for task..." />}

          {employeeError && (
            <ErrorState
              title="Employee Recommendation Failed"
              message={employeeError}
              onRetry={handleFetchEmployeeRecommendations}
            />
          )}

          {!isEmployeeLoading && !employeeError && !employeeRecs && (
            <EmptyState
              title="No Task Selected"
              message="Select a task above and click 'Find Best Employees' to discover ranked candidates based on required skills and capacity."
            />
          )}

          {!isEmployeeLoading && employeeRecs && (
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="text-sm font-bold text-gray-900">
                    Recommended Employees for Task #{taskRecTaskId}
                  </h3>
                  <p className="text-2xs text-gray-500">
                    Strategy: <span className="font-semibold text-gray-700">{employeeRecs.strategyName}</span> • Total Evaluated: {employeeRecs.totalEvaluated}
                  </p>
                </div>
                <span className="text-2xs text-gray-600">
                  {employeeRecs.items?.length || 0} returned
                </span>
              </div>

              {employeeRecs.items?.length === 0 ? (
                <EmptyState
                  title="No Employees Qualified"
                  message="No active employees matched the required skills for this task."
                />
              ) : (
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  {employeeRecs.items.map((emp) => {
                    const isAlreadyAssigned = taskAssignments.some(
                      (a) => a.employeeId === emp.subjectId
                    );
                    return (
                      <EmployeeRecommendationCard
                        key={emp.subjectId}
                        employee={emp}
                        onAssign={handleAssignEmployee}
                        isAssigning={assigningEmployeeId === emp.subjectId}
                        isAlreadyAssigned={isAlreadyAssigned}
                      />
                    );
                  })}
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* ------------------------------------------------------------------ */}
      {/* TAB 3: RECOMMENDATION HISTORY & FEEDBACK                           */}
      {/* ------------------------------------------------------------------ */}
      {activeTab === 'history' && (
        <div className="space-y-6">
          {/* Filter Bar */}
          <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-xs flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="text-sm font-bold text-gray-900">
                Recommendation History & Audit Log
              </h2>
              <p className="text-xs text-gray-600 mt-0.5">
                Past generated recommendations and recorded supervisor evaluation decisions
              </p>
            </div>

            <div className="flex flex-wrap items-center gap-2 max-w-full">
              <label htmlFor="rec-history-filter" className="text-2xs font-semibold text-gray-600">
                Feedback Status:
              </label>
              <select
                id="rec-history-filter"
                value={historyFilterStatus}
                onChange={(e) => setHistoryFilterStatus(e.target.value)}
                className="px-3 py-1.5 text-xs border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-brand-500 max-w-full"
              >
                <option value="ALL">All Statuses</option>
                <option value="NONE">Pending Review (NONE)</option>
                <option value="ACCEPTED">Accepted</option>
                <option value="REJECTED">Rejected</option>
                <option value="IGNORED">Ignored</option>
              </select>

              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={handleFetchHistory}
                isLoading={isHistoryLoading}
              >
                Refresh
              </Button>
            </div>
          </div>

          {/* History List / Table */}
          {isHistoryLoading && <LoadingState message="Loading recommendation history..." />}

          {historyError && (
            <ErrorState
              title="History Load Failed"
              message={historyError}
              onRetry={handleFetchHistory}
            />
          )}

          {!isHistoryLoading && !historyError && historyItems.length === 0 && (
            <EmptyState
              title="No Recommendation History Records"
              message="No historical recommendations matched the filter criteria."
            />
          )}

          {!isHistoryLoading && historyItems.length > 0 && (
            <div className="bg-white rounded-2xl border border-gray-200 overflow-hidden shadow-xs">
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="bg-gray-50 text-gray-600 text-2xs uppercase tracking-wider border-b border-gray-200">
                    <tr>
                      <th className="py-3 px-4">Record ID</th>
                      <th className="py-3 px-4">Strategy</th>
                      <th className="py-3 px-4">Target</th>
                      <th className="py-3 px-4">Subject</th>
                      <th className="py-3 px-4">Score & Rank</th>
                      <th className="py-3 px-4">Feedback Status</th>
                      <th className="py-3 px-4">Generated</th>
                      <th className="py-3 px-4 text-right">Action</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100 text-gray-700">
                    {historyItems.map((item) => {
                      const badgeClass = getFeedbackStatusBadgeClass(item.feedbackStatus);
                      const statusLabel = getFeedbackStatusLabel(item.feedbackStatus);
                      return (
                        <tr key={item.id} className="hover:bg-gray-50/80 transition">
                          <td className="py-3 px-4 font-bold text-gray-900">
                            #{item.id}
                          </td>
                          <td className="py-3 px-4 font-mono text-2xs text-gray-600">
                            {item.strategyName}
                          </td>
                          <td className="py-3 px-4">
                            <span className="font-semibold text-gray-900">
                              {item.targetType} #{item.targetId}
                            </span>
                          </td>
                          <td className="py-3 px-4">
                            <span className="text-gray-800">
                              {item.subjectType} #{item.subjectId}
                            </span>
                          </td>
                          <td className="py-3 px-4">
                            <div className="flex items-center gap-1.5">
                              <span className="font-bold text-gray-900">#{item.rank}</span>
                              <span className="text-2xs text-gray-600">
                                ({item.score != null ? `${Math.round(item.score * 100)}%` : '-'})
                              </span>
                            </div>
                          </td>
                          <td className="py-3 px-4">
                            <span
                              className={`inline-block px-2 py-0.5 rounded-full text-2xs font-semibold border ${badgeClass}`}
                            >
                              {statusLabel}
                            </span>
                            {item.feedbackComment && (
                              <p className="text-3xs text-gray-600 truncate max-w-xs mt-0.5">
                                "{item.feedbackComment}"
                              </p>
                            )}
                          </td>
                          <td className="py-3 px-4 text-2xs text-gray-600 whitespace-nowrap">
                            {formatDateTime(item.generatedAt)}
                          </td>
                          <td className="py-3 px-4 text-right">
                            <button
                              type="button"
                              onClick={() => {
                                setSelectedHistoryItem(item);
                                setFeedbackModalOpen(true);
                              }}
                              className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition"
                            >
                              Feedback
                            </button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* Feedback Modal */}
          {selectedHistoryItem && (
            <RecommendationFeedbackModal
              isOpen={feedbackModalOpen}
              onClose={() => {
                setFeedbackModalOpen(false);
                setSelectedHistoryItem(null);
              }}
              historyId={selectedHistoryItem.id}
              currentStatus={selectedHistoryItem.feedbackStatus}
              currentComment={selectedHistoryItem.feedbackComment}
              onFeedbackSaved={(updated) => {
                setHistoryItems((prev) =>
                  prev.map((i) => (i.id === updated.id ? updated : i))
                );
              }}
            />
          )}
        </div>
      )}

      {/* ------------------------------------------------------------------ */}
      {/* TAB 4: AI STRATEGY READINESS & GOVERNANCE                          */}
      {/* ------------------------------------------------------------------ */}
      {activeTab === 'readiness' && (
        <div className="space-y-6">
          {/* Query Filter */}
          <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-xs flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="text-sm font-bold text-gray-900">
                AI Recommendation Governance & Readiness
              </h2>
              <p className="text-xs text-gray-600 mt-0.5">
                Multi-metric evaluation against production baseline before algorithmic promotion
              </p>
            </div>

            <div className="flex flex-wrap items-center gap-2 max-w-full">
              <select
                id="rec-readiness-strategy"
                aria-label="Readiness strategy"
                value={readinessStrategy}
                onChange={(e) => setReadinessStrategy(e.target.value)}
                className="px-3 py-1.5 text-xs border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-brand-500 max-w-full"
              >
                <option value="CANDIDATE_JOB_KNN">CANDIDATE_JOB_KNN (Experimental)</option>
              </select>

              <Button
                type="button"
                variant="primary"
                size="sm"
                onClick={handleFetchReadiness}
                isLoading={isReadinessLoading}
              >
                Evaluate Readiness
              </Button>
            </div>
          </div>

          {/* Readiness State */}
          {isReadinessLoading && <LoadingState message="Assessing strategy readiness gates..." />}

          {readinessError && (
            <ErrorState
              title="Readiness Assessment Failed"
              message={readinessError}
              onRetry={handleFetchReadiness}
            />
          )}

          {!isReadinessLoading && readinessData && (
            <ReadinessCard readiness={readinessData} />
          )}
        </div>
      )}

      {/* ------------------------------------------------------------------ */}
      {/* TAB 5: DELIVERY RISK & HEALTH                                      */}
      {/* ------------------------------------------------------------------ */}
      {activeTab === 'health' && (
        <div className="space-y-6">
          <div className="flex justify-end">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={handleFetchHealth}
              isLoading={isHealthLoading}
            >
              Refresh Health Summary
            </Button>
          </div>

          {isHealthLoading && <LoadingState message="Analyzing workforce delivery health..." />}

          {healthError && (
            <ErrorState
              title="Health Analysis Failed"
              message={healthError}
              onRetry={handleFetchHealth}
            />
          )}

          {!isHealthLoading && healthSummary && (
            <PortfolioDeliveryHealthSummary summary={healthSummary} />
          )}
        </div>
      )}
    </PageContainer>
  );
}
