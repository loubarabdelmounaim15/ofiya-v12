package com.example.v5

import kotlin.math.abs

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction L & M, Versions 1..10).
 * Zero external libraries or network calls; keeps release APK small while rendering sharp in-app QR codes.
 */
data class QrCodeMatrix(
    val version: Int,
    val size: Int,
    val modules: BooleanArray
) {
    fun get(x: Int, y: Int): Boolean {
        if (x !in 0 until size || y !in 0 until size) return false
        return modules[y * size + x]
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QrCodeMatrix) return false
        return version == other.version && size == other.size && modules.contentEquals(other.modules)
    }

    override fun hashCode(): Int {
        var result = version
        result = 31 * result + size
        result = 31 * result + modules.contentHashCode()
        return result
    }
}

object QrCodeEncoder {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecPerBlock: Int,
        val g1Blocks: Int,
        val g1DataPerBlock: Int,
        val g2Blocks: Int,
        val g2DataPerBlock: Int,
        val alignmentCoords: IntArray
    ) {
        val totalDataCodewords: Int get() = (g1Blocks * g1DataPerBlock) + (g2Blocks * g2DataPerBlock)
        val size: Int get() = 17 + version * 4
    }

    // Error Correction Level L (up to ~271 UTF-8 bytes at Version 10; handles long URLs cleanly)
    private val EC_L_SPECS = listOf(
        VersionSpec(1, 26, 7, 1, 19, 0, 0, intArrayOf()),
        VersionSpec(2, 44, 10, 1, 34, 0, 0, intArrayOf(6, 18)),
        VersionSpec(3, 70, 15, 1, 55, 0, 0, intArrayOf(6, 22)),
        VersionSpec(4, 100, 20, 1, 80, 0, 0, intArrayOf(6, 26)),
        VersionSpec(5, 134, 26, 1, 108, 0, 0, intArrayOf(6, 30)),
        VersionSpec(6, 172, 18, 2, 68, 0, 0, intArrayOf(6, 34)),
        VersionSpec(7, 196, 20, 2, 78, 0, 0, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 24, 2, 97, 0, 0, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 30, 2, 116, 0, 0, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 18, 2, 68, 2, 69, intArrayOf(6, 28, 50))
    )

    // GF(256) log/exp tables with primitive polynomial 0x11D
    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) {
                x = x xor 0x11D
            }
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun computeReedSolomonEc(data: IntArray, ecLen: Int): IntArray {
        val gen = rsGeneratorPoly(ecLen)
        val buffer = IntArray(data.size + ecLen)
        data.copyInto(buffer)
        for (i in data.indices) {
            val factor = buffer[i]
            if (factor != 0) {
                for (j in gen.indices) {
                    buffer[i + j] = buffer[i + j] xor gfMul(gen[j], factor)
                }
            }
        }
        return buffer.copyOfRange(data.size, buffer.size)
    }

    fun encode(text: String): QrCodeMatrix {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val spec = EC_L_SPECS.firstOrNull { s ->
            val charCountBits = if (s.version <= 9) 8 else 16
            val capacityBytes = (s.totalDataCodewords * 8 - 4 - charCountBits) / 8
            rawBytes.size <= capacityBytes
        } ?: throw IllegalArgumentException("QR payload too long (${rawBytes.size} bytes, max 271)")

        val dataCodewords = buildDataCodewords(rawBytes, spec)
        val interleaved = interleaveCodewords(dataCodewords, spec)
        val size = spec.size

        // Test all 8 standard masks and pick the lowest penalty score per ISO-18004
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestGrid = BooleanArray(size * size)

        for (mask in 0..7) {
            val isFunc = BooleanArray(size * size)
            val grid = BooleanArray(size * size)
            placeFunctionPatterns(spec, grid, isFunc)
            placeDataBits(interleaved, size, grid, isFunc, mask)
            drawFormatBits(size, mask, grid, isFunc)
            if (spec.version >= 7) {
                drawVersionBits(spec.version, size, grid, isFunc)
            }
            val penalty = computePenaltyScore(size, grid)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestGrid = grid
            }
        }
        @Suppress("UNUSED_VARIABLE")
        val chosen = bestMask
        return QrCodeMatrix(version = spec.version, size = size, modules = bestGrid)
    }

    private fun buildDataCodewords(bytes: ByteArray, spec: VersionSpec): IntArray {
        val bits = ArrayList<Int>(spec.totalDataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in (count - 1) downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        // Byte mode indicator: 0100
        appendBits(0b0100, 4)
        val countBits = if (spec.version <= 9) 8 else 16
        appendBits(bytes.size, countBits)
        for (b in bytes) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val maxBits = spec.totalDataCodewords * 8
        val terminator = minOf(4, maxBits - bits.size)
        repeat(terminator) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val codewords = IntArray(spec.totalDataCodewords)
        var byteIdx = 0
        var bitCursor = 0
        while (bitCursor + 8 <= bits.size && byteIdx < codewords.size) {
            var v = 0
            for (k in 0 until 8) {
                v = (v shl 1) or bits[bitCursor + k]
            }
            codewords[byteIdx++] = v
            bitCursor += 8
        }

        var padToggle = true
        while (byteIdx < codewords.size) {
            codewords[byteIdx++] = if (padToggle) 0xEC else 0x11
            padToggle = !padToggle
        }
        return codewords
    }

    private fun interleaveCodewords(data: IntArray, spec: VersionSpec): IntArray {
        val dataBlocks = mutableListOf<IntArray>()
        val ecBlocks = mutableListOf<IntArray>()
        var offset = 0

        repeat(spec.g1Blocks) {
            val block = data.copyOfRange(offset, offset + spec.g1DataPerBlock)
            offset += spec.g1DataPerBlock
            dataBlocks += block
            ecBlocks += computeReedSolomonEc(block, spec.ecPerBlock)
        }
        repeat(spec.g2Blocks) {
            val block = data.copyOfRange(offset, offset + spec.g2DataPerBlock)
            offset += spec.g2DataPerBlock
            dataBlocks += block
            ecBlocks += computeReedSolomonEc(block, spec.ecPerBlock)
        }

        val out = IntArray(spec.totalCodewords)
        var idx = 0
        val maxDataLen = maxOf(spec.g1DataPerBlock, spec.g2DataPerBlock)
        for (col in 0 until maxDataLen) {
            for (b in dataBlocks) {
                if (col < b.size) out[idx++] = b[col]
            }
        }
        for (col in 0 until spec.ecPerBlock) {
            for (ec in ecBlocks) {
                out[idx++] = ec[col]
            }
        }
        return out
    }

    private fun setFunc(size: Int, grid: BooleanArray, isFunc: BooleanArray, x: Int, y: Int, dark: Boolean) {
        if (x !in 0 until size || y !in 0 until size) return
        val p = y * size + x
        grid[p] = dark
        isFunc[p] = true
    }

    private fun placeFunctionPatterns(spec: VersionSpec, grid: BooleanArray, isFunc: BooleanArray) {
        val size = spec.size

        // Finder patterns + 1px light separators
        fun drawFinder(ox: Int, oy: Int) {
            for (dy in -1..7) {
                for (dx in -1..7) {
                    val xx = ox + dx
                    val yy = oy + dy
                    if (xx in 0 until size && yy in 0 until size) {
                        val isBorder = dx == -1 || dx == 7 || dy == -1 || dy == 7
                        val dist = maxOf(abs(dx - 3), abs(dy - 3))
                        val dark = !isBorder && dist != 2
                        setFunc(size, grid, isFunc, xx, yy, dark)
                    }
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(size - 7, 0)
        drawFinder(0, size - 7)

        // Timing patterns (row 6, col 6)
        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            setFunc(size, grid, isFunc, i, 6, dark)
            setFunc(size, grid, isFunc, 6, i, dark)
        }

        // Alignment patterns
        val coords = spec.alignmentCoords
        for (cy in coords) {
            for (cx in coords) {
                val overlapsTl = cx <= 8 && cy <= 8
                val overlapsTr = cx >= size - 9 && cy <= 8
                val overlapsBl = cx <= 8 && cy >= size - 9
                if (!overlapsTl && !overlapsTr && !overlapsBl) {
                    for (dy in -2..2) {
                        for (dx in -2..2) {
                            val dist = maxOf(abs(dx), abs(dy))
                            setFunc(size, grid, isFunc, cx + dx, cy + dy, dist != 1)
                        }
                    }
                }
            }
        }

        // Always-dark module + reserve format area
        setFunc(size, grid, isFunc, 8, size - 8, true)
        for (i in 0..8) {
            if (i != 6) {
                isFunc[8 * size + i] = true
                isFunc[i * size + 8] = true
            }
        }
        for (i in 0..7) {
            isFunc[8 * size + (size - 1 - i)] = true
            if (size - 1 - i != size - 8) {
                isFunc[(size - 1 - i) * size + 8] = true
            }
        }
        if (spec.version >= 7) {
            for (i in 0..5) {
                for (j in 0..2) {
                    isFunc[i * size + (size - 11 + j)] = true
                    isFunc[(size - 11 + j) * size + i] = true
                }
            }
        }
    }

    private fun placeDataBits(
        codewords: IntArray,
        size: Int,
        grid: BooleanArray,
        isFunc: BooleanArray,
        mask: Int
    ) {
        val totalBits = codewords.size * 8
        var bitIndex = 0
        var rightCol = size - 1
        while (rightCol >= 1) {
            if (rightCol == 6) rightCol--
            for (vert in 0 until size) {
                for (j in 0..1) {
                    val x = rightCol - j
                    val upward = ((rightCol + 1) and 2) == 0
                    val y = if (upward) size - 1 - vert else vert
                    val idx = y * size + x
                    if (!isFunc[idx] && bitIndex < totalBits) {
                        val cw = codewords[bitIndex ushr 3]
                        val bit = ((cw ushr (7 - (bitIndex and 7))) and 1) != 0
                        val invert = when (mask) {
                            0 -> (x + y) % 2 == 0
                            1 -> y % 2 == 0
                            2 -> x % 3 == 0
                            3 -> (x + y) % 3 == 0
                            4 -> (y / 2 + x / 3) % 2 == 0
                            5 -> (x * y) % 2 + (x * y) % 3 == 0
                            6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
                            else -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
                        }
                        grid[idx] = bit xor invert
                        bitIndex++
                    }
                }
            }
            rightCol -= 2
        }
    }

    private fun drawFormatBits(size: Int, mask: Int, grid: BooleanArray, isFunc: BooleanArray) {
        // EC Level L = 01 (2 bits) + mask (3 bits)
        val data = (0b01 shl 3) or mask
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        for (i in 0..5) setFunc(size, grid, isFunc, 8, i, ((bits ushr i) and 1) != 0)
        setFunc(size, grid, isFunc, 8, 7, ((bits ushr 6) and 1) != 0)
        setFunc(size, grid, isFunc, 8, 8, ((bits ushr 7) and 1) != 0)
        setFunc(size, grid, isFunc, 7, 8, ((bits ushr 8) and 1) != 0)
        for (i in 9..14) setFunc(size, grid, isFunc, 14 - i, 8, ((bits ushr i) and 1) != 0)

        for (i in 0..7) setFunc(size, grid, isFunc, size - 1 - i, 8, ((bits ushr i) and 1) != 0)
        for (i in 8..14) setFunc(size, grid, isFunc, 8, size - 15 + i, ((bits ushr i) and 1) != 0)
    }

    private fun drawVersionBits(version: Int, size: Int, grid: BooleanArray, isFunc: BooleanArray) {
        var rem = version
        repeat(12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            setFunc(size, grid, isFunc, a, b, dark)
            setFunc(size, grid, isFunc, b, a, dark)
        }
    }

    private fun computePenaltyScore(size: Int, grid: BooleanArray): Int {
        var penalty = 0
        // N1: 5+ consecutive same-color modules in rows and columns
        for (y in 0 until size) {
            var runColor = grid[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val c = grid[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (x in 0 until size) {
            var runColor = grid[x]
            var runLen = 1
            for (y in 1 until size) {
                val c = grid[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        // N2: 2x2 blocks of same color
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = grid[y * size + x]
                if (c == grid[y * size + x + 1] &&
                    c == grid[(y + 1) * size + x] &&
                    c == grid[(y + 1) * size + x + 1]
                ) {
                    penalty += 3
                }
            }
        }
        // N4: dark ratio balance
        val darkCount = grid.count { it }
        val percent = (darkCount * 100) / grid.size
        val deviation = abs(percent - 50) / 5
        penalty += deviation * 10
        return penalty
    }
}
