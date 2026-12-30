## Is Talkpen really free?

Yes. There is no paid version, no word limit and no account. It is open source under the Apache 2.0 license, so you can use it at work, change it and share it.

## Does it work without the internet?

Yes. You need a connection once for each language you download, about 30 to 40 MB. After that, everything works offline.

## Does it send my voice anywhere?

No. Speech is recognized on your computer, in memory, and the sound isn't saved. Talkpen has no server, no analytics and no crash reports. [How to check that yourself](/guides/is-dictation-private/).

## Which computers does it run on?

Macs with Apple silicon and macOS 14.6 or later, Windows PCs, and Linux. It is made for modest machines: the engine needs roughly 120 MB of memory. There's no version for Intel Macs or phones yet.

## Which languages does it understand?

More than 70, from English and Spanish to Hindi, Arabic, Tamil, Japanese and Ukrainian. You choose one at a time. [See all of them, with accuracy](/languages/).

## It hears me, but no text appears. What do I do?

On a Mac, open System Settings, Privacy & Security, Accessibility, and turn on Talkpen. If it is already on, quit Talkpen and open it again. Until it's allowed, Talkpen copies your words to the clipboard so nothing is lost. On Linux with Wayland, typing into other apps may be blocked, so try an X11 session.

## Can I change the shortcut?

Yes, on the Dictate page. Choose **Change shortcut** and press the keys you want. A function key on its own works too.

## Does it fix my grammar or remove "um"?

No. It adds punctuation and capital letters, and otherwise writes what you say. If you want your words rewritten, look at the apps on [our comparison pages](/compare/).

## Can it tell speakers apart?

In a call it separates you from everyone else. It doesn't tell the others from each other, and it doesn't label speakers in a file.

## Why does Windows warn me when I install it?

The Windows app isn't signed with a paid certificate yet, and Windows warns about any unsigned download. Choose **More info**, then **Run anyway**. If you'd rather not, you can build it from [the source code](https://github.com/zameel7/talkpen).

## Who makes it?

Talkpen is an independent project. The speech engine is [tinyasr](https://github.com/dkaraush/tinyasr) by dkaraush, whose models were trained mainly on openly licensed recordings.
