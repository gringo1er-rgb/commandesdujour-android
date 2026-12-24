package fr.delaguila.commandesdujour

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import fr.delaguila.commandesdujour.data.QrConfigParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.abs

class QrPairingTest {

    @Test
    fun parsePrestaShopUriScheme() {
        val raw = "cdj://connect?url=https%3A%2F%2Fma-boutique.fr%2Fshop%2F&token=cdj-0123456789abcdef0123456789abcdef01234567"
        val parsed = QrConfigParser.parse(raw)
        assertNotNull(parsed)
        assertEquals("https://ma-boutique.fr/shop", parsed!!.url)
        assertEquals("cdj-0123456789abcdef0123456789abcdef01234567", parsed.token)
    }

    @Test
    fun parseJsonPayloadFallback() {
        val raw = """{"url":"https://exemple.com/","token":"cdj-abc123"}"""
        val parsed = QrConfigParser.parse(raw)
        assertNotNull(parsed)
        assertEquals("https://exemple.com", parsed!!.url)
        assertEquals("cdj-abc123", parsed.token)
    }

    @Test
    fun rejectsUnrelatedQrCodes() {
        assertNull(QrConfigParser.parse("https://google.com"))
        assertNull(QrConfigParser.parse("cdj://connect?url=https%3A%2F%2Fshop.fr"))
        assertNull(QrConfigParser.parse(""))
        assertNull(QrConfigParser.parse(null))
    }

    /**
     * Vérifie que l'algorithme exact de QrCodeSvg.php (versions 1..12, niveau M)
     * produit des QR codes 100 % conformes ISO/IEC 18004 décodés sans erreur par ZXing.
     */
    @Test
    fun phpQrAlgorithmDecodesWithZxingAcrossVersions() {
        val payloads = listOf(
            "cdj://connect?url=https%3A%2F%2Fshop.fr&token=cdj-1234", // V3/V4
            "cdj://connect?url=https%3A%2F%2Fma-boutique-prestashop.fr&token=cdj-0123456789abcdef0123456789abcdef01234567", // V6
            "cdj://connect?url=https%3A%2F%2Fune-tres-longue-adresse-de-boutique.prestashop.example.com%2Ffr%2Fboutique&token=cdj-0123456789abcdef0123456789abcdef01234567", // V8+ (with version info!)
        )
        val reader = MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
        }

        for (payload in payloads) {
            val matrix = encodeLikePhpQrCodeSvg(payload)
            val quiet = 4
            val scale = 4
            val n = matrix.size
            val dim = (n + quiet * 2) * scale
            val pixels = IntArray(dim * dim) { 0xFFFFFFFF.toInt() }
            for (y in 0 until n) {
                for (x in 0 until n) {
                    if (matrix[y][x]) {
                        val baseX = (x + quiet) * scale
                        val baseY = (y + quiet) * scale
                        for (dy in 0 until scale) {
                            for (dx in 0 until scale) {
                                pixels[(baseY + dy) * dim + (baseX + dx)] = 0xFF000000.toInt()
                            }
                        }
                    }
                }
            }
            val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(dim, dim, pixels)))
            val decoded = reader.decodeWithState(bitmap).text
            reader.reset()
            assertEquals(payload, decoded)
            val parsed = QrConfigParser.parse(decoded)
            assertNotNull(parsed)
        }
    }

    // Miroir fidèle de commandesdujour/classes/QrCodeSvg.php pour validation croisée ZXing
    private fun encodeLikePhpQrCodeSvg(payload: String): Array<BooleanArray> {
        val eccM = mapOf(
            1 to intArrayOf(16, 10, 1, 16, 0, 0),
            2 to intArrayOf(28, 16, 1, 28, 0, 0),
            3 to intArrayOf(44, 26, 1, 44, 0, 0),
            4 to intArrayOf(64, 18, 2, 32, 0, 0),
            5 to intArrayOf(86, 24, 2, 43, 0, 0),
            6 to intArrayOf(108, 16, 4, 27, 0, 0),
            7 to intArrayOf(124, 18, 4, 31, 0, 0),
            8 to intArrayOf(154, 22, 2, 38, 2, 39),
            9 to intArrayOf(182, 22, 3, 36, 2, 37),
            10 to intArrayOf(216, 26, 4, 43, 1, 44),
            11 to intArrayOf(254, 30, 1, 50, 4, 51),
            12 to intArrayOf(290, 22, 6, 36, 2, 37),
        )
        val alignTable = mapOf(
            1 to intArrayOf(),
            2 to intArrayOf(6, 18),
            3 to intArrayOf(6, 22),
            4 to intArrayOf(6, 26),
            5 to intArrayOf(6, 30),
            6 to intArrayOf(6, 34),
            7 to intArrayOf(6, 22, 38),
            8 to intArrayOf(6, 24, 42),
            9 to intArrayOf(6, 26, 46),
            10 to intArrayOf(6, 28, 50),
            11 to intArrayOf(6, 30, 54),
            12 to intArrayOf(6, 32, 58),
        )

        val bytes = payload.toByteArray(Charsets.UTF_8).map { it.toInt() and 0xFF }
        val version = eccM.entries.first { (v, spec) ->
            4 + (if (v <= 9) 8 else 16) + bytes.size * 8 <= spec[0] * 8
        }.key
        val spec = eccM.getValue(version)
        val totalData = spec[0]
        val ecPerBlock = spec[1]
        val g1Blocks = spec[2]
        val g1Data = spec[3]
        val g2Blocks = spec[4]
        val g2Data = spec[5]

        val bits = ArrayList<Int>()
        fun appendBits(v: Int, c: Int) { for (i in c - 1 downTo 0) bits.add((v shr i) and 1) }
        appendBits(0b0100, 4)
        appendBits(bytes.size, if (version <= 9) 8 else 16)
        bytes.forEach { appendBits(it, 8) }
        appendBits(0, minOf(4, totalData * 8 - bits.size))
        while (bits.size % 8 != 0) bits.add(0)

        val dataCw = ArrayList<Int>()
        for (i in bits.indices step 8) {
            var v = 0
            for (j in 0 until 8) v = (v shl 1) or bits[i + j]
            dataCw.add(v)
        }
        val pads = intArrayOf(0xEC, 0x11)
        var pIdx = 0
        while (dataCw.size < totalData) dataCw.add(pads[pIdx++ % 2])

        fun gfMul(x: Int, y: Int): Int {
            var z = 0
            for (i in 7 downTo 0) {
                z = (z shl 1) xor ((z shr 7) * 0x11D)
                z = z xor (((y shr i) and 1) * x)
            }
            return z
        }
        fun rsGen(deg: Int): IntArray {
            val res = IntArray(deg)
            res[deg - 1] = 1
            var root = 1
            for (i in 0 until deg) {
                for (j in 0 until deg) {
                    res[j] = gfMul(res[j], root)
                    if (j + 1 < deg) res[j] = res[j] xor res[j + 1]
                }
                root = gfMul(root, 0x02)
            }
            return res
        }
        fun rsRem(data: List<Int>, gen: IntArray): IntArray {
            val rem = IntArray(gen.size)
            for (b in data) {
                val factor = b xor rem[0]
                for (i in 0 until gen.size - 1) rem[i] = rem[i + 1]
                rem[gen.size - 1] = 0
                for (i in gen.indices) rem[i] = rem[i] xor gfMul(gen[i], factor)
            }
            return rem
        }

        val gen = rsGen(ecPerBlock)
        val dataBlocks = ArrayList<List<Int>>()
        val ecBlocks = ArrayList<IntArray>()
        var off = 0
        repeat(g1Blocks) {
            val blk = dataCw.subList(off, off + g1Data); off += g1Data
            dataBlocks.add(blk); ecBlocks.add(rsRem(blk, gen))
        }
        repeat(g2Blocks) {
            val blk = dataCw.subList(off, off + g2Data); off += g2Data
            dataBlocks.add(blk); ecBlocks.add(rsRem(blk, gen))
        }

        val interleaved = ArrayList<Int>()
        for (i in 0 until maxOf(g1Data, g2Data)) for (blk in dataBlocks) if (i < blk.size) interleaved.add(blk[i])
        for (i in 0 until ecPerBlock) for (ec in ecBlocks) interleaved.add(ec[i])

        val size = version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val isFunc = Array(size) { BooleanArray(size) }
        fun setFunc(x: Int, y: Int, dark: Boolean) { modules[y][x] = dark; isFunc[y][x] = true }
        fun drawFinder(ox: Int, oy: Int) {
            for (dy in -1..7) for (dx in -1..7) {
                val x = ox + dx; val y = oy + dy
                if (x in 0 until size && y in 0 until size) {
                    val inSq = dx in 0..6 && dy in 0..6
                    val dark = inSq && (dx == 0 || dx == 6 || dy == 0 || dy == 6 || (dx in 2..4 && dy in 2..4))
                    setFunc(x, y, dark)
                }
            }
        }
        drawFinder(0, 0); drawFinder(size - 7, 0); drawFinder(0, size - 7)
        for (i in 8 until size - 8) { setFunc(i, 6, i % 2 == 0); setFunc(6, i, i % 2 == 0) }
        val align = alignTable.getValue(version)
        for (i in align.indices) for (j in align.indices) {
            if ((i == 0 && j == 0) || (i == 0 && j == align.lastIndex) || (i == align.lastIndex && j == 0)) continue
            for (dy in -2..2) for (dx in -2..2) setFunc(align[i] + dx, align[j] + dy, maxOf(abs(dx), abs(dy)) != 1)
        }
        for (i in 0..8) if (i != 6) { setFunc(8, i, false); setFunc(i, 8, false) }
        for (i in 0 until 8) setFunc(size - 1 - i, 8, false)
        for (i in 0 until 7) setFunc(8, size - 1 - i, false)
        setFunc(8, size - 8, true)
        if (version >= 7) {
            var rem = version
            repeat(12) { rem = (rem shl 1) xor (if (((rem shr 11) and 1) == 1) 0x1F25 else 0) }
            val vBits = (version shl 12) or rem
            for (i in 0 until 18) {
                val dark = ((vBits shr i) and 1) == 1
                val a = size - 11 + (i % 3); val b = i / 3
                setFunc(a, b, dark); setFunc(b, a, dark)
            }
        }

        val bitStream = ArrayList<Boolean>()
        for (cw in interleaved) for (b in 7 downTo 0) bitStream.add(((cw shr b) and 1) == 1)
        var bIdx = 0
        var upward = true
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                val y = if (upward) size - 1 - vert else vert
                for (j in 0 until 2) {
                    val x = right - j
                    if (!isFunc[y][x]) {
                        modules[y][x] = if (bIdx < bitStream.size) bitStream[bIdx] else false
                        bIdx++
                    }
                }
            }
            upward = !upward
            right -= 2
        }

        // Apply mask 0 & format info (identical to PHP)
        val mask = 0
        for (y in 0 until size) for (x in 0 until size) {
            if (!isFunc[y][x] && (x + y) % 2 == 0) modules[y][x] = !modules[y][x]
        }
        val fData = (0b00 shl 3) or mask
        var fRem = fData
        repeat(10) { fRem = (fRem shl 1) xor (if (((fRem shr 9) and 1) == 1) 0x537 else 0) }
        val fBits = ((fData shl 10) or fRem) xor 0x5412
        for (i in 0..5) modules[i][8] = ((fBits shr i) and 1) == 1
        modules[7][8] = ((fBits shr 6) and 1) == 1
        modules[8][8] = ((fBits shr 7) and 1) == 1
        modules[8][7] = ((fBits shr 8) and 1) == 1
        for (i in 9 until 15) modules[8][14 - i] = ((fBits shr i) and 1) == 1
        for (i in 0 until 8) modules[8][size - 1 - i] = ((fBits shr i) and 1) == 1
        for (i in 8 until 15) modules[size - 15 + i][8] = ((fBits shr i) and 1) == 1
        modules[size - 8][8] = true

        return modules
    }
}
