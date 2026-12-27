# Review — how a card asks for a word and what an answer does
Which form a prompt shows, by sight or by ear, typed or picked, when the picture appears, what each answer earns, and the one card every question is drawn from; each rule's mechanics are the KDoc on the kern type it names.
Neighbors: the evidence behind the schedule `scheduling.md`, what a card says aloud `audio.md`, the screens around it `design.md`.

## What a prompt shows

- **Every form gets prompted at no scheduling cost** (`turnPrompt`):
  a prompt rotates through the forms the answer side can give, the first exposure prompts the canonical text, `accepts` never rotates,
  and the reveal always shows the full family.
  A prompt is always one form, in either language: a list of synonyms gives away more than any one of them asks.
- **Three turns** (`presentationRole`): Recognize reads the word, Hear only plays it, Produce asks for it from the meaning.
  A word still landing alternates Recognize and Produce —
  Hear WITHDRAWS the meaning rather than adding support,
  and production practice is what builds speaking, so an early cycle keeps half of it;
  past the growing bar the three cycle in equal thirds.
  Where the form cannot be heard right now, Hear asks as Recognize rather than putting up an empty card.
- **A card asked by ear is answered with the MEANING** (`meaningSide`), graded by the SOURCE language's own rules:
  hearing a word and writing it back down proves the ear worked and nothing else.
  A miss reveals both and is never retyped,
  and the reveal never NAMES another concept's target word, since that would teach in the language being learned.
  "Can't listen right now?" puts the word on the card for the rest of the run and changes nothing the answer is worth (`SessionRunState.cannotListen`).
- **Every further meaning stands on the meaning line, joined with " / "** — the card's own, then other concepts' that share the prompted form (`TurnState.alsoMeans`), one way to show them all.
  A bound stem (sw `-ake`) stands alone there, since its agreement forms are no further meanings.
  They appear with the reveal, and never where the meaning is the prompt.
- **A settled word's produce turn is typed every other time** (`turnAnswer`), and picked off options in between:
  writing is the strongest recall and the one that teaches spelling,
  but once a word has settled, typing every turn mostly buys time spent typing,
  and the breadth goal is better served by more words per minute.
- **Every turn that is not typed is multiple choice, as on the watch** (`TurnAnswer.Chosen`) —
  recognition always, the first exposure included, and a settled word's untyped produce or hear turn.
  The prompt stands alone for a recall pause, so the answer is recalled before it can be spotted (the tiles lie face down until it ends; a tap on one brings them early, a screen reader gets them at once);
  then the answer and three words the learner has met, ranked so that only meaning tells them apart (`MultipleChoice`), in the language the answer is in;
  a lure the learner has met makes a wrong pick link two known words, which the reveal corrects, rather than plant a new false fact.
  A pick is graded by correctness and latency (`AnswerPace`, Easy reachable), never by the learner's own word, which overrates what they know;
  a pick is the only way on, with no "don't know" (owner ruling 2026-12): a guess adds some fun where more buttons would daunt,
  a wrong one books Again and shows the answer, and a lucky one is caught by the word's next typed turn;
  the card opens on the answer after every pick — picture, synonyms, notes — which removes most of what a wrong pick would teach.
  True/false is ruled out: it guesses right half the time, and multiple choice already clears a pile quickly.
- **Now and then a board of pairs stands in for several turns** (`PairsPlacement`, `PairsBoard`):
  four to six words met at least twice, each beside its meaning in shuffled columns, matched by tapping one and then the other.
  It mixes words still landing, words lapsed lately and settled ones, since telling a shaky word apart from its company is what solidifies it,
  and it pulls them forward from the next stretch of the plan, so the round's count stays the one promised.
  Each card is booked once, when the board is cleared:
  the first tap of a wrong pair Again (the word that was not known), the face wrongly paired with it Hard, a clean match Good, never Easy —
  the board's time is shared, so no card's speed can be read off it.
  The forced last pair is graded like the rest, a small upward bias accepted since its word was still told apart from its company first.
- **The picture comes up front only on a produce turn of a word still landing** (`emojiCue`), and on the reveal everywhere else:
  beside the options the picture depicts the very concept asked for,
  and a pick read off it reaches the schedule exactly like knowing the word.

## The turn

- **A turn is a machine, not a screen** (`TurnMachine`):
  the platform owns the field, the keyboard, focus, timers, animation and playback;
  every rule about what an answer is worth, how long an accepted answer stands,
  and that an explicit button replaces a beat where no timer may run, is kern's.
- What each branch earns:
  a clean answer its exact rating, on every card the prompt stands for (`../kern/README.md` § 2, Merges),
  a typo or the family's other word an almost held until the owed form has been seen,
  a finished retype after a miss Hard, a given-up retype or a blank check an honest Again, a pick `AnswerPace`'s.
  The round's bar shows the verdict rather than the rating: a right pick is green however slow (`AnswerGrade`).
- **A miss keeps the field open**, primed to the words already right,
  and keeps the refused word whole for a report (`TurnState.rejectedAnswer`).
  Writing the meaning instead of the word, there or in the write-out, shakes the field from its first letters
  and names the language owed (`TurnState.retypedMeaning`); it grades nothing.
- **A missed word that has not settled is written out once with the answer in view** (`CopyStep`):
  encoding, never a grade.

## The question on screen

- **One `Question` per card on screen**, a review card and a drill task alike, and one `AnswerControls` under it
  (a board of pairs is the one screen that asks several cards at once, and draws only its faces):
  each app draws every card and every answer area from one component,
  and nothing in either is worded or placed.
  A drill's run state declares both with no default, so a new drill cannot ship without ruling on its card.
- **A card opens on a miss or a reveal only** (`Question.opens`), never on an accepted answer,
  which already stands in the learner's own text.
- **A verdict is drawn before the card moves on**: each app's verdict motion settles inside the live beat (`ADVANCE_LIVE_MS`);
  how a card moves is that app's own.

## Evidence

- Recall practice beats recognition practice (Rowland 2014, *Psychological Bulletin* 140(6); short answers over multiple choice, Kang, McDermott & Roediger 2007, *European Journal of Cognitive Psychology* 19(4–5)),
  while recognition serves where spelling is not the point (Nakata 2016, *IRAL* 54(3)) —
  so choice stands where recall is weakest or cheapest, a word's typed turns stay, and Recognize asks for the meaning.
- A recall made in the head practices about as well as one given aloud (Smith, Roediger & Karpicke 2013, *JEP: LMC* 39(6)) — the settled word's untyped produce turn.
- A miss is learned from once the answer is shown (Pashler et al. 2005, *JEP: LMC* 31(1)) — the write-out.
- Learners overrate what they know (Dunlosky & Rawson 2012, *Learning and Instruction* 22(4)), and response time has driven an adaptive scheduler well (Mettler, Massey & Kellman 2016, *JEP: General* 145(7)) — a pick instead of a self-grade, Easy earned by the clock.
- Competitive, plausible lures make multiple choice retrieval practice (Little, Bjork, Bjork & Angello 2012, *Psychological Science*), holding the options back while the learner tries to recall improves delayed retention (van den Broek et al. 2023, *Journal of Educational Psychology*), and a chosen lure intrudes later (Roediger & Marsh 2005, *JEP: LMC* 31(5)) unless feedback after the pick removes most of it (Butler & Roediger 2008, *Memory & Cognition* 36(3)).
- The picture up front is a fading cue, support while a word is weak and withdrawn once it lands, which helps where plain retrieval fails (Fiechter & Benjamin 2018, *Psychonomic Bulletin & Review* 25; Finley et al. 2011, *JML*).
- On the reveal once the word has landed: pictures that help retrieve the answer lower recall days later, the same pictures after the attempt do not (van den Broek et al. 2021, "Images that reveal the answer reduce vocabulary learning", *Journal of Educational Psychology* 113(8)).
