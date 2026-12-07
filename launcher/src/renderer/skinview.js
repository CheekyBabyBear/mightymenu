'use strict';
/* Draws Minecraft skins (64x64 or legacy 64x32) onto canvases: a head avatar and a flat front/back body view. */
window.SkinView = (() => {
  const cache = new Map();
  function load(src) {
    if (!src) return Promise.resolve(null);
    if (cache.has(src)) return cache.get(src);
    const p = new Promise((res) => { const img = new Image(); img.onload = () => res(img); img.onerror = () => res(null); img.src = src; });
    cache.set(src, p);
    return p;
  }
  function part(ctx, img, sx, sy, sw, sh, dx, dy, s, flip = false) {
    if (flip) {
      ctx.save(); ctx.translate(dx + sw * s, dy); ctx.scale(-1, 1);
      ctx.drawImage(img, sx, sy, sw, sh, 0, 0, sw * s, sh * s); ctx.restore();
    } else ctx.drawImage(img, sx, sy, sw, sh, dx, dy, sw * s, sh * s);
  }
  function placeholder(ctx, w, h, name) {
    const g = ctx.createLinearGradient(0, 0, w, h); g.addColorStop(0, '#2fbf71'); g.addColorStop(1, '#e63946');
    ctx.fillStyle = g; ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = '#fff'; ctx.font = `bold ${Math.floor(h * 0.5)}px Segoe UI, sans-serif`; ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
    ctx.fillText((name || '?')[0].toUpperCase(), w / 2, h / 2 + 1);
  }
  /** Default figure when there is no skin: a soft frosted silhouette. */
  function silhouette(ctx, w, h) {
    const s = Math.floor(Math.min(w / 16, h / 32));
    const ox = Math.floor((w - 16 * s) / 2), oy = Math.floor((h - 32 * s) / 2);
    const g = ctx.createLinearGradient(0, oy, 0, oy + 32 * s);
    g.addColorStop(0, 'rgba(234,244,255,.55)'); g.addColorStop(1, 'rgba(234,244,255,.12)');
    ctx.fillStyle = g;
    const R = (x, y, ww, hh) => ctx.fillRect(ox + x * s, oy + y * s, ww * s, hh * s);
    R(4, 0, 8, 8); R(4, 8, 8, 12); R(0, 8, 4, 12); R(12, 8, 4, 12); R(4, 20, 4, 12); R(8, 20, 4, 12);
  }
  async function head(canvas, src, name) {
    const ctx = canvas.getContext('2d'); ctx.imageSmoothingEnabled = false; ctx.clearRect(0, 0, canvas.width, canvas.height);
    const img = await load(src);
    if (!img) return placeholder(ctx, canvas.width, canvas.height, name);
    const s = canvas.width / 8;
    part(ctx, img, 8, 8, 8, 8, 0, 0, s);
    part(ctx, img, 40, 8, 8, 8, 0, 0, s); // hat layer
  }
  /** Front (or back) view, 16x32 skin pixels scaled to the canvas. */
  async function body(canvas, src, { slim = false, back = false, name } = {}) {
    const ctx = canvas.getContext('2d'); ctx.imageSmoothingEnabled = false; ctx.clearRect(0, 0, canvas.width, canvas.height);
    const img = await load(src);
    if (!img) { silhouette(ctx, canvas.width, canvas.height); return; }
    const s = Math.floor(Math.min(canvas.width / 16, canvas.height / 32));
    const ox = Math.floor((canvas.width - 16 * s) / 2), oy = Math.floor((canvas.height - 32 * s) / 2);
    const legacy = img.height === 32, aw = slim ? 3 : 4;
    const f = back ? 1 : 0; // back faces sit one face-width further right in the texture
    const P = (sx, sy, sw, sh, dx, dy, flip) => part(ctx, img, sx, sy, sw, sh, ox + dx * s, oy + dy * s, s, flip);
    // head + hat
    P(8 + f * 16, 8, 8, 8, 4, 0); P(40 + f * 16, 8, 8, 8, 4, 0);
    // body
    P(20 + f * 12, 20, 8, 12, 4, 8);
    if (!legacy) P(20 + f * 12, 36, 8, 12, 4, 8);
    // arms (right arm is on the viewer's left in front view)
    const rArm = [44 + f * (aw + 4), 20], lArm = legacy ? null : [36 + f * (aw + 4), 52];
    const leftX = back ? 12 : 4 - aw, rightX = back ? 4 - aw : 12;
    P(rArm[0], rArm[1], aw, 12, leftX, 8);
    if (lArm) P(lArm[0], lArm[1], aw, 12, rightX, 8); else P(rArm[0], rArm[1], aw, 12, rightX, 8, true);
    // legs
    const rLeg = [4 + f * 8, 20], lLeg = legacy ? null : [20 + f * 8, 52];
    P(rLeg[0], rLeg[1], 4, 12, back ? 8 : 4, 20);
    if (lLeg) P(lLeg[0], lLeg[1], 4, 12, back ? 4 : 8, 20); else P(rLeg[0], rLeg[1], 4, 12, back ? 4 : 8, 20, true);
  }
  return { head, body };
})();
