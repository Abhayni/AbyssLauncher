/*
 * Abyss Launcher — Custom Rising Void Embers Particle Simulator
 * Created by Abhay (@Abhayni) — Engine powered by ZalithLauncher 2 (GPL-3.0)
 */

package com.movtery.zalithlauncher.ui.theme.festivals.simulations

import kotlin.math.sin
import kotlin.random.Random

/**
 * Glowing neon violet, cyan, and magenta void embers rising gently from the bottom edge.
 */
class AbyssEmbersSimulator(
    random: Random
) : ParticleSimulator(random) {

    override fun onUpdate(deltaSeconds: Float) {
        if (particles.isEmpty()) {
            repeat(scaledCount(64)) {
                spawn {
                    initEmber(this)
                    y = random.nextFloat() * height
                    py = y
                }
            }
        }

        for (p in particles) {
            p.px = p.x
            p.py = p.y

            val sway = sin(elapsed * (0.9f + p.variant * 0.7f) + p.phase) * 20f * density
            p.x += sway * deltaSeconds
            p.y -= p.vy * deltaSeconds

            val pulse = 0.55f + 0.45f * sin(elapsed * 2.4f + p.phase)
            val edgeFade = when {
                p.y < height * 0.14f -> (p.y / (height * 0.14f)).coerceIn(0f, 1f)
                p.y > height * 0.90f -> ((height - p.y) / (height * 0.10f)).coerceIn(0f, 1f)
                else -> 1f
            }
            p.alpha = pulse * edgeFade

            if (p.x < -MARGIN) p.x = width + MARGIN
            else if (p.x > width + MARGIN) p.x = -MARGIN

            if (p.y < -p.size * 4f) {
                initEmber(p)
                p.y = height + p.size * 2f
                p.py = p.y
            }
        }
    }

    private fun initEmber(p: Particle) {
        p.x = random.nextFloat() * width
        p.px = p.x
        p.variant = random.nextFloat()
        p.phase = random.nextFloat() * (2f * Math.PI.toFloat())
        p.size = (2.0f + random.nextFloat() * 3.8f) * density
        p.vy = (22f + random.nextFloat() * 44f) * density
        p.alpha = 0.7f
    }

    companion object {
        private const val MARGIN = 32f
    }
}
