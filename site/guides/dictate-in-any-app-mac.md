---
order: 1
title: How to dictate text in any app on a Mac
h1: How to dictate text in any app on a Mac
short: Dictate on a Mac
description: Set up dictation that types into Mail, Slack, Notes or any text field on a Mac, with Apple's own tool or a free offline app.
published: 2026-12-30
updated: 2026-12-30
---
There are two good ways to talk instead of type on a Mac without paying anything: the dictation built into macOS, and a separate app that types for you. Start with the built-in one. If it does what you need, you're finished.

## Use the dictation that comes with macOS

1. Open **System Settings** and choose **Keyboard**.
2. Turn on **Dictation** and choose your language.
3. Click in any text field, press the shortcut shown in that panel, and speak.

Apple says you can use it [anywhere you can type](https://support.apple.com/guide/mac-help/use-dictation-mh40584/mac). For some languages the speech is processed on your Mac, and for others it is sent to Apple. The Keyboard settings say which applies to yours.

## Use Talkpen when you want one key and no doubt about privacy

Talkpen always works on your own computer, whichever language you choose. It also transcribes recordings and calls, which Apple's dictation doesn't.

1. [Install Talkpen](/#download) and open it.
2. Download your language. It is about 30 to 40 MB, once.
3. Allow the microphone, so it can hear you, and Accessibility, so it can type into other apps.
4. Click where you want text. **Hold Ctrl+Shift+Space**, talk, and let go.

For something longer, **tap** the shortcut instead of holding it. Talkpen then types each sentence as you finish it, until you tap again.

## Why does it ask for Accessibility?

macOS doesn't let one app type into another unless you allow it. That permission is called Accessibility because screen readers and similar tools depend on it. It is a powerful permission, so give it only to apps you trust. Talkpen's [source code](https://github.com/zameel7/talkpen) is public, so you can see what it does with it. Without the permission, Talkpen copies the text to your clipboard and you paste it yourself.

## Get better results

- **Say whole sentences.** Speech models use the words around each word. A full sentence gives them more to go on than three words at a time.
- **Talk at your normal speed.** Slow, separated words are harder to recognize, not easier.
- **Get closer to the microphone.** Distance does more harm than a cheap microphone does.
- **Don't fix mistakes as you go.** Finish the thought, then correct it all at once with the keyboard.

## When no text appears

Check these in order:

1. Is the cursor in a text field? Click in it again.
2. Is Talkpen turned on under **System Settings, Privacy & Security, Accessibility**? If it is and nothing happens, quit Talkpen and open it again.
3. Is it a password field? macOS blocks other apps from typing in those, on purpose.
4. Does another app use the same shortcut? Change it on Talkpen's Dictate page.
