"""How high the bar is per language, and where a listener's ear overrules the score.

The quality score (`heard_mos`: DNSMOS `mos` less its pops, with SQUIM's `pesq`) ranks voices the way the ear does, but single files
stray from their voice by a few tenths, so it only refuses the clearly bad; picking the best
of several takes is where it does its work. Where a listener has heard a file, their verdict
(`../docs/audio-verdicts.tsv`, by sha256) decides instead.
"""
import csv
import os

VERDICTS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'docs',
                        'audio-verdicts.tsv')

# Languages whose device voice is good on both platforms: without a recording the card still
# speaks, so a recording has to beat that voice rather than silence.
WELL_VOICED = frozenset({"de", "en", "es", "fr", "it", "uk"})

# The lowest score a recording may ship at. Where the device voice is missing (eo, sw) the
# bar only refuses the clearly bad: under it a listener heard only bad takes (it Francyskus).
# Where it is good, a recording has to beat that voice, and a mediocre one does not: under it
# 24 of 26 rated takes in the well-voiced languages were heard bad or mediocre (2026-11-06).
# Both sit where the mos-only floors (1.3 and 1.8) did, at the same share of the rated takes:
# what ships was pruned at the old floors, so its share there is nil and would pin any bar.
# A take a listener passed ships whatever it scores.
NO_VOICE_MOS_FLOOR = 1.5
VOICED_MOS_FLOOR = 1.84


def mos_floor(lang):
    return VOICED_MOS_FLOOR if lang in WELL_VOICED else NO_VOICE_MOS_FLOOR


# Under this score a shipped take goes up for a sweep: every other take of its word is fetched
# and the best one may replace it. Well over every floor, because here the score only ranks;
# it sends back the share of what ships the mos-only 2.8 did (29%).
RECONSIDER_MOS = 2.79

# What a challenger has to beat a passable incumbent by: a swap costs a voice change and a
# re-credit, and a single file's score strays by a few tenths (the score keeps the spread of the
# mos-only one, so the margin did not move with PESQ). A consolidation gives up strictly
# less for a tidier credits screen, so neither picker undoes the other.
SWAP_MARGIN = 0.3

# Takes a voice ships in a language before it counts as established: every new speaker is another
# voice change on the cards and another credit group, so a picker takes an established voice's
# take over a slightly better stranger's. A voice with ONE_OFF_TAKES or fewer is moved onto an
# established one wherever it can be.
ESTABLISHED_TAKES = 4
ONE_OFF_TAKES = 3

# The most energy above 6 kHz (`audio_measure.brightness`) a consolidation may give up: a take lopped
# off at 7 kHz has no hiss because it has nothing up there, scores clean and sounds like a telephone.
DULLNESS_DB = 12.0


# The least a take's sample peak may stand over its integrated loudness. Speech keeps its
# stress and consonant peaks well above its average; a take limited at the source has had
# them flattened into a harsh, screamy sound the score does not hear and no gain undoes
# (sw `kuuma`: 1.6 dB). Every voice of every pack keeps 8.5 dB or more at its 5th
# percentile, while Waithera Were's sw takes sit at a median 7.6 (measured 2026-10-05).
SQUASH_FLOOR_DB = 8.0


def is_squashed(peak, loudness):
    """Limited at the source: sample peak dBFS under SQUASH_FLOOR_DB over integrated LUFS."""
    return peak is not None and loudness is not None and peak - loudness < SQUASH_FLOOR_DB


# A breath burst (`audio_measure.pop`) costs a take's `mos` a point per POP_DB_PER_MOS dB it sounds over
# the word's loudest stretch, which the noise-and-reverb score does not hear: of 13 takes heard for pops,
# all over 0 dB popped bar fr enseignante and sw samaki (+0.4, a tenth each), and the two heard bad for it
# drop under the floor (fr nom de famille +5.2, de lieben +5.9); sw kwaheri, sw mboga, de die Brücke and
# de pullover pop unmeasured (2026-10-28).
POP_DB_PER_MOS = 4


# THE SCORE: `mos` less its pops, and SQUIM's `pesq`, each standardized over the 9541 takes that shipped
# on 2026-11-06 and summed with equal weight, then put back on the scale of `mos` less its pops — same
# mean and spread — so a bar reads in the units it always did. PESQ hears the distortion DNSMOS misses:
# on 470 rated takes it lifts the take AUC from 0.66 to 0.75 and the voice ranking from ρ 0.28 to 0.56,
# and holds on verdicts set aside while fitting (`../docs/archive/2026-10-audio-evaluations.md`).
SCORE_MEAN, SCORE_SPREAD = 2.910, 0.282
PESQ_MEAN, PESQ_SPREAD = 3.164, 0.705
SUM_SPREAD = 1.603


def heard_mos(mos, pop, pesq):
    """THE SCORE of a take of [mos], [pop] and [pesq]; on [mos] less its pops alone where [pesq] is
    unmeasured, None where [mos] is."""
    if mos is None:
        return None
    heard = mos - max(0.0, pop or 0.0) / POP_DB_PER_MOS
    if pesq is None:
        return round(heard, 2)
    standard = (heard - SCORE_MEAN) / SCORE_SPREAD + (pesq - PESQ_MEAN) / PESQ_SPREAD
    return round(SCORE_MEAN + SCORE_SPREAD * standard / SUM_SPREAD, 2)


# A listener's ruling on a whole voice, where the ear and the score part ways across its takes,
# not in one file. Either kind gives way to a verdict on a single take.
# poor: every take counts as heard bad, except a file a listener passed on its own
#   (it Francyskus, all 7 heard bad for background noise, scores up to 2.3;
#   es Marreromarco, echoey: a random 15 heard on headphones came out borderline okay, 1 clean, 2026-12-15).
# trusted: a sweep leaves its takes be whatever they score, and replaces one only for a verdict
#   or a measure that refuses it (eo Lepticed7 beat all 3 higher-scoring replacements blind;
#   sw Waithera Were heard good on 15 of 21, 10 of them under the reconsider bar, 2026-11-18).
VOICES = {
    "eo": {"Lepticed7": "trusted"},
    "es": {"Marreromarco": "poor"},
    "it": {"Francyskus": "poor"},
    "sw": {"Waithera Were": "trusted"},
}


def voice_ruling(lang, author):
    return VOICES.get(lang, {}).get(author)


# The most one side of a take may stand over the other. A recorder that took the voice on
# one channel only plays it in one ear on headphones: fr Clément Bucco-Lechat's country names
# ran 13–25 dB lopsided, and es UofG Language Modules was heard one-sided at 7–8 dB, while
# every other shipped take stays under 2.5 (measured 2026-10-22). Speakers mix the sides in the
# room, so a lopsided take heard on them passes for good (UofG llave at 8.3 dB): headphones decide.
ONE_SIDED_DB = 5.0


# The longest a take's speech (`audio_measure.speech_span`) may run for the text it is filed under:
# a base for the breath around any word plus a time per letter. Past it a take says more than its
# key — es Arca's "Argentina" and "Uruguay" are a sentence each — or its hum and clicks reach so far
# into the file that the span cannot find the word. 6 of 9074 shipped takes ran past it, all heard as
# wrong or in that run, the next one 0.03 s under (2026-10-22).
SPEECH_BASE_S = 1.5
SPEECH_PER_LETTER_S = 0.15


def is_overlong(speech, text):
    """Speaks longer than [text] takes to say: [speech] seconds over SPEECH_BASE_S plus SPEECH_PER_LETTER_S
    a letter."""
    return speech > SPEECH_BASE_S + SPEECH_PER_LETTER_S * sum(char.isalpha() for char in text)


def is_one_sided(balance):
    """One side near silent: `audio_measure.side_balance` over ONE_SIDED_DB."""
    return balance is not None and balance > ONE_SIDED_DB


_verdicts = None


def verdict(sha256):
    """What a listener rated these bytes — bad, mediocre, okay, good, great — or None."""
    global _verdicts
    if _verdicts is None:
        with open(VERDICTS, encoding='utf-8') as handle:
            _verdicts = {row['sha256']: row['verdict']
                         for row in csv.DictReader(handle, delimiter='\t')}
    return _verdicts.get(sha256)


def _poor(sha256, lang, author):
    return voice_ruling(lang, author) == 'poor' and not is_passed(sha256)


def is_rejected(sha256, lang=None, author=None):
    """Heard as bad, as mediocre where the device voice is good, or by a POOR voice: never ships,
    whatever it scores."""
    heard = verdict(sha256)
    return heard == 'bad' or (heard == 'mediocre' and lang in WELL_VOICED) or _poor(sha256, lang, author)


def is_trusted(lang, author):
    """By a trusted voice: kept against any challenger that only scores higher."""
    return voice_ruling(lang, author) == 'trusted'


def is_doubted(sha256, lang=None, author=None):
    """Heard as bad or mediocre, or by a POOR voice: every other take of the word is tried
    against it."""
    return verdict(sha256) in ('bad', 'mediocre') or _poor(sha256, lang, author)


def heard_over(sha256, other):
    """A listener rated [sha256] above [other]: a challenger heard worse than the take it would replace."""
    ranks = ['bad', 'mediocre', 'okay', 'good', 'great']
    mine, theirs = verdict(sha256), verdict(other)
    return mine in ranks and theirs in ranks and ranks.index(mine) > ranks.index(theirs)


def is_passed(sha256):
    """Heard as okay or better: judged as itself rather than as its poor voice."""
    return verdict(sha256) in ('okay', 'good', 'great')


def is_fair(sha256):
    """Heard as okay, which leans to mediocre: it ships, and a sweep tries every other take of its word."""
    return verdict(sha256) == 'okay'
