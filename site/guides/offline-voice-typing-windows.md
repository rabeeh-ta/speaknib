---
order: 2
title: Offline voice typing on Windows 10 and 11
h1: Voice typing on Windows without the internet
short: Voice typing on Windows
description: Windows voice typing (Win+H) needs the internet. Here is how it works, what it sends, and how to dictate offline instead.
published: 2026-12-30
updated: 2026-12-30
---
Press **Windows key + H** in any text field and Windows will type what you say. It's free, it's already there, and for many people it's enough. It has one condition: you have to be online.

## What Win+H does with your voice

Microsoft says voice typing [uses online speech recognition, powered by Azure Speech services](https://support.microsoft.com/en-us/windows/use-voice-typing-to-talk-instead-of-type-on-your-pc-fec94565-c4bd-329d-e59a-af033fa5689f). Your speech goes to Microsoft's servers, and the text comes back. So it stops working when your connection does, and it may not be allowed where you work with confidential material.

## How to dictate offline

Speaknib runs the speech model on your PC.

1. [Download the installer](/#download) and run it. The app isn't signed yet, so Windows shows a SmartScreen warning. Choose **More info**, then **Run anyway**.
2. Open Speaknib and download your language.
3. Click in any text field, hold **Ctrl+Shift+Space**, talk, and let go.

After the language is downloaded you can turn off Wi-Fi and it works the same.

The Windows version is new and hasn't been tested on many machines. If something goes wrong, please [tell us](https://github.com/zameel7/speaknib/issues).

## Which should you use?

| | Win+H | Speaknib |
|---|---|---|
| Install | Nothing to install | One installer |
| Works offline | No | Yes |
| Where speech goes | Microsoft's servers | Stays on your PC |
| Transcribes audio files | No | Yes |
| Records calls | No | Yes |

If you're always online and don't mind the cloud, Win+H is the easier choice. If you travel, work on a restricted network, or don't want your voice on someone's server, use an offline app.

## If the words come out wrong

Open **Settings, System, Sound** and check that Windows is listening to the microphone you think it is. A laptop connected to a monitor or dock often switches to a worse one. Then see [how to get better results from dictation](/guides/better-dictation-accuracy/).
