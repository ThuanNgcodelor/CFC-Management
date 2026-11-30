// Cảnh "cánh đồng số" vẽ bằng Canvas 2D, không cần thư viện: ruộng lúa ánh sáng gợn theo gió/chuột,
// phía trên là quả cầu hạt sáng biến hình thành logo CFC rồi trở lại.
const ROWS = 30;
const COLS = 60;
const PARTICLES = 3600;
const SHUFFLE_STEP = 1597; // Số nguyên tố, không là ước của PARTICLES: hoán vị phủ đều mọi hạt.
const MOTES = 46;
const CYCLE_SECONDS = 13;
const MORPH_SECONDS = 1.8;
const GLOBE_SECONDS = 4.6;
const LOGO_SAMPLE_WIDTH = 150;
const GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

const ease = (value) => value * value * (3 - 2 * value);
const clamp01 = (value) => Math.min(1, Math.max(0, value));

// Giả ngẫu nhiên cố định theo chỉ số để cảnh giống nhau ở mỗi lần mở.
const noise = (index) => {
  const value = Math.sin(index * 127.1 + 311.7) * 43758.5453;
  return value - Math.floor(value);
};

/** 0 = quả cầu, 1 = logo. */
export function morphAt(seconds) {
  const time = seconds % CYCLE_SECONDS;
  if (time < GLOBE_SECONDS) return 0;
  if (time < GLOBE_SECONDS + MORPH_SECONDS) return ease((time - GLOBE_SECONDS) / MORPH_SECONDS);
  const back = CYCLE_SECONDS - MORPH_SECONDS;
  return time < back ? 1 : 1 - ease((time - back) / MORPH_SECONDS);
}

function sampleLogo(image) {
  const width = LOGO_SAMPLE_WIDTH;
  const height = Math.round((width * image.naturalHeight) / image.naturalWidth);
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const context = canvas.getContext('2d', { willReadFrequently: true });
  context.drawImage(image, 0, 0, width, height);
  const { data } = context.getImageData(0, 0, width, height);
  const pixels = [];
  for (let y = 0; y < height; y += 1) {
    for (let x = 0; x < width; x += 1) {
      const at = (y * width + x) * 4;
      if (data[at + 3] > 140) pixels.push({ x: x / width - 0.5, y: (y - height / 2) / width, rgb: [data[at], data[at + 1], data[at + 2]] });
    }
  }
  return pixels;
}

function createParticles() {
  return Array.from({ length: PARTICLES }, (_, index) => {
    const y = 1 - (index / (PARTICLES - 1)) * 2;
    const radius = Math.sqrt(1 - y * y);
    const angle = index * GOLDEN_ANGLE;
    return { x: Math.cos(angle) * radius, y, z: Math.sin(angle) * radius, seed: noise(index), logo: null };
  });
}

export function createDigitalField(canvas, logoUrl) {
  const context = canvas.getContext('2d');
  const particles = createParticles();
  const pointer = { x: 0, y: 0, targetX: 0, targetY: 0 };
  let width = 0;
  let height = 0;
  let sky = null;
  let hasLogo = false;

  const ready = new Promise((resolve) => {
    const image = new Image();
    image.onload = () => {
      const pixels = sampleLogo(image);
      // Xáo trộn cố định để hạt bay chéo nhau khi biến hình.
      particles.forEach((particle, index) => {
        const slot = (index * SHUFFLE_STEP) % PARTICLES;
        const pixel = pixels[Math.floor(((slot + 0.5) / PARTICLES) * pixels.length)];
        if (pixel) particle.logo = { x: pixel.x, y: pixel.y, color: `rgb(${pixel.rgb.map((channel) => Math.min(255, Math.round(channel * 1.12 + 18))).join(',')})` };
      });
      hasLogo = pixels.length > 0;
      resolve();
    };
    // Không tải được logo thì vẫn chạy với quả cầu.
    image.onerror = () => resolve();
    image.src = logoUrl;
  });

  function resize() {
    const ratio = Math.min(window.devicePixelRatio || 1, 2);
    width = canvas.clientWidth;
    height = canvas.clientHeight;
    canvas.width = Math.round(width * ratio);
    canvas.height = Math.round(height * ratio);
    context.setTransform(ratio, 0, 0, ratio, 0, 0);
    sky = context.createLinearGradient(0, 0, 0, height);
    sky.addColorStop(0, '#03140d');
    sky.addColorStop(0.55, '#08331f');
    sky.addColorStop(0.7, '#0d4a2b');
    sky.addColorStop(1, '#03150c');
  }

  function glow(x, y, radius, color) {
    const gradient = context.createRadialGradient(x, y, 0, x, y, radius);
    gradient.addColorStop(0, color);
    gradient.addColorStop(1, 'rgba(0,0,0,0)');
    context.fillStyle = gradient;
    context.fillRect(x - radius, y - radius, radius * 2, radius * 2);
  }

  function drawBackdrop(time) {
    context.globalCompositeOperation = 'source-over';
    context.globalAlpha = 1;
    context.fillStyle = sky;
    context.fillRect(0, 0, width, height);
    context.globalCompositeOperation = 'lighter';
    glow(width * (0.25 + 0.1 * Math.sin(time * 0.23)), height * 0.16, width * 0.5, 'rgba(31,143,77,.30)');
    glow(width * (0.8 + 0.08 * Math.cos(time * 0.19)), height * 0.3, width * 0.45, 'rgba(142,220,90,.17)');
    glow(width / 2, height * 0.64, width * 0.55, 'rgba(120,255,170,.16)');
  }

  function drawField(time) {
    const horizon = height * 0.62;
    const scan = (time * 0.22) % 1.35;
    for (let row = 0; row < ROWS; row += 1) {
      const near = row / (ROWS - 1);
      const depth = near ** 2.1;
      const baseY = horizon + (height * 1.04 - horizon) * depth;
      const spread = width * (1.05 + depth * 1.5);
      const shift = pointer.x * 26 * depth;
      const stalk = 5 + depth * height * 0.105;
      const pulse = Math.max(0, 1 - Math.abs(scan - near) * 9);
      const tips = new Path2D();
      const stems = new Path2D();
      const size = 0.7 + depth * 1.7 + pulse;
      for (let col = 0; col < COLS; col += 1) {
        const jitter = noise(row * COLS + col) - 0.5;
        const x = width / 2 + ((col + jitter * 0.8) / (COLS - 1) - 0.5) * spread + shift;
        if (x < -20 || x > width + 20) continue;
        const wind = Math.sin(col * 0.28 + time * 1.5 + near * 7) + 0.5 * Math.sin(col * 0.11 - time * 0.9);
        const lift = Math.sin(col * 0.2 + near * 9 - time * 0.8) * (2 + depth * 13);
        const tipX = x + (wind * 0.16 + pointer.x * 0.5) * stalk;
        const tipY = baseY - stalk * (1 + jitter * 0.4) + lift;
        stems.moveTo(x, baseY + lift);
        stems.quadraticCurveTo(x, baseY - stalk * 0.55 + lift, tipX, tipY);
        tips.rect(tipX - size / 2, tipY - size / 2, size, size);
      }
      context.globalAlpha = 0.16 + near * 0.3 + pulse * 0.3;
      context.strokeStyle = pulse > 0.15 ? '#c8ff8c' : '#3ba65a';
      context.lineWidth = 0.5 + depth * 1.6;
      context.stroke(stems);
      context.globalAlpha = Math.min(1, 0.4 + near * 0.45 + pulse);
      context.fillStyle = pulse > 0.15 ? '#f6ffd0' : '#a9f5a0';
      context.fill(tips);
    }
  }

  function drawMotes(time) {
    context.fillStyle = '#d9ffb0';
    for (let index = 0; index < MOTES; index += 1) {
      const life = (time * (0.05 + noise(index) * 0.06) + noise(index + 50)) % 1;
      const x = noise(index + 100) * width + Math.sin(time * 0.7 + index) * 14;
      const y = height * (0.98 - life * 0.8);
      const size = 1 + noise(index + 150) * 1.8;
      context.globalAlpha = Math.sin(life * Math.PI) * 0.65;
      context.fillRect(x, y, size, size);
    }
  }

  function drawOrbits(time, centerX, centerY, radius, strength) {
    for (let ring = 0; ring < 3; ring += 1) {
      const tilt = -0.5 + ring * 0.55 + pointer.x * 0.12;
      const radiusX = radius * (1.3 + ring * 0.14);
      const radiusY = radius * (0.3 + ring * 0.07);
      context.globalAlpha = 0.3 * strength;
      context.strokeStyle = '#8dffb0';
      context.lineWidth = 0.8;
      context.beginPath();
      context.ellipse(centerX, centerY, radiusX, radiusY, tilt, 0, Math.PI * 2);
      context.stroke();
      const angle = time * (0.7 + ring * 0.25) + ring * 2.1;
      const localX = Math.cos(angle) * radiusX;
      const localY = Math.sin(angle) * radiusY;
      const x = centerX + localX * Math.cos(tilt) - localY * Math.sin(tilt);
      const y = centerY + localX * Math.sin(tilt) + localY * Math.cos(tilt);
      context.globalAlpha = strength;
      glow(x, y, 13, 'rgba(214,255,160,.95)');
    }
  }

  function drawParticles(time, morph) {
    const centerX = width / 2 + pointer.x * 14;
    const centerY = height * 0.34 + pointer.y * 9 + Math.sin(time * 0.8) * 4;
    const radius = Math.min(width * 0.27, height * 0.24);
    const logoWidth = Math.min(width * 0.68, height * 0.62);
    context.globalAlpha = 1;
    glow(centerX, centerY, radius * 1.9, 'rgba(80,220,130,.26)');
    drawOrbits(time, centerX, centerY, radius, 1 - morph * 0.65);
    // Logo hiện đúng màu thương hiệu nên không cộng sáng.
    context.globalCompositeOperation = morph > 0.6 ? 'source-over' : 'lighter';
    const spin = time * 0.42 + pointer.x * 0.5;
    const cos = Math.cos(spin);
    const sin = Math.sin(spin);
    const burst = Math.sin(morph * Math.PI);
    particles.forEach((particle) => {
      const x3 = particle.x * cos - particle.z * sin;
      const z3 = particle.x * sin + particle.z * cos;
      const perspective = 1 / (1.55 - z3 * 0.42);
      const swell = radius * (1.42 + 0.03 * Math.sin(time * 2 + particle.seed * 9)) * perspective;
      let x = centerX + x3 * swell;
      let y = centerY + particle.y * swell;
      let size = 0.6 + perspective * 0.9;
      let alpha = 0.18 + (z3 + 1) * 0.4;
      let color = particle.seed > 0.86 ? '#f4ffc2' : '#7dffab';
      if (morph > 0 && particle.logo) {
        const swirl = particle.seed * 6.28 + time;
        x += (centerX + particle.logo.x * logoWidth - x) * morph + Math.cos(swirl) * burst * radius * 0.5;
        y += (centerY + particle.logo.y * logoWidth - y) * morph + Math.sin(swirl) * burst * radius * 0.5;
        size += (Math.max(2.1, logoWidth / 112) - size) * morph;
        alpha += (1 - alpha) * morph;
        if (morph > 0.6) color = particle.logo.color;
      }
      context.globalAlpha = alpha;
      context.fillStyle = color;
      context.fillRect(x - size / 2, y - size / 2, size, size);
    });
  }

  function render(seconds, forcedMorph) {
    if (!width || !height) return;
    pointer.x += (pointer.targetX - pointer.x) * 0.06;
    pointer.y += (pointer.targetY - pointer.y) * 0.06;
    const morph = hasLogo ? clamp01(forcedMorph ?? morphAt(seconds)) : 0;
    drawBackdrop(seconds);
    drawField(seconds);
    drawMotes(seconds);
    drawParticles(seconds, morph);
    context.globalAlpha = 1;
    context.globalCompositeOperation = 'source-over';
  }

  return {
    ready,
    resize,
    render,
    point(x, y) {
      pointer.targetX = x;
      pointer.targetY = y;
    },
  };
}
