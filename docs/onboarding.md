# The first opening, the tips and "What Luxe can do"

Decided 2027-01-01. The owner asked for the sweet spot between explaining everything (it gets skipped) and explaining nothing (the scale, linking
a phone and "my own phone or one that stays by the machine" were never said anywhere).

## Why it is built this way

- Tours shown before the first use are skipped and forgotten, and do not make people better at the task (Nielsen Norman Group, mobile tutorials).
  Apple's guidelines say the same: teach through use, one thing at a time, and never again once it is known.
- Three in four people who open Luxe have not pulled a shot with it that day. The first job is the first coffee, not the tour.

## Three layers

1. **Setup** asks only what the app cannot guess: the machine, the place, the microphone. The language is the phone's, the region comes from it, and a
   Gemini key is asked for where a photo of the puck needs one.
2. **Tips** speak once, at the thing they are about, when it has become useful:

   | Tip | At | When |
   | --- | --- | --- |
   | start, grind | Start, the two numbers | before the first shot |
   | beans | Beans in the menu | after the first shot, no coffee added |
   | kitchen | My kitchen | two shots, nothing ticked |
   | scale (Android) | Weighed it | two shots, no scale |
   | puck | Check puck | three shots, no Gemini key |
   | phone (Android, by the machine) | Settings in the menu | two shots, no phone linked |
   | filter | Care in the menu | five shots, no day entered, not on a Mini |

   One a day at most after the first coffee. A tap on the thing, "Got it", or leaving after four seconds closes it for good.
3. **What Luxe can do** is one page with every feature, for the curious: first row in Settings, last row under the drinks. A tick marks what was used.

## Hand or dock

| | In your hand | Next to the machine | Not answered (before 0.2.23) |
| --- | --- | --- | --- |
| Screen | on while a guide is open | always on | as it was |
| Clock between coffees | no | yes | as it was |
| Linking other phones | last tab in Settings, never suggested | suggested once | as it was |

The kiosk (device owner) is always by the machine. A phone that joined one by its code is always somebody's own.
