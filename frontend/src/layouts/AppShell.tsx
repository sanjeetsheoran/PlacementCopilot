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
  Search,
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

  const mainNavItems = [
    { to: '/app', label: 'Workspace', icon: LayoutDashboard, end: true },
    { to: '/app/domains', label: 'Career Domains', icon: Layers, end: false },
    { to: '/app/roadmap', label: 'My Roadmaps', icon: Map, end: false },
    { to: '/app/productivity', label: 'Productivity & Streaks', icon: Flame, end: false },
  ];

  const preparationNavItems = [
    { to: '/app/ai', label: 'AI Career Coach', icon: Sparkles, end: false },
    { to: '/app/resumes', label: 'Resume & JD Match', icon: FileText, end: false },
    { to: '/app/applications', label: 'Job Tracker', icon: Briefcase, end: false },
  ];

  const workspaceNavItems = [
    { to: '/app/vault', label: 'Completed Vault', icon: Archive, end: false },
    { to: '/app/profile', label: 'Profile & Security', icon: UserCog, end: false },
  ];

  const notificationsItem = {
    to: '/app/notifications',
    label: 'Notifications',
    icon: Bell,
    end: false,
  };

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

  const initials = (user?.fullName || 'PC')
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() ?? '')
    .join('');

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    cn(
      'flex items-center gap-3 rounded-xl px-3 py-2 text-sm font-medium transition-all duration-150',
      isActive
        ? 'bg-white text-[#1f1917] font-semibold shadow-sm'
        : 'text-white/75 hover:bg-white/10 hover:text-white'
    );

  const renderSection = (
    title: string,
    items: Array<{ to: string; label: string; icon: typeof LayoutDashboard; end: boolean }>,
    closeOnClick = false
  ) => (
    <div className="space-y-1">
      <p className="px-3 pb-1 text-[10px] font-semibold uppercase tracking-[0.14em] text-white/45">
        {title}
      </p>
      {items.map((item) => {
        const Icon = item.icon;
        return (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.end}
            onClick={closeOnClick ? () => setMobileMenuOpen(false) : undefined}
            className={navLinkClass}
          >
            <Icon className="h-4 w-4 shrink-0" />
            <span className="truncate">{item.label}</span>
          </NavLink>
        );
      })}
    </div>
  );

  const NotificationsIcon = notificationsItem.icon;

  return (
    <div className="v63-ambient-viewport flex min-h-screen gap-4 p-2 sm:p-4 lg:p-5">
      {/* Desktop Floating Frosted Espresso Sidebar */}
      <aside className="hidden w-64 shrink-0 flex-col rounded-[24px] border border-white/15 bg-[#362620]/80 text-white shadow-2xl backdrop-blur-2xl md:flex">
        <div className="space-y-3 border-b border-white/10 p-4">
          <div className="flex items-center gap-2.5 px-1">
            <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-gradient-to-br from-[#802339] to-[#49121f] text-white shadow-sm">
              <Compass className="h-4 w-4" />
            </span>
            <span className="font-semibold tracking-tight text-white">PlacementCopilot</span>
          </div>

          <Link
            to="/app/roadmap"
            className="flex items-center justify-between rounded-xl border border-white/10 bg-white/10 px-3 py-1.5 text-xs text-white/70 transition-colors hover:bg-white/15 hover:text-white"
          >
            <span className="flex items-center gap-2">
              <Search className="h-3.5 w-3.5" />
              <span>Quick jump roadmap...</span>
            </span>
            <span className="rounded bg-white/10 px-1.5 py-0.5 font-mono text-[10px] text-white/70">
              ↗
            </span>
          </Link>
        </div>

        <nav className="flex-1 space-y-5 overflow-y-auto p-3" aria-label="Primary Navigation">
          {renderSection('MAIN', mainNavItems)}
          {renderSection('PREPARATION', preparationNavItems)}
          {renderSection('WORKSPACE', workspaceNavItems)}

          {adminNavItems.length > 0 && (
            <div className="border-t border-white/10 pt-4">
              {renderSection('ADMINISTRATION', adminNavItems)}
            </div>
          )}
        </nav>

        <div className="space-y-3 border-t border-white/10 p-3">
          <NavLink to={notificationsItem.to} end={notificationsItem.end} className={navLinkClass}>
            <NotificationsIcon className="h-4 w-4 shrink-0" />
            <span>{notificationsItem.label}</span>
          </NavLink>

          <div className="rounded-2xl border border-white/10 bg-black/20 p-3">
            <div className="mb-2.5 flex items-center gap-2.5">
              <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-[#802339] to-[#49121f] text-xs font-semibold text-white">
                {initials}
              </span>
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-medium text-white">{user?.fullName}</p>
                <p className="truncate text-[11px] text-white/60">{user?.email}</p>
              </div>
            </div>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              className="w-full justify-center rounded-xl border border-white/10 bg-white/10 text-white hover:bg-white/20 hover:text-white"
              onClick={handleLogout}
            >
              <LogOut className="h-3.5 w-3.5" />
              Sign out
            </Button>
          </div>
        </div>
      </aside>

      {/* Mobile Drawer */}
      {mobileMenuOpen && (
        <div className="fixed inset-0 z-50 flex md:hidden">
          <div
            className="fixed inset-0 bg-black/60 backdrop-blur-sm"
            onClick={() => setMobileMenuOpen(false)}
            aria-hidden="true"
          />
          <div className="relative z-10 flex w-72 flex-col border-r border-white/15 bg-[#2e201b]/95 text-white shadow-2xl backdrop-blur-2xl">
            <div className="flex h-16 items-center justify-between border-b border-white/10 px-4">
              <Link
                to="/app"
                className="flex items-center gap-2 font-semibold text-white"
                onClick={() => setMobileMenuOpen(false)}
              >
                <span className="flex h-7 w-7 items-center justify-center rounded-lg bg-gradient-to-br from-[#802339] to-[#49121f] text-white">
                  <Compass className="h-4 w-4" />
                </span>
                <span>PlacementCopilot</span>
              </Link>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="text-white hover:bg-white/10 hover:text-white"
                aria-label="Close navigation menu"
                onClick={() => setMobileMenuOpen(false)}
              >
                <X className="h-4 w-4" />
              </Button>
            </div>
            <nav className="flex-1 space-y-5 overflow-y-auto p-3">
              {renderSection('MAIN', mainNavItems, true)}
              {renderSection('PREPARATION', preparationNavItems, true)}
              {renderSection('WORKSPACE', [...workspaceNavItems, notificationsItem], true)}

              {adminNavItems.length > 0 && (
                <div className="border-t border-white/10 pt-4">
                  {renderSection('ADMINISTRATION', adminNavItems, true)}
                </div>
              )}
            </nav>
            <div className="border-t border-white/10 p-4">
              <Button
                type="button"
                variant="ghost"
                size="sm"
                className="w-full rounded-xl border border-white/10 bg-white/10 text-white hover:bg-white/20 hover:text-white"
                onClick={handleLogout}
              >
                <LogOut className="h-3.5 w-3.5" />
                Sign out
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* Main Warm-Ivory Frosted Canvas */}
      <div className="flex min-w-0 flex-1 flex-col overflow-hidden rounded-[28px] border border-white/50 bg-[#f4eee8]/92 text-[#211917] shadow-2xl backdrop-blur-xl dark:border-white/10 dark:bg-[#1b1513]/92 dark:text-[#f5efe9]">
        <header className="flex h-16 items-center justify-between border-b border-black/5 bg-white/40 px-4 backdrop-blur-md sm:px-6 dark:border-white/10 dark:bg-black/20">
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
          <div className="mx-auto max-w-6xl space-y-6">
            {user && !user.emailVerified && (
              <Alert variant="warning" className="flex flex-wrap items-center justify-between gap-3 rounded-2xl">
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
