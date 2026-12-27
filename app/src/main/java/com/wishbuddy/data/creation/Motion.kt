package com.wishbuddy.data.creation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class Anim { NONE, FADE, SLIDE, ZOOM, BOUNCE, FLOAT, REVEAL }

enum class Effect { NONE, CONFETTI, HEARTS, STARS }

enum class Tint { NONE, WARM, COOL, MONO }

enum class Music { NONE, PARTY, GENTLE, CHEER }

/** How an item differs from its resting place at one moment. Offsets are fractions of the canvas. */
data class Pose(val alpha: Float = 1f, val dx: Float = 0f, val dy: Float = 0f, val scale: Float = 1f, val reveal: Float = 1f)

private const val INTRO = 0.8f
private const val OUTRO = 0.5f
private const val STAGGER = 0.3f

private fun ease(t: Float): Float {
    val left = 1 - t.coerceIn(0f, 1f)
    return 1 - left * left * left
}

/**
 * The pose of the [index]th layer at [time] seconds of a [duration] second clip. Items enter one
 * after another so the wish builds up instead of appearing at once.
 */
fun pose(anim: Anim, index: Int, time: Float, duration: Int, speed: Float): Pose {
    val t = (time - index * STAGGER) * speed
    val wave = (2 * PI * t).toFloat()
    return when (anim) {
        Anim.NONE -> Pose()
        // Fading out too lets a looping GIF restart without a jump.
        Anim.FADE -> Pose(alpha = minOf(ease(t / INTRO), ((duration - time) / OUTRO).coerceIn(0f, 1f)))
        Anim.SLIDE -> Pose(alpha = if (t <= 0) 0f else 1f, dx = ease(t / INTRO) - 1)
        Anim.ZOOM -> Pose(alpha = if (t <= 0) 0f else 1f, scale = 0.2f + 0.8f * ease(t / INTRO))
        Anim.BOUNCE -> Pose(dy = -0.05f * abs(sin(wave * 0.6f)))
        Anim.FLOAT -> Pose(dy = 0.02f * sin(wave * 0.4f))
        Anim.REVEAL -> Pose(reveal = (t / (INTRO * 2)).coerceIn(0f, 1f))
    }
}
