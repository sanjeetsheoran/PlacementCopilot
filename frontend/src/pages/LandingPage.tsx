import { Link } from 'react-router-dom';
import {
  ArrowRight,
  BookOpenCheck,
  Briefcase,
  Compass,
  FileSearch,
  GitBranch,
  Sparkles,
} from 'lucide-react';
import { useAuth } from '@/features/auth/AuthContext';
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

export function LandingPage() {
  const { isAuthenticated, isAdmin } = useAuth();
  const workspacePath = isAdmin ? '/admin' : '/app';

  return (
    <div className="flex min-h-screen flex-col bg-background">
      <header className="border-b bg-card/80 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6">
          <Link to="/" className="flex items-center gap-2.5 font-semibold tracking-tight">
            <span className="flex h-8 w-8 items-center justify-center rounded-md bg-primary text-primary-foreground">
              <Compass className="h-4 w-4" />
            </span>
            <span>PlacementCopilot</span>
          </Link>

          <div className="flex items-center gap-2 sm:gap-3">
            <ThemeToggle />
            {isAuthenticated ? (
              <Button asChild size="sm">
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
                <Button asChild size="sm">
                  <Link to="/register">Create account</Link>
                </Button>
              </>
            )}
          </div>
        </div>
      </header>

      <main className="flex-1">
        <section className="border-b bg-card/40">
          <div className="mx-auto max-w-6xl px-4 py-16 sm:px-6 sm:py-24">
            <div className="max-w-3xl space-y-6">
              <Badge variant="outline">Phase 1 Foundation · Multi-User Platform</Badge>
              <h1 className="text-3xl font-bold tracking-tight text-foreground sm:text-5xl">
                Structured placement preparation from syllabus mastery to job offers.
              </h1>
              <p className="text-base leading-relaxed text-muted-foreground sm:text-lg">
                PlacementCopilot gives students a single, disciplined workspace to sequence technical
                topics by prerequisites, maintain daily preparation streaks, practice interviews,
                analyze resumes against job descriptions, and track applications.
              </p>
              <div className="flex flex-wrap items-center gap-3 pt-2">
                {isAuthenticated ? (
                  <Button asChild size="lg">
                    <Link to={workspacePath}>
                      Go to your workspace
                      <ArrowRight className="h-4 w-4" />
                    </Link>
                  </Button>
                ) : (
                  <>
                    <Button asChild size="lg">
                      <Link to="/register">
                        Get started as a Student
                        <ArrowRight className="h-4 w-4" />
                      </Link>
                    </Button>
                    <Button asChild variant="outline" size="lg">
                      <Link to="/login">Sign in to existing account</Link>
                    </Button>
                  </>
                )}
              </div>
            </div>
          </div>
        </section>

        <section className="mx-auto max-w-6xl px-4 py-14 sm:px-6">
          <div className="mb-8 space-y-2">
            <h2 className="text-2xl font-semibold tracking-tight">Platform Architecture</h2>
            <p className="text-sm text-muted-foreground">
              Designed as a modular, role-isolated preparation system built phase by phase.
            </p>
          </div>
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {capabilities.map((item) => {
              const Icon = item.icon;
              return (
                <Card key={item.title}>
                  <CardHeader>
                    <div className="mb-2 flex h-9 w-9 items-center justify-center rounded-md bg-primary/10 text-primary">
                      <Icon className="h-4 w-4" />
                    </div>
                    <CardTitle className="text-base">{item.title}</CardTitle>
                    <CardDescription>{item.description}</CardDescription>
                  </CardHeader>
                </Card>
              );
            })}
            <Card className="border-dashed">
              <CardHeader>
                <CardTitle className="text-base">Current Release: Phase 1</CardTitle>
                <CardDescription>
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

      <footer className="border-t bg-card/50 py-6">
        <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-2 px-4 text-xs text-muted-foreground sm:flex-row sm:px-6">
          <span>PlacementCopilot · Built for disciplined technical career preparation</span>
          <span>Spring Boot · PostgreSQL · React + TypeScript</span>
        </div>
      </footer>
    </div>
  );
}
