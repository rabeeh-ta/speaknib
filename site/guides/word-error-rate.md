---
order: 11
title: What is word error rate (WER)?
h1: What is word error rate?
short: What is word error rate?
description: Word error rate explained with an example: how it's counted, what a good score is, and why two scores often can't be compared.
published: 2026-12-30
updated: 2026-12-30
---
Word error rate, or WER, is how speech recognition is scored. It answers one question: compared with what was really said, how many words are wrong for every hundred spoken?

## How it's counted

Line up the correct text with the machine's text and count three kinds of mistake:

- **Substitutions:** a word was replaced by another
- **Deletions:** a word is missing
- **Insertions:** an extra word appeared

Add them, then divide by the number of words that were really said.

> Said: *please send **the** report by **Friday** morning* (7 words)
>
> Written: *please send report by **Fridays** morning*

One deletion and one substitution make 2 errors in 7 words: a WER of 29%.

Because extra words count too, WER can go above 100%.

## What's a good score?

As a rough guide:

- **Under 5%:** you'll fix a word here and there
- **5 to 10%:** a good draft, about one fix per sentence
- **10 to 20%:** useful for notes and searching, tiring to correct for publication
- **Over 30%:** you may be quicker typing it

## Why scores mislead

**Not all errors matter equally.** "The" for "a" counts the same as "can't" for "can".

**The recordings decide a lot.** The same engine scores 7.8% on English read aloud and 13.5% on English from volunteers with ordinary microphones. Two apps can be compared only on the same recordings.

**Languages aren't comparable.** In Tamil, Finnish or Turkish, one word can carry what English says in four, so one slip spoils a bigger piece. That's why results for those languages often include **character error rate**, the same sum done with letters. For languages written without spaces, such as Chinese and Thai, it is the main score.

**Spelling choices count as errors.** "Ten" and "10", or "okay" and "OK", may be marked wrong unless the test evens them out first.

## Use it well

Use WER to rule things out, then test with your own voice. Record two minutes of what you really do, run it through each tool, and count the corrections. Your microphone and your subject matter more than a decimal point in a table.

Speaknib lists [the published figures for every language](/languages/), including the ones that aren't flattering.
