// CDP harness: plays rounds, takes screenshots, measures fps. No external deps.
const http = require("http");
const fs = require("fs");
const { spawn } = require("child_process");
const path = require("path");

const PORT = 9333;
const OUT = process.argv[2] || "/downloads/madar/shots";
const URL_TO_OPEN = process.argv[3] || "http://127.0.0.1:8765/madar/index.html";
fs.mkdirSync(OUT, { recursive: true });

function getJSON(p) {
  return new Promise((res, rej) => {
    http.get({ host: "127.0.0.1", port: PORT, path: p }, r => {
      let d = ""; r.on("data", c => (d += c)); r.on("end", () => { try { res(JSON.parse(d)); } catch (e) { rej(e); } });
    }).on("error", rej);
  });
}
const sleep = ms => new Promise(r => setTimeout(r, ms));

class CDP {
  constructor(ws) { this.ws = ws; this.id = 0; this.pending = new Map(); this.handlers = new Map();
    ws.addEventListener("message", ev => {
      const m = JSON.parse(ev.data);
      if (m.id && this.pending.has(m.id)) { const { res, rej } = this.pending.get(m.id); this.pending.delete(m.id);
        m.error ? rej(new Error(JSON.stringify(m.error))) : res(m.result); }
      else if (m.method && this.handlers.has(m.method)) this.handlers.get(m.method).forEach(f => f(m.params));
    });
  }
  send(method, params = {}) {
    const id = ++this.id;
    return new Promise((res, rej) => { this.pending.set(id, { res, rej }); this.ws.send(JSON.stringify({ id, method, params })); });
  }
  on(method, fn) { if (!this.handlers.has(method)) this.handlers.set(method, []); this.handlers.get(method).push(fn); }
}

async function evaluate(cdp, expr) {
  const r = await cdp.send("Runtime.evaluate", { expression: expr, returnByValue: true, awaitPromise: true });
  if (r.exceptionDetails) throw new Error(r.exceptionDetails.text + " " + JSON.stringify(r.exceptionDetails.exception && r.exceptionDetails.exception.description));
  return r.result.value;
}

async function shot(cdp, name) {
  const r = await cdp.send("Page.captureScreenshot", { format: "png", captureBeyondViewport: false });
  const p = path.join(OUT, name + ".png");
  fs.writeFileSync(p, Buffer.from(r.data, "base64"));
  return p;
}

async function mouse(cdp, type, x, y) {
  await cdp.send("Input.dispatchMouseEvent", {
    type, x, y, button: "left", clickCount: 1, buttons: type === "mousePressed" ? 1 : 0,
    pointerType: "touch"
  });
}

(async () => {
  const chrome = spawn("google-chrome", [
    "--headless=new", `--remote-debugging-port=${PORT}`,
    "--user-data-dir=/tmp/madar-prof", "--no-first-run", "--no-default-browser-check",
    "--disable-dev-shm-usage", "--hide-scrollbars", "--force-device-scale-factor=1",
    "--window-size=360,640", "about:blank"
  ], { stdio: ["ignore", "pipe", "pipe"] });

  let targets = null;
  for (let i = 0; i < 60; i++) {
    try { targets = await getJSON("/json/list"); if (targets && targets.length) break; } catch (e) {}
    await sleep(250);
  }
  if (!targets) { console.error("chrome did not start"); process.exit(1); }
  const page = targets.find(t => t.type === "page");
  const ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise(r => ws.addEventListener("open", r));
  const cdp = new CDP(ws);

  await cdp.send("Page.enable");
  await cdp.send("Runtime.enable");
  await cdp.send("Emulation.setDeviceMetricsOverride", { width: 360, height: 640, deviceScaleFactor: 2, mobile: true });
  await cdp.send("Emulation.setTouchEmulationEnabled", { enabled: true, maxTouchPoints: 5 });

  const logs = [];
  cdp.on("Runtime.consoleAPICalled", p => logs.push(p.args.map(a => a.value).join(" ")));
  cdp.on("Runtime.exceptionThrown", p => logs.push("EXC: " + JSON.stringify(p.exceptionDetails.text)));

  await cdp.send("Page.navigate", { url: URL_TO_OPEN });
  await sleep(2500);

  // ---------- fit check ----------
  const fit = await evaluate(cdp, `(() => {
    const de = document.documentElement;
    const bad = [];
    document.querySelectorAll('#start h1, #start .tag, #start .sub, #start .legend, #start .hint').forEach(el=>{
      const r = el.getBoundingClientRect();
      if (r.left < -1 || r.right > innerWidth+1 || r.top < -1 || r.bottom > innerHeight+1) bad.push(el.className||el.tagName);
    });
    return { vw: innerWidth, vh: innerHeight, scrollW: de.scrollWidth, scrollH: de.scrollHeight, overflow: bad };
  })()`);

  await shot(cdp, "01-start");

  // ---------- play 10 rounds ----------
  const rounds = [];
  let midShotDone = false;
  const ROUNDS = +(process.env.ROUNDS || 10);
  const START = +(process.env.START || 1);
  const MIDSHOT = +(process.env.MIDSHOT || 0);
  for (let round = START; round < START + ROUNDS; round++) {
    // press the replay/start button (real pointer at its centre)
    const btn = await evaluate(cdp, `(() => { const b=document.getElementById(${round === 1 ? "'start'" : "'again'"}); const r=b.getBoundingClientRect(); return {x:r.left+r.width/2, y:r.top+r.height/2}; })()`);
    await mouse(cdp, "mousePressed", btn.x, btn.y);
    await sleep(60);
    await mouse(cdp, "mouseReleased", btn.x, btn.y);
    await sleep(200);

    let holding = null;
    const hist = [];
    const t0 = Date.now();
    let st = await evaluate(cdp, "window.__state()");
    while (st.state === "play" || st.state === "dying") {
      if (st.state === "over") break;
      hist.push({ t: Date.now(), s: st });
      // 180 ms reaction delay
      const now = Date.now();
      let use = hist[0].s;
      for (let i = hist.length - 1; i >= 0; i--) { if (now - hist[i].t >= 180) { use = hist[i].s; break; } }
      while (hist.length > 60) hist.shift();

      // policy: survive first, then collect
      const S = use.S, r = use.r;
      let threat = null, threatCost = -1;
      for (const d of use.debris) {
        const rel = Math.abs(((d.a - use.theta + Math.PI * 3) % (Math.PI * 2)) - Math.PI);
        const gap = Math.abs(d.r - r);
        const close = (1 - Math.min(1, gap / (d.size + 0.085 * S))) * (1 - Math.min(1, rel / 0.9));
        if (close > 0.05 && close > threatCost) { threatCost = close; threat = d; }
      }
      let target = 0.355 * S;
      if (threat) {
        const up = threat.r + (threat.size + 0.135 * S);
        const dn = threat.r - (threat.size + 0.135 * S);
        const roomUp = use.rOuter * 0.94 - up;
        const roomDn = dn - use.rWarn * 1.30;
        target = (roomUp > roomDn && roomUp > 0) ? up : dn;
      } else {
        let bestStar = null, bestCost = 1e9;
        for (const s of use.starsArr) {
          if (s.r < use.rWarn * 1.35) continue;
          const dA = Math.abs(((s.a - use.theta + Math.PI * 3) % (Math.PI * 2)) - Math.PI);
          const cost = Math.abs(s.r - r) / S * 1.0 + dA * 0.35;
          if (cost < bestCost) { bestCost = cost; bestStar = s; }
        }
        if (bestStar && bestCost < 0.85) target = bestStar.r;
      }
      target = Math.max(use.rWarn * 1.30, Math.min(use.rOuter * 0.94, target));

      const want = r < target - 0.006 * S ? true : (r > target + 0.006 * S ? false : holding);
      if (want !== holding) {
        holding = want;
        const c = await evaluate(cdp, "({x:innerWidth/2,y:innerHeight/2})");
        await mouse(cdp, holding ? "mousePressed" : "mouseReleased", c.x, c.y);
      }
      if (MIDSHOT && !midShotDone && round === START && st.t > 4.0) { midShotDone = true; await shot(cdp, "02-play"); }
      await sleep(28);
      st = await evaluate(cdp, "window.__state()");
      if (Date.now() - t0 > 30000) break;
    }
    if (holding) await mouse(cdp, "mouseReleased", 180, 320);
    await sleep(900);
    st = await evaluate(cdp, "window.__state()");
    const over = await evaluate(cdp, `(() => ({
      shown: !document.getElementById('over').classList.contains('hide'),
      score: document.getElementById('finalScore').textContent,
      best: document.getElementById('bestScore').textContent,
      stars: document.getElementById('finalStars').textContent,
      time: document.getElementById('finalTime').textContent,
      reason: document.getElementById('reason').textContent
    }))()`);
    rounds.push({ round, t: +st.t.toFixed(1), score: st.score, stars: st.stars, reason: st.reason, overShown: over.shown, over });
    if (process.env.ENDSHOT && round === START + ROUNDS - 1) await shot(cdp, "03-over");
    console.log("ROUND " + JSON.stringify(rounds[rounds.length-1]));
  }

  // ---------- fps ----------
  async function fpsRun(seconds, throttle) {
    await cdp.send("Emulation.setCPUThrottlingRate", { rate: throttle });
    // start a round
    const btn = await evaluate(cdp, `(() => { const b=document.getElementById('again'); const r=b.getBoundingClientRect(); return {x:r.left+r.width/2,y:r.top+r.height/2}; })()`);
    await mouse(cdp, "mousePressed", btn.x, btn.y); await sleep(60); await mouse(cdp, "mouseReleased", btn.x, btn.y);
    await sleep(300);
    await evaluate(cdp, "window.__diag.frames=0; window.__diag.fpsN=0; window.__diag.fpsSum=0; window.__t0=performance.now();");
    // keep it alive by pulsing the control
    const end = Date.now() + seconds * 1000;
    let hold = false, n = 0;
    while (Date.now() < end) {
      n++;
      if (n % 6 === 0) { hold = !hold; await mouse(cdp, hold ? "mousePressed" : "mouseReleased", 180, 320); }
      const st = await evaluate(cdp, "window.__state()");
      if (st.state !== "play") break;
      await sleep(120);
    }
    const d = await evaluate(cdp, "({frames:window.__diag.frames, ms:performance.now()-window.__t0})");
    await cdp.send("Emulation.setCPUThrottlingRate", { rate: 1 });
    return { throttle, seconds, frames: d.frames, fps: +(d.frames / (d.ms / 1000)).toFixed(1) };
  }
  const fpsNormal = process.env.FPS ? await fpsRun(6, 1) : {};
  const fpsSlow = process.env.FPS ? await fpsRun(6, 4) : {};

  console.log("FIT", JSON.stringify(fit));
  console.log("FPS", JSON.stringify([fpsNormal, fpsSlow]));
  console.log("LOGS", JSON.stringify(logs.slice(0, 20)));
  console.log("ROUNDS", JSON.stringify(rounds, null, 1));

  chrome.kill("SIGKILL");
  process.exit(0);
})().catch(e => { console.error("FAIL", e && e.message); process.exit(1); });
