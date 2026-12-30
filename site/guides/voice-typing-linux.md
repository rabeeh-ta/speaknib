---
order: 3
title: Voice typing on Linux: what works on X11 and Wayland
h1: Voice typing on Linux
short: Voice typing on Linux
description: How to dictate into any app on Linux, why Wayland makes it hard, and how to record system audio with PipeWire or PulseAudio.
published: 2026-12-30
updated: 2026-12-30
---
Most Linux desktops come without dictation. You can add it, and it can run fully offline, but how well it works depends on one thing: whether your session uses X11 or Wayland.

## Find out which session you have

```
echo $XDG_SESSION_TYPE
```

It prints `x11` or `wayland`.

## Why it matters

Dictating into any app needs two abilities: noticing a shortcut while another app is in front, and typing into that app. X11 allows both. Wayland blocks both by default, because the same abilities would let a program record your passwords. Desktops are adding controlled ways to allow them, and support still differs from one to the next.

So for now: **if you can, choose an X11 session** on the login screen for dictation. On Wayland, Speaknib's shortcut and typing may not work. Recording and transcribing files don't depend on either, so those aren't affected.

## Install Speaknib

Download the `.deb` or the `.AppImage` from [the download section](/#download).

```
sudo apt install ./Speaknib_*.deb
```

For the AppImage:

```
chmod +x Speaknib_*.AppImage
./Speaknib_*.AppImage
```

Open it, download your language, then hold **Ctrl+Shift+Space** in any text field and talk.

## Record what your computer is playing

PulseAudio and PipeWire give every output a "monitor", an input that carries whatever is being played. Speaknib looks for one when you record computer sound. To see yours:

```
pactl list short sources
```

Look for a name that ends in `.monitor`. If Speaknib says it can't find one, your system isn't offering it through ALSA, which is where Speaknib looks.

## Help us make it better

There are many combinations of distribution, desktop and sound system, and we have tried few of them. A [report](https://github.com/zameel7/speaknib/issues) that names yours is useful even when everything works.
