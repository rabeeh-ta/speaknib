const ICONS = {"mac": "<svg viewBox=\"0 0 24 24\" fill=\"currentColor\"><path d=\"M12.152 6.896c-.948 0-2.415-1.078-3.96-1.04-2.04.027-3.91 1.183-4.961 3.014-2.117 3.675-.546 9.103 1.519 12.09 1.013 1.454 2.208 3.09 3.792 3.039 1.52-.065 2.09-.987 3.935-.987 1.831 0 2.35.987 3.96.948 1.637-.026 2.676-1.48 3.676-2.948 1.156-1.688 1.636-3.325 1.662-3.415-.039-.013-3.182-1.221-3.22-4.857-.026-3.04 2.48-4.494 2.597-4.559-1.429-2.09-3.623-2.324-4.39-2.376-2-.156-3.675 1.09-4.61 1.09zM15.53 3.83c.843-1.012 1.4-2.427 1.245-3.83-1.207.052-2.662.805-3.532 1.818-.78.896-1.454 2.338-1.273 3.714 1.338.104 2.715-.688 3.559-1.701\"/></svg>", "win": "<svg viewBox=\"0 0 24 24\" fill=\"currentColor\"><path d=\"M2 2h9.500v9.500H2zM12.500 2H22v9.500h-9.500zM2 12.500h9.500V22H2zM12.500 12.500H22V22h-9.500z\"/></svg>", "android": "<svg viewBox=\"0 0 24 24\" fill=\"currentColor\"><path d=\"M3 18a9 9 0 0 1 18 0z\"/><path d=\"M7 5l2 4M17 5l-2 4\" stroke=\"currentColor\" stroke-width=\"1.600\" stroke-linecap=\"round\"/><circle cx=\"8.500\" cy=\"14\" r=\"1.100\" fill=\"var(--on,#D9D9F2)\"/><circle cx=\"15.500\" cy=\"14\" r=\"1.100\" fill=\"var(--on,#D9D9F2)\"/></svg>", "down": "<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2.200\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><path d=\"M12 4v11M7 11l5 5 5-5M5 20h14\"/></svg>", "deb": "<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><rect x=\"2\" y=\"4\" width=\"20\" height=\"16\" rx=\"3\"/><path d=\"M6.500 9.500l3 2.500-3 2.500M12.500 15H17\"/></svg>"};
const still = matchMedia("(prefers-reduced-motion: reduce)").matches;
const $ = (s, el = document) => el.querySelector(s), $$ = (s, el = document) => [...el.querySelectorAll(s)];

// Which device this is. An iPad says it is a Mac, but a Mac has no touch screen.
const ua = navigator.userAgent;
const os = /Android/.test(ua) ? "android" : /iPhone|iPad|iPod/.test(ua) || (/Mac/.test(ua) && navigator.maxTouchPoints > 1) ? "ios"
  : /Mac/.test(ua) ? "mac" : /Windows/.test(ua) ? "win" : /Linux|X11/.test(ua) && !/CrOS/.test(ua) ? "deb" : "";
const LABEL = {
  mac: ["Download for Mac", "macOS 14.6 or later, Apple silicon. Also for Windows and Linux."],
  win: ["Download for Windows", "Also for Mac and Linux. Android is on the way."],
  deb: ["Download for Linux", "A .deb package. AppImage, Mac and Windows are below."],
  android: ["Coming to Android", "Ready today for Mac, Windows and Linux."],
  ios: ["Get it on your computer", "Not on iPhone yet. Ready for Mac, Windows and Linux."],
};
const mains = $$("[data-download]");
if (LABEL[os]) {
  for (const a of mains) {
    $("[data-label]", a).textContent = LABEL[os][0];
    $(".ic", a).innerHTML = ICONS[os] ?? ICONS.down;
    if (os === "android") a.href = "#phone";
  }
  $("[data-note]").textContent = LABEL[os][1];
  $(`[data-card="${os}"]`)?.classList.add("yours");
}
if (os === "mac") navigator.userAgentData?.getHighEntropyValues?.(["architecture"]).then(({ architecture }) => {
  if (architecture === "x86") $("[data-note]").textContent = "This looks like an Intel Mac. Speaknib needs Apple silicon for now.";
}).catch(() => {});

// The newest release's own files. Until they are known, or if GitHub can't be reached, the links lead to the releases page.
const ENDS = { mac: ".dmg", win: "-setup.exe", deb: ".deb", appimage: ".AppImage" };
fetch("https://api.github.com/repos/zameel7/speaknib/releases?per_page=1").then((r) => r.json()).then(([release]) => {
  const file = (k) => release.assets.find((a) => a.name.endsWith(ENDS[k]))?.browser_download_url;
  // a download opens the page with the next steps, which starts it
  const lead = (a, k) => {
    if (!file(k)) return;
    a.href = file(k);
    a.addEventListener("click", (e) => {
      if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
      e.preventDefault();
      location.href = `/thanks/#${k}`;
    });
  };
  for (const a of $$("[data-os]")) lead(a, a.dataset.os);
  if (ENDS[os]) for (const a of mains) lead(a, os);
}).catch(() => {});

// Our wave: every bar has three layers, and its upper and lower half move on their own. It swells while the note is being written.
const canvas = $("#wave"), ctx = canvas.getContext("2d"), written = $("#written");
const TONES = [["#ebeaf8", 1], ["#cfceeb", 0.72], ["#a5a3d6", 0.42]];
const NOTES = ["Hey, are you free for lunch tomorrow?", "Tell Zameel I'm on my way.", "The draft looks good. Send it round again.", "Rice, lemons, two kilos of onions."];
let loud = 0.8, aim = 0.8, seen = true;
const draw = (t) => {
  const w = canvas.clientWidth, h = canvas.clientHeight, dpr = Math.min(devicePixelRatio, 2);
  if (canvas.width !== Math.round(w * dpr)) canvas.width = Math.round(w * dpr);
  if (canvas.height !== Math.round(h * dpr)) canvas.height = Math.round(h * dpr);
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, w, h);
  const step = w < 700 ? 17 : 29, count = Math.ceil(w / step) + 1;
  ctx.lineWidth = step * 0.54;
  ctx.lineCap = "round";
  for (let n = 0; n < count; n++) {
    const x = w / 2 + (n - (count - 1) / 2) * step, u = x / Math.max(w, 700);
    // two swells roll from left to right, edge to edge; the middle stays a little lower, under the words
    const roll = 0.5 + 0.34 * Math.sin(u * 9 - t / 620) + 0.16 * Math.sin(u * 21 - t / 410);
    const swell = (0.16 + 0.84 * roll) * (1 - 0.45 * Math.exp(-(((x - w / 2) / 260) ** 4))) * loud * h * 0.47;
    for (const way of [-1, 1]) {
      const size = swell * (0.74 + 0.26 * Math.sin(n * 0.83 - t / 300 + way * 1.4));
      for (const [tone, part] of TONES) {
        ctx.strokeStyle = tone;
        ctx.beginPath();
        ctx.moveTo(x, h / 2 + way * step * 0.2);
        ctx.lineTo(x, h / 2 + way * (step * 0.2 + size * part));
        ctx.stroke();
      }
    }
  }
};
draw(900);
if (still) addEventListener("resize", () => draw(900));
else {
  const frame = (t) => { if (!seen) return; loud += (aim - loud) * 0.05; draw(t); requestAnimationFrame(frame); };
  requestAnimationFrame(frame);
  new IntersectionObserver(([e]) => { const was = seen; seen = e.isIntersecting; if (seen && !was) requestAnimationFrame(frame); }).observe(canvas);
  const wait = (ms) => new Promise((r) => setTimeout(r, ms));
  (async () => {
    await wait(1800);
    for (let i = 1; ; i = (i + 1) % NOTES.length) {
      written.textContent = ""; aim = 1;
      const words = NOTES[i].split(" ");
      for (let n = 1; n <= words.length; n++) { written.textContent = words.slice(0, n).join(" "); await wait(230); }
      aim = 0.72;
      await wait(2300);
      while (!seen) await wait(500);
    }
  })();
}

const press = (group, b) => group.forEach((x) => x.setAttribute("aria-pressed", x === b));

// How dictation works, in four steps. It plays by itself until someone picks a step or holds the button.
const SPOKEN = "Tell Siobhan to meet me at my work address.".split(" ");
const LABELS = ["Listening", "Your words", "On your device", "Typed"];
const key = $("#key"), pill = $("#pill"), heardLine = $("#heard"), state = $("#state"), bars = $$("i", pill);
const steps = $$("[data-step]"), views = $$("[data-view]"), says = $$("[data-say]");
let timer, next, ticks = 0, heard = 0, auto = !still;
const show = (n) => {
  press(steps, steps[n]);
  views.forEach((v, i) => (v.hidden = i !== n));
  says.forEach((v, i) => (v.hidden = i !== n));
  state.textContent = LABELS[n];
};
const quiet = () => { clearInterval(timer); clearTimeout(next); timer = next = undefined; key.classList.remove("down"); pill.classList.remove("on"); key.textContent = "Hold to talk"; bars.forEach((b) => (b.style.height = "")); };
const listen = (done) => {
  quiet(); show(0); ticks = heard = 0; heardLine.textContent = ""; pill.classList.add("on");
  timer = setInterval(() => {
    if (++ticks % 4 === 0 && heard < SPOKEN.length) heardLine.textContent = SPOKEN.slice(0, ++heard).join(" ");
    for (let i = 0; i < bars.length - 1; i++) bars[i].style.height = bars[i + 1].style.height;
    bars.at(-1).style.height = `${heard < SPOKEN.length ? 4 + Math.random() * 20 : 3}px`;
    if (done && ticks > SPOKEN.length * 4 + 10) done();
  }, 70);
};
const rest = (then) => {
  quiet(); heardLine.textContent = SPOKEN.join(" "); show(1);
  next = setTimeout(() => { show(2); next = setTimeout(() => { show(3); if (then) next = setTimeout(then, 5200); else $("#live").textContent = `Typed: ${$(".field.done").textContent}`; }, 2800); }, 2800);
};
const play = () => listen(() => rest(play));
steps.forEach((b, n) => b.addEventListener("click", () => { auto = false; quiet(); heardLine.textContent = SPOKEN.join(" "); show(n); }));
let held = false;
const start = () => { if (held) return; held = true; auto = false; listen(); key.classList.add("down"); key.textContent = "Let go when you're done"; };
const stop = () => {
  if (!held) return;
  held = false;
  if (heard) rest(); else { quiet(); state.textContent = "Hold it longer"; }
};
key.addEventListener("pointerdown", (e) => { key.setPointerCapture(e.pointerId); start(); });
for (const e of ["pointerup", "pointercancel", "blur"]) key.addEventListener(e, stop);
key.addEventListener("contextmenu", (e) => e.preventDefault());
key.addEventListener("keydown", (e) => { if (e.key === " " || e.key === "Enter") { e.preventDefault(); start(); } });
key.addEventListener("keyup", stop);
heardLine.textContent = SPOKEN.join(" ");
new IntersectionObserver(([e]) => { if (!auto) return; if (e.isIntersecting) play(); else quiet(); }, { threshold: 0.4 }).observe($(".stage"));

// The call knows the visitor's day and clock, which every page can read. A name is only what they type or pick; it never leaves the page.
const voices = $$("[data-voice]"), nameOf = (n) => voices[n].value.trim();
const soon = new Date(); soon.setDate(soon.getDate() + 2);
$$("[data-day]").forEach((d) => (d.textContent = soon.toLocaleDateString("en", { weekday: "long" })));
const wink = () => {
  const now = new Date().toLocaleTimeString([], { hour: "numeric", minute: "2-digit" }), name = nameOf(0);
  $("#wink").textContent = `${name ? `Thanks, ${name}. ` : ""}It's ${now} here, so `;
  $("#how").textContent = name ? `Hello, ${name}. Your name stays on this page.` : "Yes, that's your real time. Your browser tells every page. It keeps your name to itself, so that part is up to you.";
};
wink(); $("#how").hidden = false; setInterval(wink, 10000);
voices.forEach((box, n) => box.addEventListener("input", () => {
  $$(`[data-name="${n + 1}"]`).forEach((b) => (b.textContent = nameOf(n) || `Speaker ${n + 1}`));
  if (n === 0) { wink(); NOTES[0] = nameOf(0) ? `Hey ${nameOf(0)}, are you free for lunch tomorrow?` : "Hey, are you free for lunch tomorrow?"; }
}));
const styles = $$("[data-style]");
styles.forEach((b) => b.addEventListener("click", () => { press(styles, b); $("#styled").textContent = b.dataset.style; }));
const tables = $$("[data-table]");
tables.forEach((b) => b.addEventListener("click", () => { press(tables, b); tables.forEach((t) => ($(`#${t.dataset.table}`).hidden = t !== b)); }));
$$("[data-copy]").forEach((b) => b.addEventListener("click", async () => {
  try { await navigator.clipboard.writeText(b.dataset.copy); b.textContent = "Copied"; } catch { b.textContent = "Select it"; }
  setTimeout(() => (b.textContent = "Copy"), 1600);
}));
