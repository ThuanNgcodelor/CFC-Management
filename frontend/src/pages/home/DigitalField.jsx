import React, { useEffect, useRef } from 'react';
import { createDigitalField } from './digitalFieldScene';

const STILL_FRAME_SECONDS = 2;

export function DigitalField({ caption = 'Nông nghiệp × Công nghệ' }) {
  const canvasRef = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    const scene = createDigitalField(canvas, '/logo2.png');
    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
    let frame = 0;
    let visible = false;
    let elapsed = 0;
    let previous = 0;

    const loop = (now) => {
      elapsed += previous ? Math.min(now - previous, 50) / 1000 : 0;
      previous = now;
      scene.render(elapsed);
      frame = requestAnimationFrame(loop);
    };
    // Dừng vẽ khi cuộn khỏi màn hình, đổi tab hoặc người dùng tắt chuyển động.
    const sync = () => {
      cancelAnimationFrame(frame);
      previous = 0;
      if (!visible || document.hidden) return;
      if (reducedMotion.matches) scene.render(STILL_FRAME_SECONDS, 1);
      else frame = requestAnimationFrame(loop);
    };
    const resizeObserver = new ResizeObserver(() => {
      scene.resize();
      sync();
    });
    const viewObserver = new IntersectionObserver(([entry]) => {
      visible = entry.isIntersecting;
      sync();
    });
    const move = (event) => scene.point((event.clientX / window.innerWidth - 0.5) * 2, (event.clientY / window.innerHeight - 0.5) * 2);

    let disposed = false;
    scene.ready.then(() => { if (!disposed) sync(); });
    resizeObserver.observe(canvas);
    viewObserver.observe(canvas);
    window.addEventListener('pointermove', move, { passive: true });
    document.addEventListener('visibilitychange', sync);
    reducedMotion.addEventListener('change', sync);
    return () => {
      disposed = true;
      visible = false;
      cancelAnimationFrame(frame);
      resizeObserver.disconnect();
      viewObserver.disconnect();
      window.removeEventListener('pointermove', move);
      document.removeEventListener('visibilitychange', sync);
      reducedMotion.removeEventListener('change', sync);
    };
  }, []);

  return (
    <figure className="relative hidden overflow-hidden rounded-3xl bg-[#03140d] shadow-[0_30px_80px_rgb(11_47_31_/_35%)] ring-1 ring-emerald-300/20 lg:block" aria-hidden="true">
      <canvas ref={canvasRef} className="block aspect-[1/1] w-full" />
      <figcaption className="pointer-events-none absolute inset-x-0 bottom-0 flex items-center justify-between bg-gradient-to-t from-[#03140d] px-7 pb-6 pt-16 text-xs font-bold uppercase tracking-[0.16em] text-white/90">
        <span>{caption}</span>
        <span className="h-2 w-2 rounded-full bg-lime-300 shadow-[0_0_14px_4px_rgb(190_242_100_/_60%)]" />
      </figcaption>
    </figure>
  );
}
