---
order: 4
title: How to transcribe audio to text offline, for free
h1: How to transcribe audio to text without uploading it
short: Transcribe audio offline
description: Turn interviews, lectures and voice notes into text on your own computer. No upload, no minutes to buy, no account.
published: 2026-12-30
updated: 2026-12-30
---
Most transcription websites work the same way: you upload the recording, they process it, and you pay by the minute. For an interview with a source, a medical appointment or a company meeting, the upload is the problem. You can do the same job on an ordinary laptop.

## Transcribe a file with Speaknib

1. [Install Speaknib](/#download) and download the language spoken in the recording.
2. Set that language at the bottom left. If you use several, "Detect for me" picks one of them from the start of the recording.
3. Drag the file onto the window.
4. When it finishes, open the transcript to copy it or save it as text, SRT or VTT.

It reads MP3, M4A, WAV, FLAC, OGG and the sound from most MP4, MOV and MKV videos.

## WhatsApp and Telegram voice notes

Those are Opus files, which Speaknib can read only if [ffmpeg](https://ffmpeg.org) is on your computer. On a Mac, `brew install ffmpeg` adds it. Then drop the voice note on the window as usual.

## How long does it take?

Much less than the length of the recording. The engine's authors measured [about 155 times faster than real time](https://github.com/dkaraush/tinyasr) on a recent, fast Mac. Older machines are slower, but you won't wait an hour for an hour.

## What to expect from the text

A clear recording of one person in a quiet room comes out well, with punctuation and paragraphs. These make it worse:

- **Several people talking at once.** The words get mixed together. Speaker labels go wrong there too.
- **A microphone across the room.** Echo blurs the words.
- **Names and jargon.** The model writes the nearest word it knows.
- **Switching languages mid-sentence.** It listens for one.

Plan to read the result against the recording once. For quotes you will publish, always do.

## Before you record someone

Ask them. In some places the law requires everyone's agreement, and it is the decent thing to do in all of them.
