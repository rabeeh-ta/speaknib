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
