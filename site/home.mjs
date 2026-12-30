import { APPS } from "./apps.mjs";
// The nib is from Google's Noto Emoji (U+2712), Apache License 2.0.
export const nib = `<svg class="nib" viewBox="0 0 128 128" aria-hidden="true"><g><g><path fill="#84B0C1" d="M123.39,118.93c-0.42-1.99-1.95-2.36-2.84-4.34c0,0-6.58-14.61-9.61-23.71 c-2.09-6.28-3.69-12.6-4.44-16.42c-1.67-8.57-5.17-11.04-9.27-13.53c-9.23-5.61-27.62-17.7-38.55-26.91 C44.92,22.41,37.23,15,37.23,15L25.77,26.46l0,0L14.5,37.73c0,0,7.42,7.69,19.02,21.44c9.22,10.93,21.3,29.32,26.91,38.55 c2.49,4.1,4.97,7.61,13.53,9.27c3.82,0.75,10.14,2.35,16.42,4.44c9.1,3.03,23.71,9.61,23.71,9.61c1.98,0.89,2.35,2.42,4.34,2.84 c3.02,0.64,3.27-1.68,3.27-1.68l-0.61-0.61l0.61,0.6C121.7,122.2,124.03,121.95,123.39,118.93z"/><g><path d="M117.92,119.15c2.76,2.18,3.79,3.06,3.79,3.06s-0.7-2.15-4.62-6.98S88.21,86.35,88.21,86.35l-1.93,1.93 C86.29,88.28,113.59,115.72,117.92,119.15z"/></g><circle cx="85.27" cy="84.86" r="4.56"/><path fill="#A8E3F0" d="M75.44,51.36c3.77,1.75,8.71,5.69,17.3,11.4c8.8,5.84,8.1,10.26,9.69,15.9 c1.38,4.92,4.09,12.22,6.05,17.31c0.37,0.96-1.52,1.09-2.53-0.62C94.6,76.11,74.22,59.92,73.39,56.01 C72.36,51.13,75.39,51.33,75.44,51.36z"/><path fill="#2F7889" d="M56.66,54.56c0,0-13.61,11.09-12.38,13.04C49.6,76.03,62.4,96.3,66.96,99.92 c2.59,2.05,7.76,3.58,16.8,5.86c3.73,0.94,6.8,1.55,9.61,2.79c1.1,0.49,1.94-1.06,0.94-1.72c-9.02-5.97-24.66-15.26-37-32.99 C50.11,63.52,56.66,54.56,56.66,54.56z"/></g><g><path fill="#424242" d="M19.63,21C25.21,15.41,32.49,10.04,37,6.9c2.38-1.66,5.61-1.31,7.59,0.81 c16.53,17.66,24.84,27.18,28.25,31.57c1.28,1.64,1.13,3.97-0.34,5.44l-29.36,28.3c-1.47,1.47-3.8,1.62-5.44,0.34 c-4.37-3.39-13.82-11.38-31.31-27.48c-2.15-1.98-2.52-5.25-0.83-7.65C8.71,33.75,14.07,26.56,19.63,21z"/><path fill="#FFC107" d="M34.26,70.6c3.87-5.49,9.73-13.1,17.16-20.67c6.69-6.81,13.35-11.3,18.59-14.14 c0,0,2.74,0.57,3.7,2.5c1.3,2.61,0.26,4.95-1.21,6.43l-29.36,28.3c-1.47,1.47-4.6,2.81-6.8,1.21 C34.02,72.54,34.26,70.6,34.26,70.6z"/><path fill="#FFEE58" d="M61.11,42.71c-2.6,2.53-5.11,5.95-2.21,8.58c1.87,1.7,5.29-0.5,6.58-1.75 c2.61-2.5,8.75-6.35,5.14-9.82C67.2,36.43,63.21,40.67,61.11,42.71z"/><g><path fill="#757575" d="M52.13,38.89c-6.55-5.75-10.53-9.56-15.08-14.11c-6.79-6.79,2.93-13.83,7.49-9.27 c5.03,5.03,12.42,13.73,15.37,19.5C61.38,37.89,56.04,42.32,52.13,38.89z"/></g></g></g></svg>`;
const BREW = "brew install --cask zameel7/tap/speaknib";
const brew = `<div class="brew"><code>${BREW}</code><button type="button" data-copy="${BREW}">Copy</button></div>`;

const NAMES = [["English", "en"], ["Español", "es"], ["हिन्दी", "hi"], ["العربية", "ar"], ["Français", "fr"], ["中文", "zh"], ["Português", "pt"], ["বাংলা", "bn"], ["Русский", "ru"], ["日本語", "ja"], ["Deutsch", "de"], ["اردو", "ur"], ["தமிழ்", "ta"], ["한국어", "ko"], ["Türkçe", "tr"], ["Tiếng Việt", "vi"], ["తెలుగు", "te"], ["Italiano", "it"], ["فارسی", "fa"], ["Polski", "pl"], ["മലയാളം", "ml"], ["ไทย", "th"], ["Bahasa Indonesia", "id"], ["Українська", "uk"], ["Ελληνικά", "el"], ["አማርኛ", "am"], ["עברית", "he"], ["Nederlands", "nl"]];

export const home = ({ ROOT, REPO, guides, faq, langs, esc }) => `
<section class="hero"><div class="wrap">
<h1>Open source.<br>Fully local.<br><em>Free.</em></h1>
<div class="intro">
<p>Speaknib turns your voice into text in any app, and writes down your calls. The speech model runs on your own device, at about 35 MB a language.</p>
<p class="row"><a class="btn" data-download href="#download">Download Speaknib</a><a class="btn line" href="${REPO}">View on GitHub</a></p>
<p class="fine" data-note>For macOS, Windows and Linux.</p>
</div></div>
<div class="desk" id="desk" aria-hidden="true"><canvas></canvas><p class="writing"><b>You</b><span id="written">Can everyone see the plan?</span>${nib}</p></div>
</section>

<section class="pitch" id="why"><div class="wrap">
<h2>35 MB a language. <em>No server. No price.</em></h2>
<ul>
<li><h3>It runs on your device</h3><p>Your voice is turned into text right where you are, and never sent to a server. Switch off the internet and it still works.</p></li>
<li><h3>It's tiny</h3><p>Each language is one download of about 35 MB. You get only the ones you speak.</p></li>
<li><h3>It's open, model included</h3><p>The <a href="${REPO}">app</a> and the <a href="https://github.com/dkaraush/tinyasr">speech model</a> are both open source under Apache 2.0. Read them, change them, share them.</p></li>
<li><h3>It's free, all of it</h3><p>No paid plan, no word limit, no account and no ads.</p></li>
</ul>
</div></section>

<section class="works"><div class="wrap">
<h2>Works in the apps <em>you already use</em></h2>
<ul>${APPS.map(([name, logo]) => `<li>${logo}<span>${name}</span></li>`).join("")}</ul>
<p class="lead">If you can type there, you can talk there.</p>
</div></section>

<section class="langs"><div class="wrap">
<h2>${langs.length} languages and variants, <em>one small file at a time</em></h2>
<p class="names">${NAMES.map(([n, l]) => `<span lang="${l}">${n}</span>`).join(" ")}</p>
<p><a href="${ROOT}/languages/">See them all, with accuracy for each</a></p>
</div></section>

<section class="try"><div class="wrap">
<div class="lead-in"><div><h2>Hold a key, talk, <em>and it's typed</em></h2>
<p class="lead">Your words land where your cursor is, in any app. Pick a window, then hold the key below.</p></div><img src="${ROOT}/art-walk.jpg" width="1200" height="800" alt="Someone talking as they walk, while an ink pen writes down what they say" loading="lazy"></div>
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

<section class="speed"><div class="wrap">
<h2>Your thumbs <em>can't keep up</em></h2>
<dl><div><dt>Typing on a phone</dt><dd style="--n: 52"><b>52</b> words a minute</dd></div><div><dt>Talking</dt><dd style="--n: 153"><b>153</b> words a minute</dd></div></dl>
<p class="fine">English, in <a href="https://arxiv.org/abs/1608.07323">a study by Stanford, the University of Washington and Baidu</a>. At a computer the gap is smaller: <a href="${ROOT}/guides/speaking-vs-typing-speed/">what to expect</a>.</p>
</div></section>

<section class="call"><div class="wrap">
<div class="side"><h2>On a call: who said what, <em>as they say it</em></h2>
<p>Speaknib hears your microphone and your computer's sound at the same time, and keeps them apart. Then it tells the other voices from each other, so you can put a name to each.</p>
<div class="names-for"><p id="names-label">Try it: name the voices</p>
<label>Speaker 1 <input data-voice="1" placeholder="Speaker 1" maxlength="24" autocomplete="off"></label>
<label>Speaker 2 <input data-voice="2" placeholder="Speaker 2" maxlength="24" autocomplete="off"></label></div>
<p class="note">Telling voices apart takes one extra download, 27 MB. It can mix people up when they talk over each other or say only a word or two.</p></div>
<ol class="lanes" id="lanes">
<li class="you"><b>You</b><time>00:02</time><p>Can everyone see the plan? I'd like to settle the date today.</p></li>
<li><b data-name="1">Speaker 1</b><time>00:07</time><p>Yes. Thursday works for us if the venue confirms by noon.</p></li>
<li class="two"><b data-name="2">Speaker 2</b><time>00:12</time><p>I'll call them right after this and write to you both.</p></li>
<li class="you"><b>You</b><time>00:16</time><p>Good. Then Thursday it is, and I'll send the invitations.</p></li>
<li><b data-name="1">Speaker 1</b><time>00:21</time><p>Perfect. I'll book the train.</p></li>
</ol>
</div></section>

<section class="steps"><div class="wrap">
<div class="lead-in"><h2>Three clicks, <em>any calling app</em></h2><img src="${ROOT}/art-meet.jpg" width="1200" height="800" alt="Friends talking around a table while a giant ink pen takes notes" loading="lazy"></div>
<ol>
<li><h3>Choose Call, press Record</h3><p>Zoom, Google Meet, Teams, Slack, WhatsApp: it listens to your computer, not to the app, so there's nothing to connect and no extra guest in the list. Tell people you're recording.</p></li>
<li><h3>Talk</h3><p>The words appear while people speak. Wear headphones, so that your microphone doesn't hear the others too.</p></li>
<li><h3>Press Stop</h3><p>The transcript is saved on your computer. Name the voices, copy it, or save it as text or subtitles. The sound itself is never kept.</p></li>
</ol>
<p><a href="${ROOT}/guides/record-meetings-without-a-bot/">The full guide to recording a call without a bot</a></p>
</div></section>

<section class="files"><div class="wrap">
<div><h2>Drop in a recording, <em>take out the words</em></h2>
<p>Meetings you already recorded, interviews, lectures, voice notes, videos. Speaknib transcribes the file on your machine, with the same names for each voice, and saves plain text or subtitles that any player can read.</p>
<p><a href="${ROOT}/guides/make-srt-subtitles/">How to make subtitles from a video</a></p></div>
<figure><figcaption>interview.srt</figcaption><pre>1
00:00:01,200 --> 00:00:04,650
We opened the bakery in the middle of winter.

2
00:00:05,300 --> 00:00:08,900
Nobody came for a week. Then it snowed,
and we were the only place with the lights on.</pre></figure>
</div></section>

<section class="phone" id="phone"><div class="wrap">
<div class="handset"><img src="${ROOT}/phone.gif" width="266" height="578" alt="Tapping the Speaknib bubble on a phone, talking, and the words appearing in a message" loading="lazy"></div>
<div><p class="tag">Android, in the works</p><h2>A bubble <em>above your keyboard</em></h2>
<p class="lead">The same offline speech on your phone. Tap the bubble in any app and talk.</p>
<div class="styles" role="group" aria-label="Writing style"><button type="button" aria-pressed="true" data-style="Hey, are you free for lunch tomorrow? Let's do 12 if that works for you.">Formal</button><button type="button" aria-pressed="false" data-style="Hey, are you free for lunch tomorrow? Let's do 12 if that works for you">Casual</button><button type="button" aria-pressed="false" data-style="hey, are you free for lunch tomorrow? let's do 12 if that works for you">Very casual</button></div>
<p class="styled" id="styled" aria-live="polite">Hey, are you free for lunch tomorrow? Let's do 12 if that works for you.</p>
<ul><li>Spells your contacts' names right, without sending them anywhere</li><li>Say "my work address", and all of it is typed</li><li>One style for friends, another for work</li></ul>
<p><a href="${REPO}/pull/1">Follow its progress on GitHub</a></p></div>
</div></section>

<section class="stays"><div class="wrap">
<h2>What leaves <em>your computer</em></h2>
<dl>
<div><dt>Your calls</dt><dd>Nothing. They are written down on your computer, and the transcripts stay on your disk until you delete them.</dd></div>
<div><dt>Your voice</dt><dd>Never. It is turned into text in memory, then forgotten. No audio is saved.</dd></div>
<div><dt>What you dictate</dt><dd>Goes to the app you're typing in, and nowhere else. Speaknib keeps no copy.</dd></div>
<div><dt>One download</dt><dd>The first time you choose a language, Speaknib fetches its speech model, about 30 to 40 MB. After that you can switch off the internet.</dd></div>
</dl>
<p>You don't have to take our word for it: <a href="${REPO}">read the code</a>.</p>
</div></section>

<section class="versus"><div class="wrap">
<h2>How it <em>compares</em></h2>
<h3>For calls</h3>
<div class="scroll" tabindex="0"><table>
<thead><tr><th></th><th scope="col">Speaknib</th><th scope="col"><a href="${ROOT}/compare/otter/">Otter</a></th></tr></thead>
<tbody>
<tr><th scope="row">Price</th><td>Free</td><td>Free plan, or Pro at $16.99 a month</td></tr>
<tr><th scope="row">Limits</th><td>None</td><td>Free plan: 300 minutes a month, 30 per conversation</td></tr>
<tr><th scope="row">Languages</th><td>More than 70</td><td>17</td></tr>
<tr><th scope="row">Can attend a call without you</th><td>No</td><td>Yes, on Zoom, Teams and Google Meet</td></tr>
<tr><th scope="row">Shared notes for a team</th><td>No, you send the text yourself</td><td>Yes</td></tr>
</tbody></table></div>
<h3>For dictation</h3>
<div class="scroll" tabindex="0"><table>
<thead><tr><th></th><th scope="col">Speaknib</th><th scope="col"><a href="${ROOT}/compare/wispr-flow/">Wispr Flow</a></th><th scope="col"><a href="${ROOT}/compare/superwhisper/">Superwhisper</a></th><th scope="col"><a href="${ROOT}/compare/macwhisper/">MacWhisper</a></th></tr></thead>
<tbody>
<tr><th scope="row">Price</th><td>Free</td><td>Free with a weekly limit, or from $12 a month</td><td>Free plan, paid Pro</td><td>Free, or €64 once for Pro</td></tr>
<tr><th scope="row">Where speech is processed</th><td>Your computer</td><td>Their cloud</td><td>Cloud by default, local if you choose</td><td>Your Mac, or cloud if you choose</td></tr>
<tr><th scope="row">Runs on</th><td>Mac, Windows, Linux</td><td>Mac, Windows, Linux, phones</td><td>Mac, Windows, Linux, phones</td><td>Mac</td></tr>
<tr><th scope="row">Cleans up what you say with AI</th><td>No</td><td>Yes</td><td>Yes</td><td>Yes</td></tr>
<tr><th scope="row">Open source</th><td>Yes</td><td>No</td><td>No</td><td>No</td></tr>
</tbody></table></div>
<p class="fine">From each maker's website on 30 December 2026. If you want a written summary of the meeting, if you want your words rewritten and polished, or need it on your phone, the others do that and Speaknib doesn't.</p>
</div></section>

<section class="ask"><div class="wrap">
<h2>Questions</h2>
<div>${faq.slice(0, 5).map((f) => `<details><summary>${esc(f.q)}</summary>${f.a}</details>`).join("")}<p><a href="${ROOT}/faq/">More questions</a></p></div>
</div></section>

<section class="read"><div class="wrap">
<h2>Guides</h2>
<ul class="index">${guides.slice(0, 6).map((g) => `<li><a href="${ROOT}${g.path}"><b>${esc(g.h1 ?? g.title)}</b><span>${esc(g.description)}</span></a></li>`).join("")}</ul>
<p><a href="${ROOT}/guides/">All guides</a></p>
</div></section>

<section class="get" id="download"><div class="wrap">
<h2>Get <em>Speaknib</em></h2>
<div class="systems">
<div data-card="mac"><h3>macOS</h3><p>14.6 or later, Apple silicon. Signed and notarized.</p><a class="btn" data-os="mac" href="${REPO}/releases">Download for Mac</a>${brew}</div>
<div data-card="win"><h3>Windows</h3><p>Not signed yet, so Windows will warn you. Choose More info, then Run anyway.</p><a class="btn" data-os="win" href="${REPO}/releases">Download for Windows</a></div>
<div data-card="deb"><h3>Linux</h3><p>Works best in an X11 session. Wayland limits what it can type into.</p><a class="btn" data-os="deb" href="${REPO}/releases">Download .deb</a> <a class="btn line" data-os="appimage" href="${REPO}/releases">AppImage</a></div>
</div>
<p class="fine">This is an early version, and the Windows and Linux builds have had little testing. <a href="${REPO}/issues">Tell us what breaks</a>.</p>
</div></section>

<section class="end"><div class="wrap">
<div class="last-word"><h2>Yours to keep, yours to change.</h2><p>Free and open source. Everything stays on your computer.</p><a class="btn" data-download href="#download">Download Speaknib</a></div>
<img src="${ROOT}/art-ride.jpg" width="1400" height="788" alt="Someone riding a flying ink pen that leaves a looping trail of ink" loading="lazy">
</div></section>`;
