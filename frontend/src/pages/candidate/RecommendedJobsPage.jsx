import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import Button from '../../components/Button';
import recommendationService from '../../services/recommendationService';
import profileService from '../../services/profileService';
import { getEmploymentTypeLabel } from '../../services/jobService';

/**
 * Maps categorical backend skillCoverage enum strings to candidate-friendly labels and styling.
 */
function getSkillCoverageDisplay(skillCoverage, isAssessed) {
  if (!isAssessed) {
    return { label: 'Unassessed requirements', classes: 'text-slate-600' };
  }
  switch (skillCoverage) {
    case 'COMPLETE':
      return { label: 'Complete skill match', classes: 'text-emerald-700' };
    case 'PARTIAL':
      return { label: 'Partial skill match', classes: 'text-amber-700' };
    case 'NONE':
      return { label: 'No required skills matched', classes: 'text-gray-600' };
    default:
      return null;
  }
}

/**
 * Score Badge Component
 * Renders either a color-coded match percentage badge for assessed jobs or an explicit
 * unassessed status indicator when the job lacks recognized requirements.
 */
function MatchScoreBadge({ score, assessmentStatus }) {
  const isAssessed = assessmentStatus !== 'INSUFFICIENT_REQUIREMENTS' && score != null;

  if (!isAssessed) {
    return (
      <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-semibold border bg-slate-100 text-slate-700 border-slate-300">
        Not enough information to calculate a match
      </span>
    );
  }

  const rounded = Number(score).toFixed(1);
  let colorClasses = 'bg-gray-100 text-gray-700 border-gray-200';
  if (score >= 80) {
    colorClasses = 'bg-emerald-50 text-emerald-700 border-emerald-200';
  } else if (score >= 60) {
    colorClasses = 'bg-blue-50 text-brand-700 border-blue-200';
  } else if (score >= 40) {
    colorClasses = 'bg-amber-50 text-amber-700 border-amber-200';
  }

  return (
    <span
      className={`inline-flex items-center px-3 py-1 rounded-full text-xs font-bold border ${colorClasses}`}
    >
      Match: {rounded}%
    </span>
  );
}

/**
 * RecommendedJobsPage Component (Stage 12.7.5B)
 * Dedicated candidate-facing job recommendations view consuming GET /api/recommendations/jobs/my.
 * Personalization is strictly principal-derived with fail-closed CANDIDATE role protection.
 */
export default function RecommendedJobsPage() {
  const [recommendations, setRecommendations] = useState([]);
  const [totalEvaluated, setTotalEvaluated] = useState(0);
  const [returnedCount, setReturnedCount] = useState(0);
  const [hasProfileSkills, setHasProfileSkills] = useState(true);
  const [limit, setLimit] = useState(10);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadRecommendations = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [data, mySkills] = await Promise.all([
        recommendationService.getMyRecommendedJobs({ limit }),
        profileService.getMySkills().catch(() => null),
      ]);
      setRecommendations(Array.isArray(data?.recommendations) ? data.recommendations : []);
      setTotalEvaluated(data?.totalEvaluated || 0);
      setReturnedCount(data?.returnedCount || 0);
      if (Array.isArray(mySkills)) {
        setHasProfileSkills(mySkills.length > 0);
      }
    } catch (err) {
      const msg =
        err?.data?.message ||
        err?.data?.error ||
        err?.message ||
        'Failed to load personalized job recommendations.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [limit]);

  useEffect(() => {
    loadRecommendations();
  }, [loadRecommendations]);

  const handleLimitChange = (e) => {
    const val = Number(e.target.value);
    if (!isNaN(val) && val >= 1 && val <= 50) {
      setLimit(val);
    }
  };

  return (
    <PageContainer>
      <PageHeader
        title="Recommended Jobs"
        description="Open job postings ranked by matching skills detected in job titles and descriptions against your profile skills."
        badge="Personalized Match"
        badgeType="candidate"
        actions={
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <Link to="/jobs">
              <Button variant="outline" size="sm">
                Explore All Jobs
              </Button>
            </Link>
            <Link to="/profile">
              <Button variant="primary" size="sm">
                Update Profile & Skills
              </Button>
            </Link>
          </div>
        }
      />

      {/* Onboarding Guidance when Candidate Has No Skills */}
      {!isLoading && !error && !hasProfileSkills && (
        <div
          role="note"
          className="mt-6 p-4 rounded-xl bg-amber-50 border border-amber-200 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
        >
          <div className="text-xs text-amber-900">
            <p className="font-bold">Add skills to your profile for personalized job matching</p>
            <p className="mt-0.5 text-amber-800">
              Your profile does not list any skills yet. Add technical or professional skills so we can calculate skill matches for open roles.
            </p>
          </div>
          <Link to="/profile" className="shrink-0">
            <Button variant="primary" size="sm">
              Add Skills to Profile
            </Button>
          </Link>
        </div>
      )}

      {/* Control / Summary Bar */}
      <div className="mt-6 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 p-4 rounded-xl bg-gray-50 border border-gray-200">
        <div className="flex flex-wrap items-center gap-3 text-xs text-gray-600">
          <span className="font-semibold text-gray-900">
            {returnedCount} {returnedCount === 1 ? 'Job' : 'Jobs'} Recommended
          </span>
          <span className="text-gray-300" aria-hidden="true">•</span>
          <span>
            Evaluated against <span className="font-medium text-gray-800">{totalEvaluated}</span> open positions
          </span>
          {isLoading && (
            <span className="text-brand-600 font-medium" aria-live="polite">
              Updating…
            </span>
          )}
        </div>

        <div className="flex items-center space-x-2 text-xs">
          <label htmlFor="limit-select" className="text-gray-600 font-medium">
            Show:
          </label>
          <select
            id="limit-select"
            value={limit}
            onChange={handleLimitChange}
            aria-label="Maximum number of recommended jobs to show"
            className="rounded-lg border border-gray-300 bg-white py-1 px-2.5 text-xs text-gray-800 font-medium shadow-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500"
          >
            <option value={5}>Top 5</option>
            <option value={10}>Top 10</option>
            <option value={20}>Top 20</option>
            <option value={50}>Top 50</option>
          </select>
        </div>
      </div>

      {/* Main Content States */}
      <div className="mt-6" aria-busy={isLoading}>
        {isLoading ? (
          <LoadingState message="Analyzing open jobs and scoring matches against your profile..." />
        ) : error ? (
          <ErrorState
            title="Recommendations Unavailable"
            message={error}
            onRetry={loadRecommendations}
          />
        ) : recommendations.length === 0 ? (
          <EmptyState
            title="No Open Jobs Available"
            message="There are currently no open job positions to evaluate. Check back soon or update your profile and skills so you are ready when new roles open."
            action={
              <div className="flex items-center gap-3">
                <Link to="/profile">
                  <Button variant="primary" size="sm">
                    Edit Profile & Skills
                  </Button>
                </Link>
                <Link to="/jobs">
                  <Button variant="outline" size="sm">
                    Browse All Jobs
                  </Button>
                </Link>
              </div>
            }
          />
        ) : (
          <ul className="space-y-4" aria-label="Recommended jobs list">
            {recommendations.map((item) => {
              const matchedSkillsList = Array.isArray(item.matchedSkills) ? item.matchedSkills : [];
              const deficientSkillsList = Array.isArray(item.deficientSkills) ? item.deficientSkills : [];
              const missingSkillsList = Array.isArray(item.missingSkills) ? item.missingSkills : [];

              const isAssessed =
                item.assessmentStatus !== 'INSUFFICIENT_REQUIREMENTS' && item.score != null;
              const coverageDisplay = getSkillCoverageDisplay(item.skillCoverage, isAssessed);

              const descriptionSnippet =
                item.description && item.description.length > 160
                  ? `${item.description.slice(0, 160)}...`
                  : item.description;

              const hasAnyRecognizedSkills =
                matchedSkillsList.length > 0 ||
                deficientSkillsList.length > 0 ||
                missingSkillsList.length > 0;

              return (
                <li key={item.jobId}>
                  <article className="bg-white rounded-2xl border border-gray-200 p-6 shadow-sm hover:shadow hover:border-gray-300 transition">
                    <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-4">
                      {/* Left: Rank, Title, Meta */}
                      <div className="flex items-start gap-4">
                        <div className="w-9 h-9 rounded-xl bg-gray-100 border border-gray-200 flex items-center justify-center font-mono font-bold text-gray-700 text-sm shrink-0">
                          <span className="sr-only">Rank </span>#{item.rank}
                        </div>

                        <div>
                          <div className="flex flex-wrap items-center gap-2">
                            <h2 className="text-base font-bold text-gray-900">
                              <Link
                                to={`/jobs/${item.jobId}`}
                                className="hover:text-brand-600 transition"
                              >
                                {item.title}
                              </Link>
                            </h2>
                            <span className="text-2xs text-gray-500 font-mono">Job #{item.jobId}</span>
                          </div>

                          <div className="flex flex-wrap items-center gap-2 mt-2 text-xs text-gray-600">
                            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-100 text-gray-700 font-medium">
                              <span aria-hidden="true" className="mr-1">💼</span>
                              <span className="sr-only">Employment type: </span>
                              {getEmploymentTypeLabel(item.employmentType)}
                            </span>
                            {item.location && (
                              <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-50 text-gray-600 border border-gray-200">
                                <span aria-hidden="true" className="mr-1">📍</span>
                                <span className="sr-only">Location: </span>
                                {item.location}
                              </span>
                            )}
                          </div>
                        </div>
                      </div>

                      {/* Right: Score or Unassessed Badge */}
                      <div className="shrink-0 sm:self-start">
                        <MatchScoreBadge
                          score={item.score}
                          assessmentStatus={item.assessmentStatus}
                        />
                      </div>
                    </div>

                    {/* Concise Job Description Excerpt */}
                    {descriptionSnippet && (
                      <p className="mt-3 text-xs text-gray-600 leading-relaxed">
                        {descriptionSnippet}
                      </p>
                    )}

                    {/* Explanation Snippet */}
                    {item.explanation && (
                      <div className="mt-4 p-3 rounded-xl bg-gray-50 border border-gray-200 text-xs text-gray-700">
                        <span className="font-semibold text-gray-900">Match Insights: </span>
                        {item.explanation}
                      </div>
                    )}

                    {/* Skills & Experience Breakdown */}
                    <div className="mt-4 pt-4 border-t border-gray-100 grid grid-cols-1 md:grid-cols-2 gap-4">
                      {/* Skills Breakdown */}
                      <div>
                        <div className="flex items-center justify-between text-xs mb-2">
                          <span className="font-bold text-gray-700 uppercase tracking-wider text-2xs">
                            Skill Match Breakdown
                          </span>
                          {coverageDisplay && (
                            <span className={`text-2xs font-semibold ${coverageDisplay.classes}`}>
                              {coverageDisplay.label}
                            </span>
                          )}
                        </div>

                        <div className="flex flex-wrap gap-1.5">
                          {matchedSkillsList.map((skill) => (
                            <span
                              key={`matched-${skill}`}
                              className="inline-flex items-center px-2 py-0.5 rounded-md bg-emerald-50 text-emerald-700 border border-emerald-200 text-2xs font-medium"
                            >
                              <span aria-hidden="true" className="mr-1">✓</span>
                              <span className="sr-only">Matched skill: </span>
                              {skill}
                            </span>
                          ))}
                          {deficientSkillsList.map((skill) => (
                            <span
                              key={`deficient-${skill}`}
                              className="inline-flex items-center px-2 py-0.5 rounded-md bg-orange-50 text-orange-800 border border-orange-200 text-2xs font-medium"
                            >
                              <span aria-hidden="true" className="mr-1">△</span>
                              <span className="sr-only">Below required proficiency: </span>
                              Below req: {skill}
                            </span>
                          ))}
                          {missingSkillsList.map((skill) => (
                            <span
                              key={`missing-${skill}`}
                              className="inline-flex items-center px-2 py-0.5 rounded-md bg-amber-50 text-amber-800 border border-amber-200 text-2xs font-medium"
                            >
                              <span aria-hidden="true" className="mr-1">!</span>
                              <span className="sr-only">Missing skill: </span>
                              Missing: {skill}
                            </span>
                          ))}
                          {!hasAnyRecognizedSkills && (
                            <span className="text-2xs text-gray-500 italic">
                              No recognized skill requirements detected in this job posting
                            </span>
                          )}
                        </div>
                      </div>

                      {/* Experience Context */}
                      <div>
                        <span className="block font-bold text-gray-700 uppercase tracking-wider text-2xs mb-2">
                          Experience Context
                        </span>
                        <div className="text-xs text-gray-600 flex flex-wrap items-center gap-2">
                          <span className="font-medium text-gray-800">
                            {item.candidateExperience != null
                              ? `${item.candidateExperience} ${item.candidateExperience === 1 ? 'yr' : 'yrs'} in profile`
                              : 'Experience not specified in profile'}
                          </span>
                          <span className="text-gray-300" aria-hidden="true">•</span>
                          <span className="text-gray-600">
                            {item.requiredExperience != null && item.requiredExperience > 0
                              ? `${item.requiredExperience} ${item.requiredExperience === 1 ? 'yr' : 'yrs'} required`
                              : 'No minimum experience requirement provided'}
                          </span>
                        </div>
                      </div>
                    </div>

                    {/* Card Actions */}
                    <div className="mt-5 pt-4 border-t border-gray-100 flex items-center justify-end">
                      <Link to={`/jobs/${item.jobId}`}>
                        <Button variant="primary" size="sm">
                          View Job & Apply →
                        </Button>
                      </Link>
                    </div>
                  </article>
                </li>
              );
            })}
          </ul>
        )}
      </div>
    </PageContainer>
  );
}
