package konsole

import kotlin.system.measureNanoTime

private const val MAP_SIZE = 512
private const val WARMUP_ITERATIONS = 3
private const val MEASURED_ITERATIONS = 7
private const val FLAG_LOOKUPS_PER_ITERATION = 500_000

fun main() {
    val map = TileMap(
        MAP_SIZE,
        MAP_SIZE,
        IntArray(MAP_SIZE * MAP_SIZE),
    )
    val sheet = SpriteSheet(8, 8, IntArray(64) { 0xFF336699.toInt() })
    val graphics = Graphics(Framebuffer(64, 64), sheet, map)
    TileFlags.load("flags=SOLID\n0=SOLID\n")

    repeat(WARMUP_ITERATIONS) { graphics.map(0, 0) }
    val mapRenderTimes = List(MEASURED_ITERATIONS) {
        measureNanoTime { graphics.map(0, 0) }
    }

    val lookupCount = IntArray(1)
    repeat(WARMUP_ITERATIONS) {
        lookupCount[0] += runFlagLookups(graphics)
    }
    val lookupTimes = List(MEASURED_ITERATIONS) {
        measureNanoTime { lookupCount[0] += runFlagLookups(graphics) }
    }
    check(lookupCount[0] > 0) { "Benchmark flag lookups did not return any positive results." }

    println("Tile-map performance benchmark")
    println("Map: ${MAP_SIZE}x${MAP_SIZE}, sprite: 8x8, framebuffer: 64x64")
    println("Map render median: ${mapRenderTimes.medianMillis()} ms")
    println(
        "Flag lookup median: ${lookupTimes.medianMillis()} ms " +
            "($FLAG_LOOKUPS_PER_ITERATION lookups per iteration)",
    )
}

private fun runFlagLookups(graphics: Graphics): Int {
    var matches = 0
    repeat(FLAG_LOOKUPS_PER_ITERATION) { index ->
        if (graphics.getFlagPixel(index % 64, (index / 64) % 64, "SOLID")) matches++
    }
    return matches
}

private fun List<Long>.medianMillis(): String {
    val median = sorted()[size / 2] / 1_000_000.0
    return "%.3f".format(java.util.Locale.ROOT, median)
}
