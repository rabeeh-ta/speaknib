export const nib = `<svg class="nib" viewBox="235 232 557 557" aria-hidden="true"><path d="M247 777L557.4 742.5A250 250 0 1 0 281.5 466.6Z" fill="currentColor" stroke="currentColor" stroke-width="24" stroke-linejoin="round"/><path d="M226 798L530 494" stroke="var(--marigold)" stroke-width="30"/><circle cx="530" cy="494" r="66" fill="var(--marigold)"/></svg>`;
const BREW = "brew install --cask zameel7/tap/speaknib";
const brew = `<div class="brew"><code>${BREW}</code><button type="button" data-copy="${BREW}">Copy</button></div>`;
// Each word is one unbreakable group of letters, which the pen reveals one by one.
const letters = (s) => s.split(" ").map((w) => `<span class="w">${[...w].map((c) => `<span class="c">${c}</span>`).join("")}</span>`).join(" ");

const NAMES = [["English", "en"], ["Español", "es"], ["हिन्दी", "hi"], ["العربية", "ar"], ["Français", "fr"], ["中文", "zh"], ["Português", "pt"], ["বাংলা", "bn"], ["Русский", "ru"], ["日本語", "ja"], ["Deutsch", "de"], ["اردو", "ur"], ["தமிழ்", "ta"], ["한국어", "ko"], ["Türkçe", "tr"], ["Tiếng Việt", "vi"], ["తెలుగు", "te"], ["Italiano", "it"], ["فارسی", "fa"], ["Polski", "pl"], ["മലയാളം", "ml"], ["ไทย", "th"], ["Bahasa Indonesia", "id"], ["Українська", "uk"], ["Ελληνικά", "el"], ["አማርኛ", "am"], ["עברית", "he"], ["Nederlands", "nl"]];

export const home = ({ ROOT, REPO, guides, faq, langs, esc }) => `
<section class="hero"><div class="wrap">
<h1 id="headline" aria-label="Talk instead of typing."><span aria-hidden="true">${letters("Talk instead")}<br><span class="last">${letters("of typing.")}${nib}</span></span></h1>
<div class="intro">
<p>Hold a key, say it, let go. Speaknib types it into whatever app you're using. It all happens on your computer, so your voice never leaves it.</p>
<div>
<p class="row"><a class="btn" data-download href="#download">Download Speaknib</a><a class="btn line" href="${REPO}">View on GitHub</a></p>
<p class="fine">Free and open source, for macOS, Windows and Linux.</p>
</div>
</div>
</div></section>

<section class="try"><div class="wrap">
<h2>It types where your cursor is</h2>
<p class="lead">Pick a window, then hold the key below.</p>
<div class="apps" id="apps">
<button type="button" class="app" aria-pressed="true" data-say="Running ten minutes late. Order me whatever you're having."><b>Message</b><span class="bubble">Table's ready, where are you?</span><span class="field"></span></button>
<button type="button" class="app" aria-pressed="false" data-say="Hi Sara, the draft looks good. Could you move the launch to the second week of March and send it round again?"><b>Email</b><span class="meta">To: Sara<br>Subject: Launch draft</span><span class="field"></span></button>
<button type="button" class="app" aria-pressed="false" data-say="For Saturday: rice, lemons, two kilos of onions, and candles. Ask Noor about chairs."><b>Notes</b><span class="field"></span></button>
</div>
<div class="talk"><div class="hud"><p id="said"></p><div class="pill" id="pill">${nib}<span class="bars">${"<i></i>".repeat(22)}</span><span id="state">Ready</span></div></div>
<button type="button" class="key" id="key">Hold to talk</button>
<p class="fine">A simulation: this page doesn't use your microphone. In the app the key is Ctrl+Shift+Space, and you can change it.</p></div>
<p class="sr" aria-live="polite" id="live"></p>
</div></section>

<section class="call"><div class="wrap">
<div class="side"><h2>Calls, written down as they happen</h2>
<p>Speaknib listens to your microphone and your computer's sound at the same time, and keeps them apart. You see who said what, and you can put names to the voices.</p>
<p>Nothing joins the meeting, so it works with any calling app. Do tell people you're recording.</p>
<p><a href="${ROOT}/guides/record-meetings-without-a-bot/">How to record a call without a bot</a></p></div>
<ol class="lanes">
<li class="you"><b>You</b><time>00:02</time><p>Can everyone see the plan? I'd like to settle the date today.</p></li>
<li><b>Others</b><time>00:07</time><p>Yes. Thursday works for us if the venue confirms by noon.</p></li>
<li><b>Others</b><time>00:12</time><p>I'll call them after this.</p></li>
<li class="you"><b>You</b><time>00:15</time><p>Good. Then Thursday it is, and I'll send the invitations.</p></li>
</ol>
</div></section>

<section class="files"><div class="wrap">
<div><h2>Drop in a recording, take out the words</h2>
<p>Interviews, lectures, voice notes, videos. Speaknib transcribes the file on your machine and saves plain text or subtitles that any player can read.</p>
<p><a href="${ROOT}/guides/make-srt-subtitles/">How to make subtitles from a video</a></p></div>
<figure><figcaption>interview.srt</figcaption><pre>1
00:00:01,200 --> 00:00:04,650
We opened the bakery in the middle of winter.

2
00:00:05,300 --> 00:00:08,900
Nobody came for a week. Then it snowed,
and we were the only place with the lights on.</pre></figure>
</div></section>

<section class="stays"><div class="wrap">
<h2>What leaves your computer</h2>
<dl>
<div><dt>Your voice</dt><dd>Never. It is turned into text in memory, then forgotten. No audio is saved.</dd></div>
<div><dt>What you dictate</dt><dd>Goes to the app you're typing in, and nowhere else. Speaknib keeps no copy.</dd></div>
<div><dt>Recordings and files</dt><dd>Their transcripts stay on your disk until you delete them.</dd></div>
<div><dt>One download</dt><dd>The first time you choose a language, Speaknib fetches its speech model, about 30 to 40 MB. After that you can switch off the internet.</dd></div>
</dl>
<p>You don't have to take our word for it: <a href="${REPO}">read the code</a>.</p>
</div></section>

<section class="versus"><div class="wrap">
<h2>How it compares</h2>
<div class="scroll" tabindex="0"><table>
<thead><tr><th></th><th scope="col">Speaknib</th><th scope="col"><a href="${ROOT}/compare/wispr-flow/">Wispr Flow</a></th><th scope="col"><a href="${ROOT}/compare/superwhisper/">Superwhisper</a></th><th scope="col"><a href="${ROOT}/compare/macwhisper/">MacWhisper</a></th></tr></thead>
<tbody>
<tr><th scope="row">Price</th><td>Free</td><td>Free with a weekly limit, or from $12 a month</td><td>Free plan, paid Pro</td><td>Free, or €64 once for Pro</td></tr>
<tr><th scope="row">Where speech is processed</th><td>Your computer</td><td>Their cloud</td><td>Cloud by default, local if you choose</td><td>Your Mac, or cloud if you choose</td></tr>
<tr><th scope="row">Runs on</th><td>Mac, Windows, Linux</td><td>Mac, Windows, Linux, phones</td><td>Mac, Windows, Linux, phones</td><td>Mac</td></tr>
<tr><th scope="row">Cleans up what you say with AI</th><td>No</td><td>Yes</td><td>Yes</td><td>Yes</td></tr>
<tr><th scope="row">Open source</th><td>Yes</td><td>No</td><td>No</td><td>No</td></tr>
</tbody></table></div>
<p class="fine">From each maker's website on 30 December 2026. If you want your words rewritten and polished, or need it on your phone, the others do that and Speaknib doesn't.</p>
</div></section>

<section class="langs"><div class="wrap">
<h2>It understands ${langs.length} languages and variants</h2>
<p class="names">${NAMES.map(([n, l]) => `<span lang="${l}">${n}</span>`).join(" ")}</p>
<p><a href="${ROOT}/languages/">See them all, with accuracy for each</a></p>
</div></section>

<section class="read"><div class="wrap">
<h2>Guides</h2>
<ul class="index">${guides.slice(0, 6).map((g) => `<li><a href="${ROOT}${g.path}"><b>${esc(g.h1 ?? g.title)}</b><span>${esc(g.description)}</span></a></li>`).join("")}</ul>
<p><a href="${ROOT}/guides/">All guides</a></p>
</div></section>

<section class="ask"><div class="wrap">
<h2>Questions</h2>
<div>${faq.slice(0, 5).map((f) => `<details><summary>${esc(f.q)}</summary>${f.a}</details>`).join("")}<p><a href="${ROOT}/faq/">More questions</a></p></div>
</div></section>

<section class="get" id="download"><div class="wrap">
<h2>Get Speaknib</h2>
<div class="systems">
<div><h3>macOS</h3><p>14.6 or later, Apple silicon. Signed and notarized.</p><a class="btn" data-os="mac" href="${REPO}/releases">Download for Mac</a>${brew}</div>
<div><h3>Windows</h3><p>Not signed yet, so Windows will warn you. Choose More info, then Run anyway.</p><a class="btn" data-os="win" href="${REPO}/releases">Download for Windows</a></div>
<div><h3>Linux</h3><p>Works best in an X11 session. Wayland limits what it can type into.</p><a class="btn" data-os="deb" href="${REPO}/releases">Download .deb</a> <a class="btn line" data-os="appimage" href="${REPO}/releases">AppImage</a></div>
</div>
<p class="fine">This is an early version, and the Windows and Linux builds have had little testing. <a href="${REPO}/issues">Tell us what breaks</a>.</p>
</div></section>`;
