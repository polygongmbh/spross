package net.spross.kern.design

/**
 * How an answered control moves as its verdict lands, beside its chime and color:
 * a right pick or a clean answer springs up once, a wrong pick shakes once.
 * The platform skips both with the system's animations off.
 */
enum class VerdictMotion { None, Pop, Shake }
