import React from 'react';
import { Link } from 'react-router-dom';

/**
 * TaskMatch Public Landing Page
 * Professional marketing presentation for Intelligent Workforce Management Platform.
 */
export default function HomePage() {
  const scrollToFeatures = (e) => {
    e.preventDefault();
    const element = document.getElementById('features');
    if (element) {
      element.scrollIntoView({ behavior: 'smooth' });
    }
  };

  return (
    <div className="space-y-20 sm:space-y-28 py-12 sm:py-20">
      {/* 1. Hero Section */}
      <section className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 text-center">
        <div className="inline-flex items-center space-x-2 px-3 py-1 rounded-full bg-blue-50 border border-blue-200 text-brand-700 text-xs font-semibold uppercase tracking-wider mb-8">
          <span className="w-2 h-2 rounded-full bg-brand-600 animate-pulse" aria-hidden="true"></span>
          <span>Intelligent Workforce Platform</span>
        </div>

        <h1 className="text-4xl sm:text-5xl lg:text-6xl font-extrabold text-gray-900 tracking-tight leading-tight">
          Intelligent Workforce <span className="text-brand-600">Management</span>
        </h1>

        <p className="mt-6 text-lg sm:text-xl text-gray-600 max-w-3xl mx-auto leading-relaxed font-normal">
          Streamline recruitment, task assignment, and project team formation with intelligent recommendations and skill-based workforce management.
        </p>

        <div className="mt-10 flex flex-wrap justify-center items-center gap-4">
          <Link
            to="/register"
            className="inline-flex items-center justify-center rounded-lg font-medium transition duration-150 ease-in-out focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-brand-500 bg-brand-600 hover:bg-brand-700 text-white py-3 px-8 text-base shadow-md hover:shadow-lg"
          >
            Get Started
          </Link>
          <a
            href="#features"
            onClick={scrollToFeatures}
            className="inline-flex items-center justify-center rounded-lg font-medium transition duration-150 ease-in-out focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-brand-500 border border-gray-300 bg-white hover:bg-gray-50 text-gray-700 py-3 px-8 text-base shadow-sm"
          >
            Explore Platform
          </a>
        </div>
      </section>

      {/* 2. Platform Features Section */}
      <section id="features" className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 scroll-mt-24">
        <div className="text-center max-w-3xl mx-auto mb-12 sm:mb-16">
          <h2 className="text-3xl font-extrabold text-gray-900 tracking-tight sm:text-4xl">
            Everything You Need to Manage Your Workforce
          </h2>
          <p className="mt-4 text-base sm:text-lg text-gray-600 leading-relaxed">
            A unified solution bringing together recruitment, task execution, and team composition with explainable matching intelligence.
          </p>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-8">
          {/* Feature 1: Smart Recruitment */}
          <div className="bg-white rounded-2xl border border-gray-200 p-8 shadow-sm hover:shadow-md transition-shadow flex flex-col justify-between">
            <div>
              <div className="w-12 h-12 rounded-xl bg-blue-50 text-brand-600 flex items-center justify-center mb-6">
                <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M17 20h5v-2a3 3 0 00-5.356-1.857M17 20H7m10 0v-2c0-.656-.126-1.283-.356-1.857M7 20H2v-2a3 3 0 015.356-1.857M7 20v-2c0-.656.126-1.283.356-1.857m0 0a5.002 5.002 0 019.288 0M15 7a3 3 0 11-6 0 3 3 0 016 0zm6 3a2 2 0 11-4 0 2 2 0 014 0zM7 10a2 2 0 11-4 0 2 2 0 014 0z" />
                </svg>
              </div>
              <h3 className="text-xl font-bold text-gray-900 mb-3">
                Smart Recruitment
              </h3>
              <p className="text-sm text-gray-600 leading-relaxed">
                Discover and rank suitable candidates for open positions based on skills, experience, and job requirements.
              </p>
            </div>
          </div>

          {/* Feature 2: Intelligent Task Assignment */}
          <div className="bg-white rounded-2xl border border-gray-200 p-8 shadow-sm hover:shadow-md transition-shadow flex flex-col justify-between">
            <div>
              <div className="w-12 h-12 rounded-xl bg-blue-50 text-brand-600 flex items-center justify-center mb-6">
                <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-6 9l2 2 4-4" />
                </svg>
              </div>
              <h3 className="text-xl font-bold text-gray-900 mb-3">
                Intelligent Task Assignment
              </h3>
              <p className="text-sm text-gray-600 leading-relaxed">
                Match employees with tasks by evaluating their skills, availability, experience, and workload.
              </p>
            </div>
          </div>

          {/* Feature 3: Smart Team Formation */}
          <div className="bg-white rounded-2xl border border-gray-200 p-8 shadow-sm hover:shadow-md transition-shadow flex flex-col justify-between">
            <div>
              <div className="w-12 h-12 rounded-xl bg-blue-50 text-brand-600 flex items-center justify-center mb-6">
                <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10" />
                </svg>
              </div>
              <h3 className="text-xl font-bold text-gray-900 mb-3">
                Smart Team Formation
              </h3>
              <p className="text-sm text-gray-600 leading-relaxed">
                Build balanced project teams by combining complementary skills, experience, and workforce availability.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* 3. How It Works Section */}
      <section className="bg-white border-y border-gray-200 py-16 sm:py-24">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="text-center max-w-3xl mx-auto mb-12 sm:mb-16">
            <h2 className="text-3xl font-extrabold text-gray-900 tracking-tight sm:text-4xl">
              How TaskMatch Works
            </h2>
            <p className="mt-4 text-base sm:text-lg text-gray-600 leading-relaxed">
              Three clear steps to optimize talent allocation and project execution across your organization.
            </p>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-8">
            {/* Step 1 */}
            <div className="p-6 sm:p-8 rounded-2xl bg-gray-50 border border-gray-200 shadow-sm">
              <div className="w-10 h-10 rounded-xl bg-brand-600 text-white font-bold text-base flex items-center justify-center mb-5 shadow-sm">
                01
              </div>
              <h3 className="text-lg font-bold text-gray-900 mb-2">
                Define Requirements
              </h3>
              <p className="text-sm text-gray-600 leading-relaxed">
                Specify the job, project, or task requirements.
              </p>
            </div>

            {/* Step 2 */}
            <div className="p-6 sm:p-8 rounded-2xl bg-gray-50 border border-gray-200 shadow-sm">
              <div className="w-10 h-10 rounded-xl bg-brand-600 text-white font-bold text-base flex items-center justify-center mb-5 shadow-sm">
                02
              </div>
              <h3 className="text-lg font-bold text-gray-900 mb-2">
                Discover the Right Match
              </h3>
              <p className="text-sm text-gray-600 leading-relaxed">
                Use skill-based recommendations to identify suitable candidates or employees.
              </p>
            </div>

            {/* Step 3 */}
            <div className="p-6 sm:p-8 rounded-2xl bg-gray-50 border border-gray-200 shadow-sm">
              <div className="w-10 h-10 rounded-xl bg-brand-600 text-white font-bold text-base flex items-center justify-center mb-5 shadow-sm">
                03
              </div>
              <h3 className="text-lg font-bold text-gray-900 mb-2">
                Build and Manage Teams
              </h3>
              <p className="text-sm text-gray-600 leading-relaxed">
                Assign tasks and organize project teams based on relevant workforce information.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* 4. Final Call-to-Action (CTA) Section */}
      <section className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="bg-gradient-to-br from-brand-600 to-brand-800 rounded-3xl p-8 sm:p-12 lg:p-16 text-center text-white shadow-xl shadow-brand-500/10">
          <h2 className="text-3xl sm:text-4xl font-extrabold tracking-tight text-white mb-4">
            Build Better Teams with TaskMatch
          </h2>
          <p className="text-base sm:text-lg text-blue-100 max-w-2xl mx-auto mb-8 leading-relaxed font-normal">
            Bring recruitment, workforce planning, and project staffing together in one intelligent platform.
          </p>
          <div className="flex justify-center">
            <Link
              to="/register"
              className="inline-flex items-center justify-center rounded-lg transition duration-150 ease-in-out focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-white bg-white text-brand-700 hover:bg-blue-50 font-semibold py-3 px-8 text-base shadow-md"
            >
              Get Started
            </Link>
          </div>
        </div>
      </section>
    </div>
  );
}
