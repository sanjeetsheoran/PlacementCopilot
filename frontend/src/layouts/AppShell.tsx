import { useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  Archive,
  Bell,
  BookOpen,
  Briefcase,
  Compass,
  Database,
  FileText,
  Flame,
  GitBranch,
  History,
  Layers,
  LayoutDashboard,
  LogOut,
  Map,
  Menu,
  Shield,
  ShieldCheck,
  Sliders,
  Sparkles,
  UserCog,
  Users,
  X,
} from 'lucide-react';
import { useAuth } from '@/features/auth/AuthContext';
import { NotificationBellPopover } from '@/features/notifications/NotificationBellPopover';
import { ThemeToggle } from '@/components/shared/ThemeToggle';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Alert } from '@/components/ui/alert';
import { cn } from '@/lib/utils';

export function AppShell() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const studentNavItems = [
    { to: '/app', label: 'Workspace', icon: LayoutDashboard, end: true },
    { to: '/app/domains', label: 'Career Domains', icon: Layers, end: false },
    { to: '/app/roadmap', label: 'My Roadmaps', icon: Map, end: false },
    { to: '/app/productivity', label: 'Productivity & Streaks', icon: Flame, end: false },
    { to: '/app/ai', label: 'AI Career Coach', icon: Sparkles, end: false },
    { to: '/app/resumes', label: 'Resume & JD Match', icon: FileText, end: false },
    { to: '/app/applications', label: 'Job Tracker', icon: Briefcase, end: false },
    { to: '/app/notifications', label: 'Notifications', icon: Bell, end: false },
    { to: '/app/vault', label: 'Completed Vault', icon: Archive, end: false },
    { to: '/app/profile', label: 'Profile & Security', icon: UserCog, end: false },
  ];

  const adminNavItems = isAdmin
    ? [
        { to: '/admin', label: 'Overview & Analytics', icon: ShieldCheck, end: true },
        { to: '/admin/students', label: 'Students', icon: Users, end: false },
        { to: '/admin/domains', label: 'Domains', icon: Shield, end: false },
        { to: '/admin/syllabus', label: 'Syllabus Builder', icon: BookOpen, end: false },
        { to: '/admin/prerequisites', label: 'Prerequisites', icon: GitBranch, end: false },
        { to: '/admin/versions', label: 'Syllabus Versions', icon: Layers, end: false },
        { to: '/admin/knowledge', label: 'Knowledge Base (RAG)', icon: Database, end: false },
        { to: '/admin/ai-configs', label: 'AI Configs', icon: Sliders, end: false },
        { to: '/admin/audit-logs', label: 'Audit Logs', icon: History, end: false },
      ]
    : [];

  return (
    <div className="flex min-h-screen bg-background">
      {/* Desktop Sidebar */}
      <aside className="hidden w-64 shrink-0 border-r bg-card md:flex md:flex-col">
        <div className="flex h-16 items-center gap-2.5 border-b px-5">
          <span className="flex h-8 w-8 items-center justify-center rounded-md bg-primary text-primary-foreground">
            <Compass className="h-4 w-4" />
          </span>
          <span className="font-semibold tracking-tight">PlacementCopilot</span>
        </div>
        <nav className="flex-1 space-y-4 overflow-y-auto p-3" aria-label="Primary Navigation">
          <div className="space-y-1">
            {studentNavItems.map((item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  className={({ isActive }) =>
                    cn(
                      'flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium transition-colors',
                      isActive
                        ? 'bg-primary/10 text-primary'
                        : 'text-muted-foreground hover:bg-muted hover:text-foreground'
                    )
                  }
                >
                  <Icon className="h-4 w-4" />
                  {item.label}
                </NavLink>
              );
            })}
          </div>

          {adminNavItems.length > 0 && (
            <div className="space-y-1 border-t pt-3">
              <p className="px-3 pb-1 text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                Administration
              </p>
              {adminNavItems.map((item) => {
                const Icon = item.icon;
                return (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    end={item.end}
                    className={({ isActive }) =>
                      cn(
                        'flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium transition-colors',
                        isActive
                          ? 'bg-primary/10 text-primary'
                          : 'text-muted-foreground hover:bg-muted hover:text-foreground'
                      )
                    }
                  >
                    <Icon className="h-4 w-4" />
                    {item.label}
                  </NavLink>
                );
              })}
            </div>
          )}
        </nav>
        <div className="border-t p-4">
          <div className="mb-3 space-y-1">
            <p className="truncate text-sm font-medium">{user?.fullName}</p>
            <p className="truncate text-xs text-muted-foreground">{user?.email}</p>
          </div>
          <Button type="button" variant="outline" size="sm" className="w-full" onClick={handleLogout}>
            <LogOut className="h-3.5 w-3.5" />
            Sign out
          </Button>
        </div>
      </aside>

      {/* Mobile Drawer */}
      {mobileMenuOpen && (
        <div className="fixed inset-0 z-50 flex md:hidden">
          <div
            className="fixed inset-0 bg-black/50"
            onClick={() => setMobileMenuOpen(false)}
            aria-hidden="true"
          />
          <div className="relative z-10 flex w-64 flex-col bg-card shadow-xl">
            <div className="flex h-16 items-center justify-between border-b px-4">
              <Link to="/app" className="flex items-center gap-2 font-semibold">
                <Compass className="h-4 w-4 text-primary" />
                <span>PlacementCopilot</span>
              </Link>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                aria-label="Close navigation menu"
                onClick={() => setMobileMenuOpen(false)}
              >
                <X className="h-4 w-4" />
              </Button>
            </div>
            <nav className="flex-1 space-y-4 overflow-y-auto p-3">
              <div className="space-y-1">
                {studentNavItems.map((item) => {
                  const Icon = item.icon;
                  return (
                    <NavLink
                      key={item.to}
                      to={item.to}
                      end={item.end}
                      onClick={() => setMobileMenuOpen(false)}
                      className={({ isActive }) =>
                        cn(
                          'flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium',
                          isActive
                            ? 'bg-primary/10 text-primary'
                            : 'text-muted-foreground hover:bg-muted hover:text-foreground'
                        )
                      }
                    >
                      <Icon className="h-4 w-4" />
                      {item.label}
                    </NavLink>
                  );
                })}
              </div>

              {adminNavItems.length > 0 && (
                <div className="space-y-1 border-t pt-3">
                  <p className="px-3 pb-1 text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                    Administration
                  </p>
                  {adminNavItems.map((item) => {
                    const Icon = item.icon;
                    return (
                      <NavLink
                        key={item.to}
                        to={item.to}
                        end={item.end}
                        onClick={() => setMobileMenuOpen(false)}
                        className={({ isActive }) =>
                          cn(
                            'flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium',
                            isActive
                              ? 'bg-primary/10 text-primary'
                              : 'text-muted-foreground hover:bg-muted hover:text-foreground'
                          )
                        }
                      >
                        <Icon className="h-4 w-4" />
                        {item.label}
                      </NavLink>
                    );
                  })}
                </div>
              )}
            </nav>
            <div className="border-t p-4">
              <Button type="button" variant="outline" size="sm" className="w-full" onClick={handleLogout}>
                <LogOut className="h-3.5 w-3.5" />
                Sign out
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* Main Column */}
      <div className="flex flex-1 flex-col">
        <header className="flex h-16 items-center justify-between border-b bg-card px-4 sm:px-6">
          <div className="flex items-center gap-3">
            <Button
              type="button"
              variant="ghost"
              size="icon"
              className="md:hidden"
              aria-label="Open navigation menu"
              onClick={() => setMobileMenuOpen(true)}
            >
              <Menu className="h-5 w-5" />
            </Button>
            <Badge variant={isAdmin ? 'default' : 'secondary'}>
              {isAdmin ? 'Administrator' : 'Student'}
            </Badge>
          </div>
          <div className="flex items-center gap-2">
            {!isAdmin && <NotificationBellPopover />}
            <ThemeToggle />
          </div>
        </header>

        <main className="flex-1 p-4 sm:p-6 lg:p-8">
          <div className="mx-auto max-w-5xl space-y-6">
            {user && !user.emailVerified && (
              <Alert variant="warning" className="flex flex-wrap items-center justify-between gap-3">
                <span>
                  Your email address (<strong>{user.email}</strong>) is not verified yet.
                </span>
                <Button asChild size="sm" variant="outline">
                  <Link to="/app/profile">Verify in Profile Settings</Link>
                </Button>
              </Alert>
            )}
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
