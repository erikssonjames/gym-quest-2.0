// Scrolling is levelling up: the card at the bottom of the screen climbs from level 1 to the last
// rank, and is at the rank of the section that is being read. It is decoration. Without this
// script, or with reduced motion, the card is not there and nothing is missing from the page.
const card = document.querySelector('.climb');
const ranks = JSON.parse(card.dataset.ranks);
const last = ranks[ranks.length - 1];
const grounds = [...card.querySelectorAll('[data-rank]')];
const levelText = card.querySelector('.climb-level');
const nextText = card.querySelector('.climb-next');
const bar = card.querySelector('.climb-bar');
const stops = [...document.querySelectorAll('[data-level]')];
const still = matchMedia('(prefers-reduced-motion: reduce)');

let points = [];
let shown = 0;
let waiting = false;

/** Where on the page each section's level is reached: when it has come up to the middle. */
function measure() {
  const end = document.documentElement.scrollHeight - innerHeight;
  points = [[0, 1]];
  for (const stop of stops) {
    const at = stop.getBoundingClientRect().top + scrollY - innerHeight / 2;
    if (at > points[points.length - 1][0] && at < end) {
      points.push([at, Number(stop.dataset.level)]);
    }
  }
  points.push([Math.max(end - 8, 1), last.level]);
  draw();
}

function levelAt(y) {
  for (let i = 1; i < points.length; i++) {
    const [from, low] = points[i - 1];
    const [to, high] = points[i];
    if (y < to) {
      return Math.max(1, low + ((y - from) / (to - from)) * (high - low));
    }
  }
  return last.level;
}

function draw() {
  waiting = false;
  const exact = levelAt(scrollY);
  const level = Math.floor(exact);
  const index = ranks.findLastIndex((rank) => rank.level <= level);
  const rank = ranks[index];
  const next = ranks[index + 1];
  bar.style.transform = `scaleX(${next ? (exact - rank.level) / (next.level - rank.level) : 1})`;
  if (level === shown) {
    return;
  }
  shown = level;
  levelText.textContent = `Level ${level}`;
  const left = next ? next.level - level : 0;
  nextText.textContent = next ? `${left} ${left === 1 ? 'level' : 'levels'} to ${next.name}` : rank.name;
  for (const ground of grounds) {
    ground.classList.toggle('on', ground.dataset.rank === rank.id);
  }
  card.className = `climb m-${rank.id}`;
}

function onScroll() {
  if (!waiting) {
    waiting = true;
    requestAnimationFrame(draw);
  }
}

function start() {
  document.documentElement.classList.toggle('climbing', !still.matches);
  measure();
}

addEventListener('scroll', onScroll, { passive: true });
new ResizeObserver(measure).observe(document.body);
still.addEventListener('change', start);
start();
