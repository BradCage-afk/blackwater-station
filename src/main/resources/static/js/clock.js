// Keeps the run timer ticking between page loads. The server's time is the one that counts.
for (const clock of document.querySelectorAll('[data-elapsed]')) {
  if (clock.dataset.over === 'true') continue;
  const start = performance.now() - Number(clock.dataset.elapsed);
  const tick = () => {
    const seconds = Math.floor((performance.now() - start) / 1000);
    clock.textContent = `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`;
  };
  tick();
  setInterval(tick, 250);
}
