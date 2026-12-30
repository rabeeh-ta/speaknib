import { createRoot } from "react-dom/client";
import { App } from "./App";
import { MAC } from "./parts";
import "./style.css";

// only on the Mac does the title bar lie over the page (titleBarStyle in tauri.conf.json)
if (MAC) document.documentElement.classList.add("mac");
createRoot(document.getElementById("root")!).render(<App />);
