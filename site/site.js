const still = matchMedia("(prefers-reduced-motion: reduce)").matches;
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

// The desk: sound comes in on the right and runs into the pen, which writes it down on the left.
const desk = document.getElementById("desk");
if (desk) {
  const canvas = desk.querySelector("canvas"), ctx = canvas.getContext("2d"), pen = desk.querySelector(".nib"), who = desk.querySelector("b"), text = document.getElementById("written");
  const LINES = [["You", "Can everyone see the plan?"], ["Speaker 1", "Yes. Thursday works for us."], ["Speaker 2", "I'll call the venue."], ["You", "Good. Then Thursday it is."]];
  const TONES = [["#ebeaf8", 1], ["#cfceeb", 0.72], ["#a5a3d6", 0.42]];
  let loud = 0.75, aim = 0.75, seen = true;
  const draw = (t) => {
    const box = desk.getBoundingClientRect(), p = pen.getBoundingClientRect(), dpr = Math.min(devicePixelRatio, 2);
    if (canvas.width !== Math.round(box.width * dpr) || canvas.height !== Math.round(box.height * dpr)) { canvas.width = Math.round(box.width * dpr); canvas.height = Math.round(box.height * dpr); }
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, box.width, box.height);
    ctx.lineCap = "round";
    const step = box.width < 700 ? 13 : 24, from = p.right - box.left + step, mid = Math.max(p.top - box.top + p.height * 0.16, box.height * 0.44), count = Math.max(4, Math.floor((box.width - from) / step));
    ctx.lineWidth = step * 0.54;
    // our wave: every bar has three layers, and its upper and lower half move on their own
    for (let n = 0; n < count; n++) {
      const x = from + n * step, swell = Math.sin((Math.PI * (n + 1)) / (count + 1)) ** 0.7 * loud * box.height * 0.42;
      for (const way of [-1, 1]) {
        const shift = way * 1.3, h = swell * (0.35 + 0.65 * Math.abs(Math.sin(n * 0.61 + t / 340 + shift) * 0.6 + Math.sin(n * 0.27 - t / 520 + shift) * 0.4));
        TONES.forEach(([tone, part], i) => {
          ctx.strokeStyle = tone;
          ctx.beginPath();
          ctx.moveTo(x, mid + way * step * 0.2);
          ctx.lineTo(x, mid + way * (step * 0.2 + h * part * (1 - i * 0.12 * Math.abs(Math.sin(t / 300 + n)))));
          ctx.stroke();
        });
      }
    }
  };
  document.fonts.ready.then(() => draw(900));
  if (still) addEventListener("resize", () => draw(900));
  else {
    const frame = (t) => { if (!seen) return; loud += (aim - loud) * 0.06; draw(t); requestAnimationFrame(frame); };
    new IntersectionObserver(([e]) => { const was = seen; seen = e.isIntersecting; if (seen && !was) requestAnimationFrame(frame); }).observe(desk);
    requestAnimationFrame(frame);
    (async () => {
      for (let i = 0; ; i = (i + 1) % LINES.length) {
        const [name, said] = LINES[i];
        who.textContent = name; text.textContent = ""; text.style.opacity = who.style.opacity = 1; aim = 1;
        for (let n = 1; n <= said.length; n++) {
          text.textContent = said.slice(0, n);
          pen.style.transform = `translateY(${n % 2 ? -3 : 1}px) rotate(${n % 3 ? 2 : -3}deg)`;
          await wait(said[n - 1] === " " ? 90 : 52);
        }
        pen.style.transform = ""; aim = 0.4;
        await wait(1700);
        text.style.opacity = who.style.opacity = 0;
        await wait(350);
        while (!seen) await wait(500);
      }
    })();
  }
}

// The call: its lines come in as they were said, once, and a typed name goes to every line of that voice.
const lanes = document.getElementById("lanes");
if (lanes && !still) {
  lanes.classList.add("live");
  new IntersectionObserver(async ([e], seen) => {
    if (!e.isIntersecting) return;
    seen.disconnect();
    for (const li of lanes.children) {
      li.classList.add("said");
      await wait(850);
    }
  }, { threshold: 0.3 }).observe(lanes);
}
document.querySelectorAll("[data-voice]").forEach((input) => input.addEventListener("input", () => {
  for (const b of document.querySelectorAll(`[data-name="${input.dataset.voice}"]`)) b.textContent = input.value.trim() || input.placeholder;
}));

// Hold to talk: words gather in the pill while the key is down and land in the window when it is let go, as in the app.
const key = document.getElementById("key");
if (key) {
  const apps = [...document.querySelectorAll(".app")], pill = document.getElementById("pill"), said = document.getElementById("said"), state = document.getElementById("state");
  const bars = [...pill.querySelectorAll("i")];
  let timer, ticks = 0, heard = 0;
  const target = () => apps.find((a) => a.getAttribute("aria-pressed") === "true");
  apps.forEach((a) => a.addEventListener("click", () => apps.forEach((b) => b.setAttribute("aria-pressed", b === a))));
  const start = () => {
    if (timer) return;
    const words = target().dataset.say.split(" ");
    heard = ticks = 0;
    said.textContent = "";
    target().querySelector(".field").textContent = "";
    key.classList.add("down");
    pill.classList.add("on");
    state.textContent = "0:00";
    timer = setInterval(() => {
      if (++ticks % 3 === 0 && heard < words.length) said.textContent = words.slice(0, ++heard).join(" ");
      state.textContent = `0:${String(Math.floor((ticks * 64) / 1000) % 60).padStart(2, "0")}`;
      // the sound moves left as it gets older
      for (let i = 0; i < bars.length - 1; i++) bars[i].style.height = bars[i + 1].style.height;
      bars.at(-1).style.height = `${heard < words.length ? 4 + Math.random() * 20 : 3}px`;
    }, 64);
  };
  const stop = () => {
    if (!timer) return;
    clearInterval(timer);
    timer = undefined;
    key.classList.remove("down");
    pill.classList.remove("on");
    bars.forEach((b) => (b.style.height = ""));
    const text = target().dataset.say.split(" ").slice(0, heard).join(" ");
    target().querySelector(".field").textContent = text;
    document.getElementById("live").textContent = text && `Typed: ${text}`;
    said.textContent = "";
    state.textContent = text ? "Typed" : "Hold it a little longer";
  };
  key.addEventListener("pointerdown", (e) => { key.setPointerCapture(e.pointerId); start(); });
  for (const e of ["pointerup", "pointercancel", "blur"]) key.addEventListener(e, stop);
  key.addEventListener("contextmenu", (e) => e.preventDefault());
  key.addEventListener("keydown", (e) => { if (e.key === " " || e.key === "Enter") { e.preventDefault(); start(); } });
  key.addEventListener("keyup", stop);
}

document.querySelectorAll("[data-copy]").forEach((b) => b.addEventListener("click", async () => {
  await navigator.clipboard.writeText(b.dataset.copy);
  b.textContent = "Copied";
  await wait(1600);
  b.textContent = "Copy";
}));

const styles = [...document.querySelectorAll("[data-style]")];
styles.forEach((b) => b.addEventListener("click", () => {
  styles.forEach((x) => x.setAttribute("aria-pressed", x === b));
  document.getElementById("styled").textContent = b.dataset.style;
}));

const find = document.getElementById("find");
find?.addEventListener("input", () => {
  for (const r of document.querySelectorAll("#langs tbody tr")) r.hidden = !r.cells[0].textContent.toLowerCase().includes(find.value.trim().toLowerCase());
});

// Download buttons lead to the releases page until the newest release's own files are known. Then they open the page with
// the next steps, which starts the download.
const buttons = document.querySelectorAll("[data-os]"), mains = document.querySelectorAll("[data-download]"), thanks = document.getElementById("thanks");
if (buttons.length || mains.length || thanks) {
  const ends = { mac: ".dmg", win: "-setup.exe", deb: ".deb", appimage: ".AppImage" };
  const ua = navigator.userAgent;
  // an iPad says it is a Mac, but a Mac has no touch screen
  const phone = /Android/.test(ua) ? "android" : /iPhone|iPad/.test(ua) || (/Mac/.test(ua) && navigator.maxTouchPoints > 1) ? "ios" : "";
  const os = phone ? "" : /Mac/.test(ua) ? "mac" : /Windows/.test(ua) ? "win" : /Linux/.test(ua) ? "deb" : "";
  const you = {
    mac: ["Download for Mac", "For macOS 14.6 or later, Apple silicon.", '<path d="M12.152 6.896c-.948 0-2.415-1.078-3.96-1.04-2.04.027-3.91 1.183-4.961 3.014-2.117 3.675-.546 9.103 1.519 12.09 1.013 1.454 2.208 3.09 3.792 3.039 1.52-.065 2.09-.987 3.935-.987 1.831 0 2.35.987 3.96.948 1.637-.026 2.676-1.48 3.676-2.948 1.156-1.688 1.636-3.325 1.662-3.415-.039-.013-3.182-1.221-3.22-4.857-.026-3.04 2.48-4.494 2.597-4.559-1.429-2.09-3.623-2.324-4.39-2.376-2-.156-3.675 1.09-4.61 1.09zM15.53 3.83c.843-1.012 1.4-2.427 1.245-3.83-1.207.052-2.662.805-3.532 1.818-.78.896-1.454 2.338-1.273 3.714 1.338.104 2.715-.688 3.559-1.701"/>'],
    win: ["Download for Windows", "Also for Mac and Linux.", '<path d="M2 2h9.5v9.5H2zM12.5 2H22v9.500h-9.500zM2 12.500h9.500V22H2zM12.5 12.500H22V22h-9.500z"/>'],
    deb: ["Download for Linux", "A .deb package, or choose AppImage below.", '<path d="M3 4h18a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zm3.3 4.3 3.2 3.2-3.2 3.2 1.4 1.4 4.6-4.6-4.6-4.600zM13 14v2h5v-2z" fill-rule="evenodd"/>'],
    android: ["Coming to Android", "Ready today for Mac, Windows and Linux.", '<path d="M3 18a9 9 0 0 1 4-7.500L5.6 8l1.3-.8 1.5 2.600a9 9 0 0 1 7.2 0l1.5-2.6 1.3.8L17 10.500A9 9 0 0 1 21 18zm5.5-2.600a1.1 1.1 0 1 0 0-2.2 1.1 1.1 0 0 0 0 2.200zm7 0a1.1 1.1 0 1 0 0-2.2 1.1 1.1 0 0 0 0 2.200z" fill-rule="evenodd"/>'],
    ios: ["Get it on your computer", "Not on iPhone yet. Ready for Mac, Windows and Linux.", ""],
  }[phone || os];
  const files = fetch("https://api.github.com/repos/zameel7/speaknib/releases?per_page=1").then((r) => r.json()).then(([release]) =>
    (k) => release?.assets.find((a) => a.name.endsWith(ends[k]))?.browser_download_url).catch(() => () => undefined);
  if (thanks) {
    const asked = location.hash.slice(1), kind = ends[asked] ? asked : os || "mac";
    for (const ol of thanks.querySelectorAll("[data-steps]")) ol.hidden = ol.dataset.steps !== kind;
    // a reload, or coming back to this page, should not download it again
    if (ends[asked]) history.replaceState(null, "", location.pathname);
    files.then((url) => {
      if (!url(kind)) return;
      thanks.querySelector("[data-again]").href = url(kind);
      if (ends[asked]) location.href = url(kind);
    });
  } else {
    if (you) {
      const [label, note, icon] = you;
      for (const a of mains) {
        // the small one in the header is only as wide as a phone allows
        const [verb, ...rest] = label.split(" ");
        if (a.classList.contains("small")) {
          if (!os) continue;
          a.innerHTML = `<b>${verb}<span> ${rest.join(" ")}</span></b>`;
        } else a.textContent = label;
        if (icon) a.insertAdjacentHTML("afterbegin", `<svg viewBox="0 0 24 24" aria-hidden="true" fill="currentColor">${icon}</svg>`);
        if (phone === "android") a.href = "/#phone";
      }
      const small = document.querySelector("[data-note]");
      if (small) small.textContent = note;
      document.querySelector(`[data-card="${os}"]`)?.classList.add("yours");
    }
    files.then((url) => {
      const lead = (link, k) => {
        if (!url(k)) return;
        link.href = url(k);
        link.addEventListener("click", (e) => {
          // with a key held, or from its menu, the link is still the file itself
          if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
          e.preventDefault();
          location.href = `/thanks/#${k}`;
        });
      };
      buttons.forEach((b) => lead(b, b.dataset.os));
      if (os) mains.forEach((a) => lead(a, os));
    });
  }
}
