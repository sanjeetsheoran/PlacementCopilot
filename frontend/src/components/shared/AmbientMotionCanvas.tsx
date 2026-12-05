import { useEffect, useRef } from 'react';

interface RibbonSpec {
  baseYRatio: number;
  amplitude: number;
  frequency: number;
  speed: number;
  phase: number;
  parallaxFactor: number;
  colorStart: string;
  colorMid: string;
  lineWidth: number;
}

const RIBBONS: RibbonSpec[] = [
  {
    baseYRatio: 0.24,
    amplitude: 56,
    frequency: 0.0024,
    speed: 0.00055,
    phase: 0.4,
    parallaxFactor: 18,
    colorStart: 'rgba(99, 102, 241, 0.16)',
    colorMid: 'rgba(124, 58, 237, 0.12)',
    lineWidth: 160,
  },
  {
    baseYRatio: 0.52,
    amplitude: 68,
    frequency: 0.0019,
    speed: 0.00042,
    phase: 2.1,
    parallaxFactor: 26,
    colorStart: 'rgba(56, 189, 248, 0.10)',
    colorMid: 'rgba(99, 102, 241, 0.14)',
    lineWidth: 190,
  },
  {
    baseYRatio: 0.78,
    amplitude: 48,
    frequency: 0.0028,
    speed: 0.00062,
    phase: 4.0,
    parallaxFactor: 14,
    colorStart: 'rgba(124, 58, 237, 0.13)',
    colorMid: 'rgba(56, 189, 248, 0.09)',
    lineWidth: 150,
  },
];

export function AmbientMotionCanvas() {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (
      !canvas ||
      typeof window === 'undefined' ||
      (typeof navigator !== 'undefined' && /jsdom/i.test(navigator.userAgent))
    ) {
      return;
    }

    let ctx: CanvasRenderingContext2D | null = null;
    try {
      ctx = canvas.getContext('2d');
    } catch {
      ctx = null;
    }
    if (!ctx) {
      return;
    }

    const reducedMotion =
      typeof window.matchMedia === 'function' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    let width = window.innerWidth;
    let height = window.innerHeight;
    let rafId = 0;

    const cursor = {
      targetX: width * 0.5,
      targetY: height * 0.35,
      x: width * 0.5,
      y: height * 0.35,
    };

    const resize = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = window.innerWidth;
      height = window.innerHeight;
      canvas.width = Math.max(1, Math.floor(width * dpr));
      canvas.height = Math.max(1, Math.floor(height * dpr));
      ctx!.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    const onMouseMove = (e: MouseEvent) => {
      cursor.targetX = e.clientX;
      cursor.targetY = e.clientY;
    };

    resize();
    window.addEventListener('resize', resize, { passive: true });
    window.addEventListener('mousemove', onMouseMove, { passive: true });

    const drawFrame = (timeMs: number) => {
      cursor.x += (cursor.targetX - cursor.x) * 0.08;
      cursor.y += (cursor.targetY - cursor.y) * 0.08;

      const normX = width > 0 ? cursor.x / width - 0.5 : 0;
      const normY = height > 0 ? cursor.y / height - 0.5 : 0;

      ctx!.clearRect(0, 0, width, height);

      // Soft cursor-reactive indigo-cyan spotlight glow
      const spotlightRadius = Math.max(width, height) * 0.42;
      const spotlight = ctx!.createRadialGradient(
        cursor.x,
        cursor.y,
        0,
        cursor.x,
        cursor.y,
        spotlightRadius
      );
      spotlight.addColorStop(0, 'rgba(99, 102, 241, 0.14)');
      spotlight.addColorStop(0.45, 'rgba(56, 189, 248, 0.06)');
      spotlight.addColorStop(1, 'rgba(7, 9, 15, 0)');
      ctx!.fillStyle = spotlight;
      ctx!.fillRect(0, 0, width, height);

      // Flowing aurora silk ribbons with subtle 3D parallax offset
      const t = reducedMotion ? 0 : timeMs;
      for (const ribbon of RIBBONS) {
        const pxOffsetX = normX * ribbon.parallaxFactor;
        const pxOffsetY = normY * ribbon.parallaxFactor;
        const baseY = height * ribbon.baseYRatio + pxOffsetY;

        const grad = ctx!.createLinearGradient(0, baseY - 80, width, baseY + 80);
        grad.addColorStop(0, 'rgba(99, 102, 241, 0)');
        grad.addColorStop(0.3, ribbon.colorStart);
        grad.addColorStop(0.65, ribbon.colorMid);
        grad.addColorStop(1, 'rgba(56, 189, 248, 0)');

        ctx!.save();
        ctx!.beginPath();
        ctx!.lineWidth = ribbon.lineWidth;
        ctx!.lineCap = 'round';
        ctx!.strokeStyle = grad;

        const step = Math.max(36, Math.floor(width / 24));
        for (let x = -step; x <= width + step; x += step) {
          const wave1 = Math.sin((x + pxOffsetX) * ribbon.frequency + t * ribbon.speed + ribbon.phase);
          const wave2 = Math.cos((x - pxOffsetX) * ribbon.frequency * 0.65 - t * ribbon.speed * 0.8);
          const y = baseY + wave1 * ribbon.amplitude + wave2 * (ribbon.amplitude * 0.45);
          if (x === -step) {
            ctx!.moveTo(x, y);
          } else {
            ctx!.lineTo(x, y);
          }
        }
        ctx!.stroke();
        ctx!.restore();
      }

      if (!reducedMotion) {
        rafId = window.requestAnimationFrame(drawFrame);
      }
    };

    drawFrame(0);

    return () => {
      if (rafId) {
        window.cancelAnimationFrame(rafId);
      }
      window.removeEventListener('resize', resize);
      window.removeEventListener('mousemove', onMouseMove);
    };
  }, []);

  return (
    <div
      className="obsidian-dot-matrix pointer-events-none fixed inset-0 z-0 overflow-hidden"
      aria-hidden="true"
    >
      <canvas ref={canvasRef} className="h-full w-full opacity-95" />
    </div>
  );
}
