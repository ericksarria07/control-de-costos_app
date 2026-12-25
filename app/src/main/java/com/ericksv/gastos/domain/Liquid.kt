package com.ericksv.gastos.domain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign

/**
 * Agua de un recipiente vista de frente: una fila de resortes conectados entre sí. Todo se mide como fracción del
 * alto del recipiente. No sabe nada de Android ni de dibujo; quien la usa llama a [step] en cada cuadro.
 */
class Liquid(level: Float = 0f) {
    var level = level
        private set
    private var levelSpeed = 0f
    private var target = level
    private var tilt = 0f
    private val height = FloatArray(COLUMNS)
    private val speed = FloatArray(COLUMNS)

    /** Ya no hay nada que mover, así que se puede dejar de dibujar. */
    var calm = true
        private set

    /** Altura de la superficie en la columna [i], siempre dentro del recipiente. Vacío, no hay olas. */
    fun surface(i: Int): Float = (level + height[i] * (level / SHALLOW).coerceIn(0f, 1f)).coerceIn(0f, 1f)

    /** Cambia el nivel; el movimiento del agua hace una ola. */
    fun fillTo(value: Float) {
        val next = value.coerceIn(0f, 1f)
        val change = next - target
        if (abs(change) < 0.0005f) return
        target = next
        splash(if (change > 0) 0.25f else 0.75f, -sign(change) * (0.5f + abs(change)))
    }

    /** Inclinación de -1 a 1: positiva si el lado izquierdo está más abajo. */
    fun lean(value: Float) {
        tilt = value.coerceIn(-1f, 1f)
        calm = false
    }

    /** Golpe en el punto [x], de 0 a 1. Con [force] positiva el agua se hunde ahí. */
    fun splash(x: Float, force: Float = 1f) {
        val center = x.coerceIn(0f, 1f) * (COLUMNS - 1)
        for (i in 0 until COLUMNS) {
            val away = (i - center) / SPLASH_WIDTH
            speed[i] -= force.coerceIn(-2f, 2f) * SPLASH_SPEED * exp(-away * away)
        }
        calm = false
    }

    /** Sin animaciones: el agua aparece ya quieta en su nivel. */
    fun settle() {
        level = target
        levelSpeed = 0f
        tilt = 0f
        height.fill(0f)
        speed.fill(0f)
        calm = true
    }

    fun step(seconds: Float) {
        if (calm) return
        // Un cuadro muy lento no debe dar un salto: se avanza en pasos cortos y con un tope.
        var left = seconds.coerceIn(0f, 0.05f)
        while (left > 0f) {
            val dt = minOf(left, STEP)
            advance(dt)
            left -= dt
        }
        if (abs(target - level) < 0.001f && abs(levelSpeed) < 0.004f &&
            (0 until COLUMNS).all { abs(speed[it]) < 0.006f && abs(height[it] - rest(it)) < 0.002f }
        ) {
            level = target
            levelSpeed = 0f
            for (i in 0 until COLUMNS) { height[i] = rest(i); speed[i] = 0f }
            calm = true
        }
    }

    /** Forma en reposo: una recta que sigue a la inclinación. */
    private fun rest(i: Int) = -tilt * MAX_LEAN * (2f * i / (COLUMNS - 1) - 1f)

    private fun advance(dt: Float) {
        levelSpeed += (LEVEL_PULL * (target - level) - LEVEL_DRAG * levelSpeed) * dt
        level = (level + levelSpeed * dt).coerceIn(0f, 1f)
        for (i in 0 until COLUMNS) {
            val before = height[maxOf(i - 1, 0)]
            val after = height[minOf(i + 1, COLUMNS - 1)]
            val push = PULL * (rest(i) - height[i]) + SPREAD * (before + after - 2 * height[i]) - DRAG * speed[i]
            speed[i] += push * dt
        }
        for (i in 0 until COLUMNS) {
            height[i] += speed[i] * dt
            if (abs(height[i]) > MAX_WAVE) {
                height[i] = sign(height[i]) * MAX_WAVE
                speed[i] = 0f
            }
        }
    }

    companion object {
        const val COLUMNS = 40
        /** Nivel de un mes en el que no se ha gastado nada: deja sitio arriba para la ola. */
        const val FULL = 0.86f
        /** Si queda algo, por poco que sea, se ve. */
        const val LEAST = 0.06f

        private const val STEP = 1f / 120f
        private const val PULL = 26f
        private const val SPREAD = 2600f
        private const val DRAG = 1.8f
        private const val LEVEL_PULL = 30f
        private const val LEVEL_DRAG = 9f
        private const val MAX_LEAN = 0.32f
        private const val MAX_WAVE = 0.36f
        private const val SHALLOW = 0.12f
        private const val SPLASH_WIDTH = 4.5f
        private const val SPLASH_SPEED = 3.2f

        /** Parte de los ingresos que queda. Sin ingresos, o si se gastó de más, el recipiente está vacío. */
        fun levelFor(income: Long, spent: Long): Float =
            if (income <= 0 || spent >= income) 0f
            else ((income - spent).toDouble() / income * FULL).toFloat().coerceIn(LEAST, FULL)
    }
}
