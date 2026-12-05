import { Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import {
  ArrowRight,
  BookOpenCheck,
  Briefcase,
  Compass,
  Cpu,
  Database,
  FileSearch,
  GitBranch,
  Layers,
  Mic,
  Sparkles,
} from 'lucide-react';
import { useAuth } from '@/features/auth/AuthContext';
import { AmbientMotionCanvas } from '@/components/shared/AmbientMotionCanvas';
import { ThemeToggle } from '@/components/shared/ThemeToggle';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';

const capabilities = [
  {
    icon: GitBranch,
    title: 'Prerequisite-Driven Roadmaps',
    description:
      'Study across Common Foundation and specialized engineering tracks using a structured two-level Topic and Subtopic syllabus.',
  },
  {
    icon: BookOpenCheck,
    title: 'Measurable Learning Readiness',
    description:
      'Track subtopic completion, daily study goals, and consistent streaks with transparent topic-weight readiness analytics.',
  },
  {
    icon: Sparkles,
    title: 'Gemini AI Study & Mock Interviews',
    description:
      'Practice with structured answer evaluations, adaptive mock interviews, and syllabus-grounded study assistance.',
  },
  {
    icon: FileSearch,
    title: 'Resume & Job Description Matching',
    description:
      'Identify ATS gaps, missing skills, and priority syllabus topics aligned to target job descriptions.',
  },
  {
    icon: Briefcase,
    title: 'Application Pipeline Tracker',
    description:
      'Organize applications from Wishlist through Online Assessment, Interview, and Offer with full stage history.',
  },
];

const pipelineNodes = [
  { label: 'Resume Parsed', meta: 'PDF/DOCX Magic Bytes', icon: FileSearch, accent: 'text-sky-300' },
  { label: 'Hybrid pgvector + tsvector RAG', meta: 'RRF Fusion · Top-4 Signal', icon: Database, accent: 'text-indigo-300' },
  { label: 'Study Blueprint', meta: 'Incomplete Subtopics Plan', icon: Layers, accent: 'text-amber-300' },
  { label: 'Mock Interview', meta: 'Multi-Turn Rubric Coach', icon: Mic, accent: 'text-sky-300' },
];

const weeklyIsometricBars = [
  { day: 'Mon', mins: 75, pct: 52 },
  { day: 'Tue', mins: 110, pct: 74 },
  { day: 'Wed', mins: 90, pct: 62 },
  { day: 'Thu', mins: 135, pct: 88 },
  { day: 'Fri', mins: 105, pct: 70 },
  { day: 'Sat', mins: 150, pct: 96 },
  { day: 'Sun', mins: 125, pct: 82 },
];

export function LandingPage() {
  const { isAuthenticated, isAdmin } = useAuth();
  const workspacePath = isAdmin ? '/admin' : '/app';

  return (
    <div className="relative flex min-h-screen flex-col text-[#F8FAFC]">
      <AmbientMotionCanvas />

      {/* Floating Frosted Glass Navbar */}
      <header className="sticky top-0 z-30 border-b border-white/10 bg-[#0B0F1A]/75 backdrop-blur-2xl">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6">
          <div className="flex items-center gap-6">
            <Link to="/" className="flex items-center gap-2.5 font-semibold tracking-tight text-[#F8FAFC]">
              <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-gradient-to-br from-[#6366F1] to-[#7C3AED] text-white shadow-md shadow-indigo-500/25">
                <Compass className="h-4 w-4" />
              </span>
              <span>PlacementCopilot</span>
            </Link>

            <nav className="hidden items-center gap-5 text-xs font-medium text-[#94A3B8] md:flex">
              <a href="#pipeline" className="transition-colors hover:text-[#F8FAFC]">
                AI Pipeline
              </a>
              <a href="#metrics" className="transition-colors hover:text-[#F8FAFC]">
                Telemetry
              </a>
              <a href="#architecture" className="transition-colors hover:text-[#F8FAFC]">
                Architecture
              </a>
            </nav>
          </div>

          <div className="flex items-center gap-2 sm:gap-3">
            <span className="hidden items-center gap-2 rounded-full border border-white/10 bg-white/[0.04] px-3 py-1 text-[11px] font-medium text-sky-200 lg:inline-flex">
              <span className="relative flex h-2 w-2">
                <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-sky-400 opacity-75" />
                <span className="relative inline-flex h-2 w-2 rounded-full bg-[#38BDF8]" />
              </span>
              all AI engines active
            </span>
            <ThemeToggle />
            {isAuthenticated ? (
              <Button asChild size="sm" className="rounded-full bg-[#6366F1] px-4 hover:bg-[#818CF8]">
                <Link to={workspacePath}>
                  Open Workspace
                  <ArrowRight className="h-4 w-4" />
                </Link>
              </Button>
            ) : (
              <>
                <Button asChild variant="ghost" size="sm">
                  <Link to="/login">Sign in</Link>
                </Button>
                <Button asChild size="sm" className="rounded-full bg-[#6366F1] px-4 hover:bg-[#818CF8]">
                  <Link to="/register">Create account</Link>
                </Button>
              </>
            )}
          </div>
        </div>
      </header>

      <main className="relative z-10 flex-1">
        {/* Hero Section + Live Placement Pipeline Node Visualizer */}
        <section className="border-b border-white/10">
          <div className="mx-auto grid max-w-6xl gap-10 px-4 py-16 sm:px-6 lg:grid-cols-[1.15fr_0.85fr] lg:items-center lg:py-24">
            <div className="space-y-6">
              <div className="flex flex-wrap items-center gap-2">
                <Badge variant="outline" className="border-indigo-400/35 bg-indigo-500/10 text-indigo-200">
                  Phase 1 Foundation · Multi-User Platform
                </Badge>
                <Badge variant="warning" className="gap-1">
                  <Cpu className="h-3 w-3" />
                  V12 Hybrid RAG Live
                </Badge>
              </div>

              <h1 className="text-3xl font-bold tracking-tight text-[#F8FAFC] sm:text-5xl sm:leading-[1.12]">
                Structured placement preparation from syllabus mastery to job offers.
              </h1>
              <p className="font-serif text-lg italic text-indigo-300 sm:text-xl">
                Precision roadmaps, grounded hybrid RAG, and disciplined interview readiness.
              </p>

              <p className="text-base leading-relaxed text-[#94A3B8] sm:text-lg">
                PlacementCopilot gives students a single, disciplined workspace to sequence technical
                topics by prerequisites, maintain daily preparation streaks, practice interviews,
                analyze resumes against job descriptions, and track applications.
              </p>

              <div className="flex flex-wrap items-center gap-3 pt-2">
                {isAuthenticated ? (
                  <Button asChild size="lg" className="rounded-full bg-[#6366F1] px-6 shadow-lg shadow-indigo-500/25 hover:bg-[#818CF8]">
                    <Link to={workspacePath}>
                      Go to your workspace
                      <ArrowRight className="h-4 w-4" />
                    </Link>
                  </Button>
                ) : (
                  <>
                    <Button asChild size="lg" className="rounded-full bg-[#6366F1] px-6 shadow-lg shadow-indigo-500/25 hover:bg-[#818CF8]">
                      <Link to="/register">
                        Get started as a Student
                        <ArrowRight className="h-4 w-4" />
                      </Link>
                    </Button>
                    <Button asChild variant="outline" size="lg" className="rounded-full px-6">
                      <Link to="/login">Sign in to existing account</Link>
                    </Button>
                  </>
                )}
              </div>
            </div>

            {/* Interactive Live Placement Pipeline Node Visualizer */}
            <div
              id="pipeline"
              className="rounded-3xl border border-white/10 bg-[#0F1422]/85 p-5 shadow-2xl shadow-black/50 backdrop-blur-xl"
            >
              <div className="mb-4 flex items-center justify-between border-b border-white/10 pb-3">
                <div>
                  <p className="text-xs font-semibold uppercase tracking-wider text-indigo-300">
                    Live Placement Pipeline
                  </p>
                  <p className="text-[11px] text-[#94A3B8]">
                    End-to-end grounded RAG &amp; coaching orchestration
                  </p>
                </div>
                <span className="rounded-full border border-amber-400/30 bg-amber-500/15 px-2.5 py-0.5 font-mono text-[10px] font-semibold text-amber-300">
                  RRF k=60
                </span>
              </div>

              <div className="space-y-2">
                {pipelineNodes.map((node, idx) => {
                  const Icon = node.icon;
                  return (
                    <div key={node.label}>
                      <motion.div
                        whileHover={{ x: 4, scale: 1.01 }}
                        transition={{ duration: 0.18 }}
                        className="flex items-center justify-between rounded-2xl border border-white/10 bg-[#0B0F1A]/90 px-4 py-3 transition-colors hover:border-indigo-400/45"
                      >
                        <div className="flex items-center gap-3">
                          <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-500/15 text-indigo-300">
                            <Icon className={`h-4 w-4 ${node.accent}`} />
                          </span>
                          <div>
                            <p className="text-sm font-semibold text-[#F8FAFC]">{node.label}</p>
                            <p className="text-[11px] text-[#94A3B8]">{node.meta}</p>
                          </div>
                        </div>
                        <span className="font-mono text-[11px] text-sky-300">0{idx + 1}</span>
                      </motion.div>

                      {idx < pipelineNodes.length - 1 && (
                        <div className="flex justify-center py-0.5" aria-hidden="true">
                          <motion.div
                            animate={{ opacity: [0.35, 1, 0.35] }}
                            transition={{ duration: 2.2, repeat: Infinity, delay: idx * 0.35 }}
                            className="h-3 w-0.5 rounded-full bg-gradient-to-b from-[#6366F1] to-[#38BDF8]"
                          />
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        </section>

        {/* Full-Bleed Indigo-Violet Editorial Statement Banner */}
        <section className="mx-auto max-w-6xl px-4 pt-12 sm:px-6">
          <motion.div
            whileHover={{ y: -3 }}
            transition={{ duration: 0.22 }}
            className="relative overflow-hidden rounded-3xl border border-indigo-400/30 bg-gradient-to-r from-[#1E1B4B] via-[#312E81] to-[#1E293B] p-8 shadow-2xl shadow-indigo-950/50 sm:p-10"
          >
            <div
              className="pointer-events-none absolute inset-0 opacity-35"
              style={{
                backgroundImage: 'radial-gradient(rgba(255,255,255,0.18) 1px, transparent 1px)',
                backgroundSize: '20px 20px',
              }}
              aria-hidden="true"
            />
            <div className="relative flex flex-col justify-between gap-6 md:flex-row md:items-center">
              <div className="max-w-2xl space-y-2">
                <p className="text-xs font-semibold uppercase tracking-[0.18em] text-amber-300">
                  Engineering Standard · Zero Hallucination Policy
                </p>
                <p className="text-xl font-semibold leading-snug text-[#F8FAFC] sm:text-2xl">
                  &ldquo;Every study plan, interview score, and RAG citation is verified against your
                  actual syllabus DAG and indexed knowledge chunks.&rdquo;
                </p>
              </div>
              <div className="flex shrink-0 items-center gap-3">
                <div className="rounded-2xl border border-white/15 bg-black/25 px-4 py-3 text-right backdrop-blur-md">
                  <p className="font-mono text-2xl font-bold text-amber-300">27 · 201</p>
                  <p className="text-[11px] text-slate-300">Canonical Topics &amp; Subtopics</p>
                </div>
              </div>
            </div>
          </motion.div>
        </section>

        {/* Interactive Metrics & Isometric 3D Activity Bars */}
        <section id="metrics" className="mx-auto max-w-6xl px-4 pt-12 sm:px-6">
          <div className="grid gap-6 lg:grid-cols-2">
            <Card className="p-6">
              <div className="mb-4 flex items-center justify-between">
                <div>
                  <h2 className="text-base font-semibold text-[#F8FAFC]">
                    Placement Readiness Breakdown
                  </h2>
                  <p className="text-xs text-[#94A3B8]">
                    Deduplicated canonical progress weighted across enrolled tracks
                  </p>
                </div>
                <span className="rounded-full bg-[#F59E0B] px-2.5 py-0.5 text-xs font-semibold text-[#07090F]">
                  Readiness Engine
                </span>
              </div>

              <div className="space-y-4">
                {[
                  { label: 'Common Foundation (DSA · SQL · OS · CN)', pct: 84 },
                  { label: 'Backend / AI Track Depth & System Blueprints', pct: 76 },
                  { label: 'Mock Interview Rubric Consistency', pct: 81 },
                ].map((row) => (
                  <div key={row.label} className="space-y-1.5">
                    <div className="flex justify-between text-xs">
                      <span className="text-slate-300">{row.label}</span>
                      <span className="font-mono font-semibold text-sky-300">{row.pct}%</span>
                    </div>
                    <div className="h-2 w-full overflow-hidden rounded-full bg-white/10">
                      <motion.div
                        initial={{ width: `${row.pct}%` }}
                        whileHover={{ filter: 'brightness(1.18)' }}
                        className="h-full rounded-full bg-gradient-to-r from-[#6366F1] to-[#38BDF8]"
                        style={{ width: `${row.pct}%` }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            </Card>

            <Card className="p-6">
              <div className="mb-4 flex items-center justify-between">
                <div>
                  <h2 className="text-base font-semibold text-[#F8FAFC]">
                    Isometric Weekly Study Cadence
                  </h2>
                  <p className="text-xs text-[#94A3B8]">
                    Hover bars to inspect focused preparation telemetry
                  </p>
                </div>
                <Badge variant="default">Streak Telemetry</Badge>
              </div>

              <div className="flex h-40 items-end justify-between gap-2.5 rounded-2xl border border-white/10 bg-[#0B0F1A]/80 px-4 pb-4 pt-6">
                {weeklyIsometricBars.map((bar) => (
                  <div key={bar.day} className="group flex flex-1 flex-col items-center gap-2">
                    <motion.div
                      whileHover={{ y: -6, scaleY: 1.05 }}
                      transition={{ duration: 0.18 }}
                      title={`${bar.day}: ${bar.mins} min focused study`}
                      className="relative w-full max-w-[34px] origin-bottom rounded-t-xl border border-indigo-400/35 bg-gradient-to-t from-[#4F46E5] via-[#6366F1] to-[#38BDF8] shadow-md shadow-indigo-500/20 group-hover:border-sky-300 group-hover:shadow-sky-400/30"
                      style={{ height: `${bar.pct}%` }}
                    >
                      <span className="pointer-events-none absolute -top-5 left-1/2 -translate-x-1/2 font-mono text-[10px] text-sky-300 opacity-0 transition-opacity group-hover:opacity-100">
                        {bar.mins}m
                      </span>
                    </motion.div>
                    <span className="text-[11px] font-medium text-[#94A3B8] group-hover:text-[#F8FAFC]">
                      {bar.day}
                    </span>
                  </div>
                ))}
              </div>
            </Card>
          </div>
        </section>

        {/* Platform Architecture Cards */}
        <section id="architecture" className="mx-auto max-w-6xl px-4 py-14 sm:px-6">
          <div className="mb-8 space-y-2">
            <h2 className="text-2xl font-semibold tracking-tight text-[#F8FAFC]">
              Platform Architecture
            </h2>
            <p className="text-sm text-[#94A3B8]">
              Designed as a modular, role-isolated preparation system built phase by phase.
            </p>
          </div>
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {capabilities.map((item) => {
              const Icon = item.icon;
              return (
                <Card key={item.title} className="transition-transform duration-200 hover:-translate-y-1">
                  <CardHeader>
                    <div className="mb-2 flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-500/15 text-indigo-300">
                      <Icon className="h-4 w-4" />
                    </div>
                    <CardTitle className="text-base text-[#F8FAFC]">{item.title}</CardTitle>
                    <CardDescription className="text-[#94A3B8]">{item.description}</CardDescription>
                  </CardHeader>
                </Card>
              );
            })}
            <Card className="border-dashed border-indigo-400/30 transition-transform duration-200 hover:-translate-y-1">
              <CardHeader>
                <CardTitle className="text-base text-[#F8FAFC]">Current Release: Phase 1</CardTitle>
                <CardDescription className="text-[#94A3B8]">
                  Account registration, secure JWT + HttpOnly refresh authentication, email
                  verification, password recovery, role-based access control, and student profile
                  management are live.
                </CardDescription>
              </CardHeader>
              <CardContent>
                <Button asChild variant="outline" size="sm">
                  <Link to={isAuthenticated ? '/app/profile' : '/register'}>
                    {isAuthenticated ? 'Manage Profile' : 'Create Student Account'}
                  </Link>
                </Button>
              </CardContent>
            </Card>
          </div>
        </section>
      </main>

      <footer className="relative z-10 border-t border-white/10 bg-[#0B0F1A]/80 py-6 backdrop-blur-xl">
        <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-2 px-4 text-xs text-[#94A3B8] sm:flex-row sm:px-6">
          <span>PlacementCopilot · Built for disciplined technical career preparation</span>
          <span>Spring Boot · PostgreSQL · React + TypeScript</span>
        </div>
      </footer>
    </div>
  );
}
