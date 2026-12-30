import { listen } from "@tauri-apps/api/event";

type Hud =
  | { type: "listening" }
  | { type: "level"; value: number }
  | { type: "text"; value: string }
  | { type: "finishing" }
  | { type: "note"; value: string };

const pill = document.getElementById("pill")!;
const text = document.getElementById("text")!;
const bars = [...document.querySelectorAll<HTMLElement>("#bars i")];
const shape = [0.5, 0.8, 1, 0.7, 0.45];

function level(v: number) {
  // speech sits around 0.05..0.3 of full scale: the root spreads that over the bar
  const h = Math.min(1, Math.sqrt(v) * 1.4);
  bars.forEach((b, i) => (b.style.height = `${4 + 18 * h * shape[i]}px`));
}

listen<Hud>("hud", ({ payload: h }) => {
  switch (h.type) {
    case "listening":
      pill.className = "";
      text.textContent = "Listening";
      level(0);
      break;
    case "level":
      level(h.value);
      break;
    case "text":
      if (h.value) text.textContent = h.value;
      break;
    case "finishing":
      pill.className = "finishing";
      level(0);
      break;
    case "note":
      pill.className = "note";
      text.textContent = h.value;
  }
});
