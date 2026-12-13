package net.spross.kern.catalog

import net.spross.kern.model.nfcNormalized
import net.spross.kern.model.stressFolded
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The prompt-collision half of [CatalogLintTest] — two words that reach the learner as the
 * same string. A sibling file because the pinned cross-area list is content, and content
 * grows: kept here it never pushes the rest of the catalog rules past the file budget.
 *
 * The two rules differ only in what they do about a collision: one concept pair colliding
 * in two languages is an authoring duplicate, and a single-language merge is legitimate and
 * therefore pinned.
 */
class CatalogCollisionLintTest {
    private val catalog get() = RealCatalog.catalog

    /**
     * Prompt forms as the learner SEES them — text plus `teaches` (both rotate as prompts),
     * NFC- and stress-folded (uk `пі́вніч` is still `північ`).
     * Case-SENSITIVE on purpose: `Husten`/`husten` and `jua`/`kujua` are real visual distinctions
     * that keep noun/verb homographs unambiguous.
     */
    private fun promptForms(raw: RawRealization): List<String> =
        (listOf(raw.text) + raw.teaches).map { stressFolded(nfcNormalized(it)).trim() }

    /** (lang, form) → concept ids sharing it, keeping only the genuine collisions. */
    private fun collisionClusters(): Map<Pair<String, String>, List<String>> {
        val byForm = mutableMapOf<Pair<String, String>, MutableList<String>>()
        for (area in catalog.areas) {
            for ((lang, words) in area.realizations) {
                for ((slug, raw) in words) {
                    for (form in promptForms(raw)) {
                        byForm.getOrPut(lang to form) { mutableListOf() } += "${area.name}/$slug"
                    }
                }
            }
        }
        return byForm.filterValues { it.size > 1 }
    }

    /**
     * One concept PAIR colliding in two languages is one meaning authored twice — unify it
     * (the `variantOf` ruling). Exception, when this fires: if de/en genuinely distinguish
     * the two and only both targets merge them, fix the imprecise realization instead
     * (uk relax/rest was `відпочивати` twice while de keeps entspannen/ausruhen apart).
     */
    @Test
    fun noConceptPairCollidesInTwoLanguages() {
        val langsByPair = mutableMapOf<Pair<String, String>, MutableSet<String>>()
        for ((key, ids) in collisionClusters()) {
            val sorted = ids.sorted()
            for (i in sorted.indices) {
                for (j in i + 1 until sorted.size) {
                    langsByPair.getOrPut(sorted[i] to sorted[j]) { mutableSetOf() } += key.first
                }
            }
        }
        // Reviewed 2026-08-15: weather/time is the Romance family merge (es tiempo,
        // fr temps, it tempo) — one linguistic fact per language, each pinned in
        // [promptCollisionsAreKnown], not the same meaning authored twice.
        // Re-realizing weather as meteo/météo would teach the forecast, not the weather.
        // Reviewed 2026-09-05: that-conj/what is fr `que` and uk `що` — in each language the
        // relative-conjunction and the object interrogative share one word, and de/en/eo/es/it/sw
        // keep them apart, so these are two linguistic facts, not one meaning authored twice.
        val reviewedPairs = mapOf(
            ("time/time" to "weather/weather") to setOf("es", "fr", "it"),
            ("connectors/that-conj" to "questions/what") to setOf("fr", "uk"),
            // Reviewed 2026-09-17: `que` is the comparative conjunction (más grande que, plus
            // grand que) AND the declarative conjunction (sé que, je sais que) — genuinely
            // different grammar in both es and fr, and de/en/eo/it/sw/uk all split the pair
            // (als/dass, than/that, ol/ke, di/che, kuliko/kwamba, ніж/що).
            ("comparison/than" to "connectors/that-conj") to setOf("es", "fr"),
            // Reviewed 2026-10-25: carry/wear is one verb in de/eo/es/fr (tragen, porti,
            // llevar, porter) and two in en/it/sw/uk (carry/wear, portare/indossare,
            // kubeba/kuvaa, нести/носити) — a family merge, not one meaning twice.
            ("clothes/to-wear" to "verbs/to-carry") to setOf("de", "eo", "es", "fr"),
            // Reviewed 2026-10-25: bag/pocket is de `Tasche` and sw `mfuko`, while
            // en/eo/es/fr/it/uk split it — two languages' polysemy, pinned below.
            ("clothes/pocket" to "hall/bag") to setOf("de", "sw"),
            // Reviewed 2026-10-21: de `vor`, eo `antaŭ` and uk `перед` are "before" in time AND
            // "in front of" in space, while en/es/fr/it/sw split the pair (before/in front of,
            // antes de/delante de, avant/devant, prima di/davanti a, kabla ya/mbele ya).
            ("connectors/before" to "place/in-front-of") to setOf("de", "eo", "uk"),
        )
        val duplicated = langsByPair
            .mapValues { (pair, langs) -> langs - reviewedPairs[pair].orEmpty() }
            .filterValues { it.size > 1 }
        assertTrue(duplicated.isEmpty(), "same meaning authored twice: $duplicated")
    }

    /**
     * Single-language collisions are legitimate merges (Swahili has one word where German
     * has two) — answered at runtime, where every concept a prompt stands for answers it
     * ([net.spross.kern.session.TurnGrading]). Listed so a NEW one (adding `nature/river` beside `bedroom/pillow`,
     * both sw `mto`) is reviewed as a merge rather than shipped as an authoring slip.
     */
    @Test
    fun promptCollisionsAreKnown() {
        val unreviewed = collisionClusters()
            .map { (key, ids) -> "${key.first} ${key.second}: ${ids.sorted().joinToString(", ")}" }
            .toSortedSet() - setOf(
                // Reviewed 2026-08-29: de `Schiene` is the train rail AND the medical splint —
                // en/es/fr/it/uk all split the pair (rail/splint, riel/férula, rail/attelle,
                // rotaia/stecca, рейка/шина); sw has no splint card yet. There is no second
                // German word for either sense of "rigid guiding strip," so both stay.
                "de Schiene: illness/splint, transport/rail",
                // Reviewed 2026-08-29: de `Stunde` is the clock hour AND the school period —
                // en/sw both split it (hour/period, saa/kipindi); es/fr/it/uk fold `period`
                // into their `lesson` card instead (clase/classe/lezione/урок already cover
                // it), so `school/period` was deliberately authored de/en/sw-only and this
                // stays one-language.
                "de Stunde: school/period, time/hour",
                // Reviewed 2026-10-25: de `Tasche` is the bag AND the pocket — with sw `mfuko` the
                // pair two languages merge; en/eo/es/fr/it/uk all split it (bag/pocket, sako/poŝo,
                // bolsa/bolsillo, sac/poche, borsa/tasca, сумка/кишеня). `Hosentasche` names one
                // pocket only, so it stays an accepts.
                "de Tasche: clothes/pocket, hall/bag",
                // Reviewed 2026-10-25: de `ausziehen` is taking a garment off AND moving out of a flat;
                // en/eo/es/fr/it/sw/uk all split the pair (take off/move out, demeti/elloĝiĝi, quitarse/irse de casa,
                // enlever/déménager, togliersi/andare via di casa, kuvua/kuhama, знімати/виїжджати).
                "de ausziehen: clothes/to-take-off, living/to-move-out",
                // Reviewed 2026-10-25: de `tragen` is to carry AND to wear (clothes) — the merge de tragen,
                // eo porti, es llevar and fr porter all make, while en/it/sw/uk split the pair
                // (carry/wear, portare/indossare, kubeba/kuvaa, нести/носити); reviewed in
                // [noConceptPairCollidesInTwoLanguages].
                "de tragen: clothes/to-wear, verbs/to-carry",
                // Reviewed 2026-08-29: de `Stock` is the walking stick AND the building floor
                // — en/es/fr/it/uk all split the pair (stick/story, palo/piso, bâton/étage,
                // bastone/piano, палиця/поверх); sw has no shared word either (fimbo/ghorofa).
                // `Etage`/`Stockwerk` name only the floor sense and `Stab`/`Rute` skew formal
                // or archaic for the stick sense, so `Stock` stays the plain word for both.
                "de Stock: living/story, nature/stick",
                // Reviewed 2026-10-22: de `gehen` is to go AND to walk (Janek's ruling) —
                // en/es/fr/it/sw/uk all split the pair (go/walk, ir/caminar, aller/marcher,
                // andare/camminare, kwenda/kutembea, йти/ходити); either answer is right.
                "de gehen: verbs/to-go, verbs/to-walk",
                // Reviewed 2026-12-13: de `sein` is to be AND the possessive his — every other
                // language splits the pair (to be/his, esti/lia, ser/su, être/son, essere/suo,
                // бути/його); German has no second word for either.
                "de sein: pronouns/his, verbs/to-be",
                // Reviewed 2026-10-21: "before" in time and "in front of" in space are one word
                // in de/eo/uk and two in en/es/fr/it/sw (noConceptPairCollidesInTwoLanguages).
                "de vor: connectors/before, place/in-front-of",
                "eo antaŭ: connectors/before, place/in-front-of",
                "uk перед: connectors/before, place/in-front-of",
                // Reviewed 2026-08-29: es `piso` is the apartment/flat AND the building floor
                // it sits on — de/en/eo/fr/it/sw/uk all split the pair (Wohnung/Stock,
                // apartment/story, apartamento/etaĝo, appartement/étage, appartamento/piano,
                // ghorofa ya kuishi/ghorofa, квартира/поверх). `apartamento` already carries
                // its own second sense (the small/vacation flat, see hall/apartment's own
                // note) and is not the everyday word either, so there is no honest repick.
                "es piso: hall/apartment, living/story",
                // Reviewed 2026-12-13: es `plano` is flat AND the city map — de/en/eo/fr/it/uk all
                // split the pair (flach/Stadtplan, flat/city map, plata/urboplano, plat/plan de la ville,
                // piatto/pianta della città, плоский/план міста); `llano` is level land, not a flat object.
                "es plano: directions/city-map, qualities/flat",
                // Reviewed 2026-08-23: `cold` is the illness AND the adjective — English has
                // one word where de/eo/es/fr/it/sw/uk all split it (Erkältung/kalt,
                // malvarmumo/malvarma, resfriado/frío, rhume/froid, raffreddore/freddo,
                // mafua/baridi, застуда/холодний). qualities/cold-adj exists because `hot`
                // needs its polar partner, and illness/cold is the illness a learner asks the
                // doctor about; the adjective carries the de note naming the second sense,
                // the ndege treatment.
                "en cold: illness/cold, qualities/cold-adj",
                // Reviewed 2026-09-05: en `that` is the demonstrative (das dort) AND the
                // conjunction (dass) — de/eo/es/fr/it/sw/uk all split the pair (das dort/dass,
                // tio/ke, eso/que, cela/que, quello/che, hiyo/kwamba, те/що). English has no
                // second word for either, so both stay.
                "en that: connectors/that-conj, questions/that",
                // Reviewed 2026-07-31: `el tiempo` is both Zeit and Wetter. de/en/sw/uk
                // all split it; `clima` is das Klima in Spain, so there is no alternative.
                // Reviewed 2026-08-23: `la dirección` is the direction AND the postal
                // address — de/en/eo/fr/it/sw/uk all split the pair (Richtung/Anschrift,
                // direkto/adreso, direction/adresse, direzione/indirizzo). `el sentido`
                // names only the direction of travel and `el rumbo` a heading, so there is
                // no honest alternative; directions/direction carries the de note naming
                // the second sense, the ndege treatment.
                // Reviewed 2026-10-06: eo `eniri` is entering a room AND boarding a vehicle, the
                // en-/el- pair eo builds both from (eniri/eliri); de/en/fr split them (hereinkommen/einsteigen,
                // to enter/to get on, entrer/monter). `enbusiĝi` names only the bus, so it stays an accepts.
                "eo eniri: hall/to-enter, transport/to-get-on",
                "eo porti: clothes/to-wear, verbs/to-carry",
                "es dirección: directions/direction, personal-details/address",
                // Reviewed 2026-09-05: es `esperar` is to wait AND to hope — de/en/eo/fr/it/sw/uk
                // all split the pair (warten/hoffen, attendre/espérer, kusubiri/kutumaini).
                // `aguardar` for waiting is literary, so both stay one-language.
                "es esperar: mind/to-hope, verbs/to-wait",
                "es llevar: clothes/to-wear, verbs/to-carry",
                // Reviewed 2026-09-17: es `que` is the comparative conjunction (más grande
                // que) AND the declarative (sé que) — de/en/eo/it/sw/uk all split the pair
                // (als/dass, than/that, ol/ke, di/che, kuliko/kwamba, ніж/що). No second
                // Spanish word for either, so both stay.
                "es que: comparison/than, connectors/that-conj",
                // Reviewed 2026-10-17: es `querer` is to want AND to love (te quiero) — de/en/eo/fr/it/uk
                // all split the pair (wollen/lieben, want/love, voli/ami, vouloir/aimer, volere/amare,
                // хотіти/кохати). Reviewed 2026-10-18: emotions/to-love is `amar`, the verb that names
                // love and nothing else; `querer` is the everyday te quiero, so the card teaches it
                // beside amar, and as a teaches entry it still prompts — hence the pin stays.
                "es querer: emotions/to-love, verbs/to-want",
                "es tiempo: time/time, weather/weather",
                // Reviewed 2026-10-18: es `tirar` is ziehen (tirar de la cuerda) AND
                // wegwerfen (tirar la basura) — genuine Spanish polysemy; de/en/eo/fr/it/
                // sw/uk all split the pair. `botar` (throwing away) and `jalar` (pulling)
                // are Latin American, so both stay the everyday `tirar`.
                "es tirar: hall/to-pull, kitchen/to-throw-away",
                // Reviewed 2026-08-15: `le tableau` is the picture on the wall AND the
                // classroom board — genuine French polysemy, one word both areas need
                // as their first pick. Repicking picture as `cadre` would teach the
                // frame; the living/picture card carries a de note naming the second
                // sense, the ndege treatment. Every other language splits the pair,
                // so it stays one-language.
                // Reviewed 2026-08-23: `l'entrée` is the way into a building AND the
                // hallway you step into (and the starter on a menu) — de and en split it
                // (Eingang/Flur, entrance/hallway) and Italian does too, once
                // directions/entrance is `entrata` against hall/hallway `ingresso`, so this
                // stays one-language. `le hall` is a lobby and `le vestibule` is dated, so
                // repicking would teach the wrong register; the card carries the de note.
                // Reviewed 2026-09-17: fr `bureau` is the desk (le meuble) AND the office
                // (la pièce) — de/en/eo/es/it/sw/uk all split the pair (Schreibtisch/Büro,
                // desk/office, skribotablo/oficejo, escritorio/oficina, scrivania/ufficio,
                // meza ya kuandikia/ofisi, письмовий стіл/офіс). No second French word for
                // either — `pupitre` is a school desk, `lieu de travail` is HR speak.
                "fr bureau: desk/desk, work/workplace",
                "fr entrée: directions/entrance, hall/hallway",
                // Reviewed 2026-08-23: `frais` is fresh AND, in the plural, the fees —
                // de/en/eo/es/it/sw/uk all split the pair (frisch/Gebühr, fresco/tasa,
                // fresco/spesa). There is no second word for fresh in French, and `les
                // frais` is what an office actually charges, so both stay; market/fresh
                // carries the de note naming the second sense, the ndege treatment.
                "fr frais: admin/fee, market/fresh",
                // Reviewed 2026-09-05: fr `même` is gleich (le même) AND sogar — de/en/eo/es/it/sw/uk
                // all split the pair (gleich/sogar, same/even, sama/eĉ, igual/incluso, sawa/hata).
                // `pareil` for same skews colloquial and `voire` for even is written French, so both stay.
                "fr même: comparison/same, connectors/even",
                // Reviewed 2026-10-25: fr `mettre` is to put AND to put on (a garment) — de/en/eo/es/it/uk
                // all split the pair (legen/anziehen, put/put on, meti/surmeti, poner/ponerse,
                // mettere/mettersi, класти/одягати); `enfiler` is a slip-on, so it stays an accepts.
                "fr mettre: clothes/to-put-on, verbs/to-put",
                "fr porter: clothes/to-wear, verbs/to-carry",
                // Reviewed 2026-09-05: fr `que` is the conjunction dass AND, as a synonym on
                // questions/what, the object what — with uk `що` it is the one pair two languages
                // merge, and both merges are real polysemy, not one meaning authored twice
                // (reviewed in [noConceptPairCollidesInTwoLanguages]).
                // Reviewed 2026-09-17: the comparative conjunction (plus grand que) adds a
                // third sense — than/that-conj collision reviewed in the es entry above.
                // Reviewed 2026-09-17: fr `nuit` is the night AND an overnight stay (what you
                // book at a hotel: "trois nuits") — de/en/eo/es/it/sw/uk all split the pair
                // (Nacht/Übernachtung, night/overnight stay, noche/alojamiento). `hébergement`
                // is the formal word for accommodation but `nuit` is what a traveler books, so
                // both stay.
                "fr nuit: holidays/overnight-stay, time/night",
                "fr que: comparison/than, connectors/that-conj, questions/what",
                // Reviewed 2026-09-05: `liquide` is the adjective flüssig AND, as `argent
                // liquide`, the everyday word for cash — de/en/eo/es/it/uk all split the pair
                // (flüssig/Bargeld, liquid/cash, likva/kontanta mono). money/cash keeps it as a
                // synonym because it is what a French speaker says at the till; the adjective
                // has no other word at all.
                "fr liquide: money/cash, qualities/liquid",
                "fr tableau: living/picture, school/board",
                // Reviewed 2026-08-15: `le temps` is Zeit and Wetter alike — the same
                // Romance merge `es tiempo` and `it tempo` pin here; `la météo` names
                // the forecast and `le climat` the climate, so there is no honest
                // alternative. The concept pair is allowlisted in
                // [noConceptPairCollidesInTwoLanguages] as the reviewed family-wide merge.
                "fr temps: time/time, weather/weather",
                // Reviewed 2026-08-23: `molto` is both viel and sehr — Italian has one word
                // where de/en/eo/es/fr/sw/uk all split the quantity from the intensifier
                // (viel/sehr, mucho/muy, beaucoup/très, -ingi/sana). `assai` is the only
                // alternative for sehr and is literary, so repicking would teach a register
                // nobody speaks. degree/very and qualities/much stay two concepts because
                // every other language needs them to be; qualities/much's own it note
                // already names the second sense.
                "it molto: degree/very, qualities/much",
                // Reviewed 2026-08-29: `il piano` is the building floor AND a plan — de/en/eo/
                // es/fr/sw/uk all split the pair (Stock/Plan, story/plan, ghorofa/mpango,
                // поверх/план). `piano` is genuinely the everyday word for both ("al primo
                // piano" and "fare un piano"); `livello` for the floor sense reads like a
                // video-game level, not a building one.
                "it piano: living/story, organization/plan",
                // Reviewed 2026-12-13: it `piatto` is flat AND the plate — de/en/eo/es/fr/uk all
                // split the pair (flach/Teller, flat/plate, plata/telero, plano/plato, plat/assiette,
                // плоский/тарілка); `piano` as the adjective is already the floor and the plan.
                "it piatto: kitchen/plate, qualities/flat",
                // Reviewed 2026-12-13: es `estar` is to be AND to be there — to-be teaches it beside
                // ser, the split every learner of Spanish needs, while to-be-there names presence
                // (da sein, ĉeesti, être là, esserci, kuwepo); the other languages have one verb
                // for to be and a second form for presence.
                "es estar: place/to-be-there, verbs/to-be",
                // Reviewed 2026-08-15: `perché` is warum and weil in one word — the
                // interrogative and the causal conjunction genuinely merge in Italian
                // (Perché non vieni? — Perché piove.). Every other language splits them,
                // so the pair stays one-language; repicking poiché/siccome for `because`
                // would teach a formal register no one answers a question in.
                "it perché: connectors/because, questions/why",
                // Reviewed 2026-08-15: `il tempo` is Zeit and Wetter alike — the same
                // Romance merge `es tiempo` pins above; `meteo` names the forecast and
                // `clima` the climate, so there is no honest alternative. The concept
                // pair is allowlisted in [noConceptPairCollidesInTwoLanguages] as the
                // reviewed family-wide merge.
                "it tempo: time/time, weather/weather",
                // Reviewed 2026-07-25: the textbook homonym, and the only entry here that
                // is NOT a merge — sw `mto` is two unrelated senses (river, pillow),
                // not one word covering two German ones. Same treatment either way.
                // Re-pathed 2026-08-04: `outside` split into transport/city/nature and
                // `river` landed in `nature` — the same pair, renamed, not a new one.
                // Reviewed 2026-08-23: `rahisi` is cheap AND easy — de/en/eo/es/fr/it/uk all
                // split the pair (billig/einfach, barato/fácil, economico/facile). `nafuu`
                // is the relief of a better price rather than a low one, so repicking would
                // teach the wrong word; money/cheap carries the de note naming the second
                // sense, the ndege treatment.
                "sw rahisi: money/cheap, qualities/easy",
                // Reviewed 2026-10-16: sw `saa` is the hour AND the clock (and the watch) —
                // de/en/eo/es/fr/it/uk all split the pair (Stunde/Uhr, hour/clock,
                // heure/horloge). There is no other everyday word for either; the clock is the
                // object the hour is read from, a merge rather than a homonym.
                "sw saa: living/clock, time/hour",
                // Reviewed 2026-12-13: sw `sahihi` is correct AND the signature — every other
                // language splits the pair (richtig/Unterschrift, correct/signature,
                // ĝusta/subskribo, correcto/firma, correct/signature, corretto/firma,
                // правильний/підпис), and `sahihi` is the plain word for both.
                "sw sahihi: comparison/correct, personal-details/signature",
                // Reviewed 2026-09-02: sw `mpaka` is the border AND the preposition "until" —
                // de/en/eo/es/fr/it/uk all split the pair (Grenze/bis, border/until,
                // limo/ĝis, frontera/hasta, frontière/jusqu'à, confine/fino a,
                // кордон/до). `hadi` is already `until`'s synonym rather than a second
                // word for the border, and `mpakani` is the locative, so there is no
                // honest repick on either side.
                // Reviewed 2026-09-05: sw `kulia` is the right-hand side AND to cry (ku-lia) —
                // a homonym, not a merge: de/en/eo/es/fr/it/uk all split it (rechts/weinen). The
                // area label tells them apart on produce, and the verb has no other everyday word.
                "sw kulia: emotions/to-cry, place/right",
                // Reviewed 2026-10-18: sw `kupenda` is to like AND to love (Napenda chai · Nakupenda) —
                // one verb, the merge catalog/README.md describes for kuacha; de/en/eo/es/fr/it/uk all split the
                // pair (mögen/lieben, like/love, ŝati/ami, gustar/amar, aimer bien/aimer, piacere/amare,
                // любити/кохати). There is no second everyday Swahili word for either, so both stay.
                "sw kupenda: emotions/to-love, verbs/to-like",
                // Reviewed 2026-10-03: sw `kidogo` is "a little" AND the ki-class form of
                // `-dogo` (small) that qualities/small teaches — one word, since the adverb
                // is that agreement form; every other language splits the pair (wenig/klein).
                "sw kidogo: degree/a-little, qualities/small",
                // sw `takriban` is approximately AND almost — one adverb; every other language splits the pair (etwa/fast).
                "sw takriban: degree/almost, degree/approximately",
                // Reviewed 2026-10-21: sw `kutembea` is to walk AND to go for a walk — one verb,
                // de/en/eo/es/fr/it/uk all split the pair (laufen/spazieren gehen, walk/go for a walk,
                // piediri/promeni, caminar/pasear, marcher/se promener, camminare/fare una passeggiata,
                // ходити/гуляти). There is no second everyday Swahili word for either, so both stay.
                "sw kutembea: nature/to-go-for-walk, verbs/to-walk",
                "sw mpaka: connectors/until, politics/border",
                // Reviewed 2026-10-25: sw `mfuko` is the bag AND the pocket (kaikki: bag, purse, pocket);
                // hall/bag teaches it beside `begi`, and there is no other word for the pocket.
                "sw mfuko: clothes/pocket, hall/bag",
                "sw mto: bedroom/pillow, water/river",
                // Reviewed 2026-08-04: sw `mwezi` is moon and month, exactly as uk `місяць`
                // is — so the moon is authored without uk, which keeps this to one language
                // and pinnable instead of the unfixable two-language pair.
                "sw mwezi: nature/moon, time/month",
                // Reviewed 2026-08-04: `ndege` is the only Swahili word for both bird and
                // airplane; de/en/es/uk all split them. The plane carries a de note so the
                // learner meets the second sense as a fact, not as a surprise.
                "sw ndege: animals/bird, transport/plane",
                // Reviewed 2026-08-04: `nyanya` is the ordinary word for grandmother and for
                // tomato alike, both of them the first word a learner needs in their area.
                // Repicking either would teach the rarer word for no gain.
                "sw nyanya: food/tomato, people/grandmother",
                // Reviewed 2026-09-17: sw `pwani` is the coast AND, as a synonym on
                // holidays/beach, the beach area — de/en/eo/es/fr/it/uk all split the pair
                // (Strand/Küste, beach/coast, playa/costa, spiaggia/costa). `ufukwe` is the
                // primary text for beach, so the collision is synonym-only; both words are
                // the everyday ones a Swahili speaker uses.
                "sw pwani: holidays/beach, water/coast",
                // Reviewed 2026-09-05: uk `з` is with AND since (з учора) — de/en/eo/es/fr/it/sw
                // all split the pair (mit/seit, with/since, kun/ekde, con/desde, avec/depuis,
                // con/da, na/tangu). `від учора` is understood but not what a speaker says, so
                // since sits in time, where the label disambiguates, and both stay.
                // Reviewed 2026-09-17: uk `ніж` is the comparative conjunction (більший
                // ніж) AND the knife — a homonym, not a merge: de/en/eo/es/fr/it/sw all
                // split it (als/Messer, than/knife, ol/tranĉilo, que/cuchillo, que/couteau,
                // di/coltello, kuliko/kisu). The area label tells them apart on produce.
                "uk ніж: comparison/than, kitchen/knife",
                // Reviewed 2026-10-16: uk `сідати` is sitting down AND getting on (сідати в
                // автобус) — one verb, the seat you take; de/en/es/fr/it split it (sich setzen /
                // einsteigen, s'asseoir / monter). `to-sit` became the action to match es/fr/it.
                "uk сідати: living/to-sit, transport/to-get-on",
                // Reviewed 2026-10-17: uk `чистити` is cleaning AND peeling (чистити картоплю) —
                // de/en/eo/es/fr/it/sw all split the pair (putzen/schälen, clean/peel, purigi/senŝeligi,
                // limpiar/pelar, nettoyer/éplucher, pulire/sbucciare, kusafisha/kumenya).
                // `знімати шкірку` is a description, not what a cook says, so both stay.
                "uk чистити: bath/to-clean, kitchen/to-peel",
                // Reviewed 2026-09-25: uk `ім'я` is the name AND the first name on a form —
                // de/en/eo/es/fr/it/sw all split the pair (Name/Vorname, name/first name,
                // nomo/antaŭnomo, nombre/nombre de pila, nom/prénom, nome/nome di battesimo,
                // jina/jina la kwanza). A Ukrainian form asks for `ім'я` itself, so both stay.
                "uk ім'я: greetings/name, personal-details/first-name",
                // Reviewed 2026-09-22: uk `шина` is the car tire AND the medical splint —
                // de/en/eo/es/fr/it all split the pair (Reifen/Schiene, tire/splint, pneŭo/splinto,
                // neumático/férula, pneu/attelle, pneumatico/stecca). `покришка` names only the
                // outer casing and is not what a driver says, so both stay.
                "uk шина: illness/splint, transport/tire",
                "uk з: connectors/with, time/since",
                // Reviewed 2026-10-25: uk `блискавка` is lightning AND the zipper — de/en/eo/es/fr/it/sw
                // all split the pair (Blitz/Reißverschluss, lightning/zipper, fulmo/fulmofermilo,
                // relámpago/cremallera, éclair/fermeture éclair, fulmine/cerniera, umeme/zipu); `змійка`
                // is colloquial, so both stay.
                "uk блискавка: clothes/zipper, weather/lightning",
                // Reviewed 2026-09-14: uk `північ` is midnight AND the north — de/en/eo/es/fr/it/sw
                // all split the pair (Mitternacht/Norden, midnight/north, noktomezo/nordo,
                // medianoche/norte, minuit/nord, mezzanotte/nord, usiku wa manane/kaskazini).
                // `опівніч` is the adverb, not a second noun, so both stay.
                "uk північ: directions/north, time/midnight",
                // Reviewed 2026-09-05: uk `що` is what AND the conjunction that — every other
                // language splits the pair (was/dass, what/that, kio/ke, qué/que, quoi/que,
                // che cosa/che, nini/kwamba). No second Ukrainian word for either, so both stay.
                "uk що: connectors/that-conj, questions/what",
            )
        assertTrue(unreviewed.isEmpty(), "unreviewed prompt collisions — review each as a merge and list it here: $unreviewed")
    }
}
