package net.spross.kern.design

/**
 * A status icon and its one color.
 * A platform draws each mark's own symbol in [swatch] and never tints it otherwise,
 * so a symbol never means two things by color alone.
 */
enum class Mark(val swatch: Swatch) {
    /** Right, done, or growing. */
    Right(Palette.success),

    /** A wrong pick. */
    Wrong(Palette.wrong),

    /** A settled word or shelf. */
    Settled(Palette.settled),
}
