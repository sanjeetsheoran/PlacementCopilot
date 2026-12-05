import { Link } from 'react-router-dom';
import { Compass } from 'lucide-react';
import { AmbientMotionCanvas } from '@/components/shared/AmbientMotionCanvas';
import { ThemeToggle } from '@/components/shared/ThemeToggle';
import type { ReactNode } from 'react';

export function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <div className="relative flex min-h-screen flex-col text-[#F8FAFC]">
      <AmbientMotionCanvas />
      <header className="relative z-10 border-b border-white/10 bg-[#0B0F1A]/75 backdrop-blur-2xl">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6">
          <Link to="/" className="flex items-center gap-2.5 font-semibold tracking-tight text-[#F8FAFC]">
            <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-gradient-to-br from-[#6366F1] to-[#7C3AED] text-white shadow-md shadow-indigo-500/25">
              <Compass className="h-4 w-4" />
            </span>
            <span>PlacementCopilot</span>
          </Link>
          <ThemeToggle />
        </div>
      </header>
      <main className="relative z-10 flex flex-1 items-center justify-center px-4 py-10 sm:px-6">
        <div className="w-full max-w-md">{children}</div>
      </main>
    </div>
  );
}
