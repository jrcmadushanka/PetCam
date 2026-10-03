package com.civdevops.petcam.feature.camera

internal const val SOUND_WHEEL_COUNT = 20_000

internal fun soundWheelCount(soundCount: Int): Int {
    require(soundCount > 0)
    return if (soundCount == 1) 1 else maxOf(SOUND_WHEEL_COUNT, soundCount)
}

internal fun soundWheelIndex(virtualIndex: Int, soundCount: Int): Int {
    require(soundCount > 0)
    return Math.floorMod(virtualIndex, soundCount)
}

internal fun initialSoundWheelIndex(soundIndex: Int, soundCount: Int): Int {
    require(soundCount > 0 && soundIndex in 0 until soundCount)
    return soundWheelCount(soundCount) / 2 / soundCount * soundCount + soundIndex
}

internal fun nearestSoundWheelIndex(current: Int, soundIndex: Int, soundCount: Int): Int {
    require(soundCount > 0 && soundIndex in 0 until soundCount)
    val cycle = current.toLong() / soundCount * soundCount + soundIndex
    return listOf(cycle - soundCount, cycle, cycle + soundCount)
        .filter { it >= 0 && it < soundWheelCount(soundCount) }
        .minBy { kotlin.math.abs(it - current) }.toInt()
}
