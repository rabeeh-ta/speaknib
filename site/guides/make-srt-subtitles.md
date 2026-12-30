---
order: 9
title: How to make SRT subtitles from a video, offline
h1: How to make subtitles from a video
short: Make subtitles from a video
description: Create an SRT or VTT subtitle file from any video on your own computer, then correct it and add it to YouTube or a player.
published: 2026-12-30
updated: 2026-12-30
---
A subtitle file is plain text with times. Once you have one, you can add it to YouTube, load it in a video player, or have an editor burn it into the picture. You can make one in a few minutes without uploading the video.

## Make the file

1. [Install Speaknib](/#download) and download the language spoken in the video.
2. Drop the video on the window. There's no need to extract the sound first.
3. Open the finished transcript and choose **Save SRT** or **Save VTT**.

Speaknib starts a new subtitle at a pause, at the end of a sentence, or after about six seconds.

## SRT or VTT?

- **SRT** works nearly everywhere: YouTube, VLC, Premiere, DaVinci Resolve, most social networks. Choose this if you're not sure.
- **VTT** is the web's own format. Choose it for a `<video>` element on your site.

An SRT file looks like this, and you can edit it in any text editor:

```
1
00:00:01,200 --> 00:00:04,650
We opened the bakery in the middle of winter.
```

Notice the comma before the milliseconds. VTT uses a full stop there, which is why renaming one to the other doesn't work.

## Correct it

Nobody gets perfect subtitles from a machine. Play the video with them on and fix:

- names, places and numbers first, because those mislead people
- subtitles that run over two lines on screen
- lines that give away a punchline early

## Use it

- **YouTube:** in YouTube Studio open the video, choose Subtitles, add your language, then upload the file with timing.
- **VLC:** give the video and the SRT the same name in the same folder, and VLC finds it.
- **Your website:**

```
<video controls src="talk.mp4">
  <track kind="captions" src="talk.vtt" srclang="en" label="English" default>
</video>
```

## Subtitles aren't quite captions

Captions for people who can't hear also include sounds that matter, such as [door slams] or [laughter], and say who is speaking. Speech recognition writes only words. If your audience includes deaf viewers, and it probably does, add those by hand.
