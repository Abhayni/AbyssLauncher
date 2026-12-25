/*
 * Abyss Launcher — Custom Deep-Space Starfield & Meteors Particle Simulator
 * Created by Abhay (@Abhayni) — Engine powered by ZalithLauncher 2 (GPL-3.0)
 */

package com.movtery.zalithlauncher.ui.theme.festivals.simulations

import kotlin.math.sin
import kotlin.random.Random

/**
 * Drifting twinkling stars with occasional cyan shooting meteors streaking diagonally.
 * Stars have variant < 0.90; meteors have variant >= 0.90.
 */
class StarfieldSimulator(
    random: Random
) : ParticleSimulator(random) {

    override fun onUpdate(deltaSeconds: Float) {
        if (particles.isEmpty()) {
            repeat(scaledCount(110)) {
                spawn {
                    initStar(this)
                    x = random.nextFloat() * width
                    y = random.nextFloat() * height
                    px = x
                    py = y
                }
            }
            // Shooting meteors
            repeat(3) {
                spawn { initMeteor(this, randomStart = true) }
            }
        }

        for (p in particles) {
            p.px = p.x
            p.py = p.y

            if (p.variant >= 0.90f) {
                p.x += p.vx * deltaSeconds
                p.y += p.vy * deltaSeconds
                p.life += deltaSeconds
                p.alpha = if (p.life < 0.1f) 0f else (1f - (p.life / p.maxLife)).coerceIn(0f, 1f)
                if (p.life >= p.maxLife || p.x < -120f || p.y > height + 120f) {
                    initMeteor(p, randomStart = false)
                }
            } else {
                p.y += p.vy * deltaSeconds
                p.alpha = 0.25f + 0.75f * (0.5f + 0.5f * sin(elapsed * (1.2f + p.variant * 2.5f) + p.phase))
                if (p.y > height + p.size) {
                    p.y = -p.size
                    p.x = random.nextFloat() * width
                    p.px = p.x
                    p.py = p.y
                }
            }
        }
    }

    private fun initStar(p: Particle) {
        p.variant = random.nextFloat() * 0.85f
        p.phase = random.nextFloat() * (2f * Math.PI.toFloat())
        p.size = (0.9f + random.nextFloat() * 2.0f) * density
        p.vy = (4f + random.nextFloat() * 14f) * density
        p.vx = 0f
        p.alpha = 0.7f
    }

    private fun initMeteor(p: Particle, randomStart: Boolean) {
        p.variant = 0.95f
        p.life = if (randomStart) -random.nextFloat() * 3f else -(1.5f + random.nextFloat() * 4f)
        p.maxLife = 0.9f + random.nextFloat() * 0.6f
        p.x = width * (0.35f + random.nextFloat() * 0.75f)
        p.y = random.nextFloat() * height * 0.35f
        p.px = p.x
        p.py = p.y
        val speed = (340f + random.nextFloat() * 180f) * density
        p.vx = -speed * 0.85f
        p.vy = speed * 0.52f
        p.size = (1.6f + random.nextFloat() * 1.4f) * density
        p.alpha = 0f
    }
}
