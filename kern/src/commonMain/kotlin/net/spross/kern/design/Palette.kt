package net.spross.kern.design

/** One named color as its light/dark hex pair (0xRRGGBB, no alpha) — see [Palette]. */
data class Swatch(val light: Int, val dark: Int)

/**
 * The app's full color table. The single source for iOS app and Android, which link this
 * directly; the Watch app and both widget extensions don't link kern (avoids pulling a
 * Kotlin/Native framework into a standalone target over a color table), the website and the
 * print sheets are CSS, and Android's window background is XML the theme reads before Compose
 * draws — all of them hand-copy, and `PaletteParityTest` (`:kern` jvmTest) holds every copy
 * to these same values.
 */
object Palette {
    // Surfaces — stone paper with a moss cast, never plain white/gray.
    val background = Swatch(0xF2F1EA, 0x000000)
    val surface = Swatch(0xFBFBF6, 0x1C231E)
    val surfaceTint = Swatch(0xE5E8DE, 0x27302A)

    /**
     * Decorative hairline — dividers and the ring groove.
     * Deliberately below 3:1: nothing relies on it to find an edge.
     */
    val separator = Swatch(0xD3D6CA, 0x3A443D)

    /**
     * A line that must be SEEN — the answer field's edge is a control boundary,
     * so it owes 3:1 where the decorative hairline does not.
     */
    val borderStrong = Swatch(0x868D7C, 0x707C72)

    // Text — deep forest ink instead of pure black/gray.
    val textPrimary = Swatch(0x1E2620, 0xE9F0EA)
    val textSecondary = Swatch(0x4F584E, 0xADBBAF)

    /** Text/glyphs drawn ON a filled pastel accent (article pills, a ladder's marks); [labelOn] picks it. */
    val onColor = Swatch(0xFBFBF6, 0x121714)

    /** Text/glyphs drawn ON a clay fill (buttons): light in both schemes, the system's own label. */
    val onAccent = Swatch(0xFBFBF6, 0xFFFFFF)

    // Accents — ink strength.

    /**
     * Clay — the app's fill more than its ink, and the one accent alike in both schemes:
     * a mid clay that carries a light button label at large text's 3:1, and where it is drawn as ink
     * (a selected tab, a link) owes the 3:1 of a control rather than body text's 4.5:1.
     */
    val accent = Swatch(0xD6581C, 0xD6581C)
    val teal = Swatch(0x0D566E, 0x6FCFE8) // ocean
    val success = Swatch(0x256232, 0x8AE39B) // forest
    val amber = Swatch(0x87510A, 0xF2C078) // ochre — a near miss, or an answer shown

    /**
     * Brick — a miss, and the one accent cut BELOW the ink-strength band on paper.
     * Equal ink strength is what makes every accent legible on the same page,
     * and it is also what made this one and [success] the same BRIGHTNESS (they sat 1.01 apart):
     * red-green is the pairing the app leans on hardest and the one 8% of men cannot read by hue,
     * so the two accents a verdict is told apart by owe each other a luminance step
     * — 2.02 here — on top of what they each owe the paper.
     * Dark mode already carries one and keeps its lighter brick.
     */
    val wrong = Swatch(0x70211E, 0xF08D86)

    /**
     * The settled stage's own color — NOT [teal]. [teal] sits only ~15°
     * from [der] on the hue wheel (both read as blue at a badge's size); this one is
     * pulled toward green until it reads unmistakably as jade rather than another blue.
     */
    val settled = Swatch(0x0F766E, 0x5EEAD4)

    // The trees draw with these alone, so a UI color can change without touching a tree.
    /** The ground's soft shadow under a trunk. */
    val ground = Swatch(0xD3D6CA, 0x3A443D)
    /** Trunk, limbs and twigs, and a blossom's eye. */
    val wood = Swatch(0x868D7C, 0x707C72)
    /** The trunk's shaded side, laid thinly over the wood. */
    val woodShade = Swatch(0x1E2620, 0xE9F0EA)
    /** A leaf, and a seedling; [leafDeep] and [leafLight] are the crown's tones either side of it. */
    val leaf = Swatch(0x256232, 0x8AE39B)
    val leafDeep = Swatch(0x18602C, 0x6FDC85)
    val leafLight = Swatch(0x3F8A4E, 0xB4F0BF)
    /** A bud: a scale of wood, the word has not leafed out yet. */
    val bud = Swatch(0x87510A, 0xF2C078)
    /** The two leaflets breaking out of a bud: spring's yellow-green, paler and fresher than any leaf. */
    val shoot = Swatch(0x6E9F1C, 0xC2E66A)
    /** A leaf fallen by the trunk: a word that lapsed. */
    val fallen = Swatch(0x87510A, 0xF2C078)
    // The tree's marks, apart from each other and from the leaves by hue and lightness alike.
    /** Open blossom: a golden yellow that holds against the light ground, clear of the ochre a bud wears. */
    val blossom = Swatch(0xDDA020, 0xF2DC6E)
    /** Ripe fruit: a clear red. */
    val fruit = Swatch(0xC8352E, 0xE5584F)
    /** A fruit's shaded side, and the glint on its lit one. */
    val fruitDeep = Swatch(0x9E2420, 0xC23F38)
    val fruitLight = Swatch(0xE5675F, 0xF48F86)

    /**
     * The tinted-pill fill: an accent at this alpha over the card surface.
     * A verdict or a standing wears its color as a wash, never as a saturated slab.
     */
    const val WASH = 0.14

    /**
     * A turned card's face: its back's accent at this alpha, the same hue gentler,
     * so turning a card reads as opening it and leaves green to the found pair.
     */
    const val FACE_WASH = 0.06

    /** A found memory card: stronger than [WASH], so it stands out among open cards already wearing [FACE_WASH]. */
    const val FOUND_WASH = 0.28

    /** The edge that closes a washed tile — a verdict button, the correction box: its accent at this alpha. */
    const val EDGE = 0.35

    /** Today's empty column in the activity strip: an accent outline at this alpha, a slot not yet filled. */
    const val TODAY_OUTLINE = 0.5

    /** A control with nothing to do yet — the speaker before there is audio — dims its glyph to this alpha. */
    const val DIMMED = 0.35

    /** A button's second line in the language being learned sits at this alpha under its first. */
    const val SUBTITLE = 0.75

    // Gendered articles.
    val der = Swatch(0x134E85, 0x90CBFF)
    val die = Swatch(0x9A2050, 0xFF9EC0)
    val das = Swatch(0x18602C, 0x6FDC85)

    /** The label drawn on a fill of [ink]: [onAccent] on clay, [onColor] on every pastel. */
    fun labelOn(ink: ConfettiInk): Swatch = if (ink == ConfettiInk.ACCENT) onAccent else onColor
}
