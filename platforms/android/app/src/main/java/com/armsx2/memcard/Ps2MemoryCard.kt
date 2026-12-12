package com.armsx2.memcard

import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.util.Calendar
import java.util.TimeZone

/**
 * One save folder on a PS2 memory card, as Memory Card Covers needs it: the folder name (which
 * carries the game's serial), when it was last written, and its files, read on demand from the
 * card it came from (so only while that card is open).
 */
class Ps2Save internal constructor(
    val folder: String,
    val modifiedMillis: Long,
    private val files: Map<String, () -> ByteArray?>,
    /** What the save's files take on the card, in bytes (their lengths added up). */
    val sizeBytes: Long = 0L,
) {
    val fileNames: Set<String> get() = files.keys

    /** A file's bytes, or null if it is missing or unreadable. Exact name first, then any case,
     *  since icon.sys names its icon files by hand and not every game got the case right. */
    fun read(name: String): ByteArray? {
        val reader = files[name] ?: files.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
        return runCatching { reader?.invoke() }.getOrNull()
    }

    /** The disc serial the folder names, "BASLUS-20776spidermn" -> "SLUS-20776", or null. */
    val serial: String? get() = serialOf(folder)

    companion object {
        // A save folder is a two-letter region prefix (BA America, BE Europe, BI Japan...), then
        // the product code; whatever follows is the game's own.
        private val folderSerial = Regex("""^B[A-Z]([A-Z]{4})[-_]?(\d{3})\.?(\d{2})""")

        fun serialOf(folder: String): String? =
            folderSerial.find(folder.uppercase())?.let { "${it.groupValues[1]}-${it.groupValues[2]}${it.groupValues[3]}" }
    }
}

/**
 * Reads the saves on a PS2 memory card: a card image (.ps2, of any size, with or without the 16
 * bytes of ECC that follow each 512-byte page) or a PCSX2 folder card. Read-only and defensive: a
 * card that is unformatted, truncated or corrupt yields what it can, or nothing, and never throws.
 *
 * Images are read a page at a time rather than whole, since a card image can be 128 MB.
 */
object Ps2MemoryCard {
    private const val MAGIC = "Sony PS2 Memory Card Format "
    private const val PAGE = 512
    private const val ENTRY = 512
    private const val MODE_EXISTS = 0x8000
    private const val MODE_DIR = 0x0020
    private const val MODE_FILE = 0x0010

    /** An open card. Its saves read their files from it, so use them before closing it. */
    interface Card : Closeable {
        fun saves(): List<Ps2Save>
    }

    fun open(file: File): Card? = runCatching {
        when {
            file.isDirectory -> FolderCard(file)
            file.isFile -> ImageCard.open(file)
            else -> null
        }
    }.getOrNull()

    /** The names of the save folders on [file]; opens the card and closes it again. */
    fun saveNames(file: File): List<String> = open(file)?.use { card -> card.saves().map { it.folder } }.orEmpty()

    /** A PCSX2 folder card: one directory per save, plus the core's own bookkeeping files. */
    private class FolderCard(private val dir: File) : Card {
        override fun saves(): List<Ps2Save> =
            (dir.listFiles() ?: emptyArray()).filter { it.isDirectory && !it.name.startsWith("_pcsx2") }.map { save ->
                val files = (save.listFiles() ?: emptyArray()).filter { it.isFile && !it.name.startsWith("_pcsx2") }
                Ps2Save(
                    folder = save.name,
                    modifiedMillis = files.maxOfOrNull { it.lastModified() } ?: save.lastModified(),
                    files = files.associate { f -> f.name to { runCatching { f.readBytes() }.getOrNull() } },
                    sizeBytes = files.sumOf { it.length() },
                )
            }

        override fun close() = Unit
    }

    private class ImageCard(
        val raf: RandomAccessFile,
        private val stride: Int,
        private val pagesPerCluster: Int,
        private val clustersPerCard: Int,
        private val allocOffset: Int,
        private val rootCluster: Int,
        private val ifcList: IntArray,
        private val allocEnd: Int,
    ) : Card {
        private val clusterSize = PAGE * pagesPerCluster
        private val perCluster = clusterSize / 4
        private val pages = raf.length() / stride

        // The FAT's own clusters are read over and over while following chains; keep them.
        private val fatCache = HashMap<Int, ByteArray>()

        fun cluster(abs: Int): ByteArray? {
            if (abs < 0 || abs >= clustersPerCard) return null
            val out = ByteArray(clusterSize)
            for (i in 0 until pagesPerCluster) {
                val page = abs.toLong() * pagesPerCluster + i
                if (page >= pages) return null
                raf.seek(page * stride)
                raf.readFully(out, i * PAGE, PAGE)
            }
            return out
        }

        private fun cachedCluster(abs: Int): ByteArray? =
            fatCache[abs] ?: cluster(abs)?.also { if (fatCache.size < 4096) fatCache[abs] = it }

        /** The FAT entry for cluster [rel] (relative to the allocatable area), through the double
         *  indirection the format uses: ifc_list -> indirect FAT cluster -> FAT cluster. */
        fun fat(rel: Int): Int? {
            if (rel < 0) return null
            val fatIndex = rel / perCluster
            val indirect = ifcList.getOrNull(fatIndex / perCluster) ?: return null
            val fatCluster = cachedCluster(indirect)?.let { u32(it, (fatIndex % perCluster) * 4) } ?: return null
            return cachedCluster(fatCluster)?.let { u32(it, (rel % perCluster) * 4) }
        }

        /** [length] bytes of the chain that starts at [rel]. Bounded, so a looping FAT ends. */
        fun read(rel: Int, length: Int): ByteArray? {
            if (length < 0 || length.toLong() > clustersPerCard.toLong() * clusterSize) return null
            val out = ByteArray(length)
            var at = 0
            var c = rel
            var steps = 0
            while (at < length) {
                if (steps++ > clustersPerCard) return null
                val bytes = cluster(c + allocOffset) ?: return null
                val n = minOf(clusterSize, length - at)
                System.arraycopy(bytes, 0, out, at, n)
                at += n
                if (at >= length) break
                val e = fat(c) ?: return null
                // Bit 31 marks an allocated cluster; 0xFFFFFFFF ends the chain.
                if (e == -1 || e and Int.MIN_VALUE == 0) return null
                c = e and 0x7FFFFFFF
            }
            return out
        }

        private class Entry(val mode: Int, val length: Int, val cluster: Int, val name: String, val modified: Long)

        /** Free and total space of the card's data area, counted from the FAT as the PS2 does. */
        fun space(): Space? {
            if (allocEnd !in 1..clustersPerCard) return null
            var free = 0L
            for (rel in 0 until allocEnd) {
                val e = fat(rel) ?: return null
                if (e and Int.MIN_VALUE == 0) free++
            }
            return Space(free * clusterSize, allocEnd.toLong() * clusterSize)
        }

        // ---- Writing (only used to delete a save; see [deleteSave]) ----

        /** Writes one cluster back, page by page, with fresh ECC when the image carries it. */
        private fun writeCluster(abs: Int, data: ByteArray) {
            require(abs in 0 until clustersPerCard && data.size == clusterSize)
            for (i in 0 until pagesPerCluster) {
                val page = abs.toLong() * pagesPerCluster + i
                raf.seek(page * stride)
                raf.write(data, i * PAGE, PAGE)
                if (stride > PAGE) {
                    val spare = ByteArray(stride - PAGE)
                    for (chunk in 0 until PAGE / 128) Ecc.calculate(data, i * PAGE + chunk * 128).copyInto(spare, chunk * 3)
                    raf.write(spare)
                }
            }
            fatCache.remove(abs)
        }

        /** Sets the FAT entry of cluster [rel] (same indirection as [fat]). */
        private fun setFat(rel: Int, value: Int) {
            val fatIndex = rel / perCluster
            val indirect = ifcList.getOrNull(fatIndex / perCluster) ?: error("fat")
            val fatCluster = cluster(indirect)?.let { u32(it, (fatIndex % perCluster) * 4) } ?: error("fat")
            val bytes = cluster(fatCluster) ?: error("fat")
            put32(bytes, (rel % perCluster) * 4, value)
            writeCluster(fatCluster, bytes)
        }

        /** Frees the chain that starts at [rel]: clears the "allocated" bit of each link, as the
         *  PS2 does (the data stays where it was until something new is written over it). */
        private fun freeChain(rel: Int) {
            var c = rel
            var steps = 0
            while (c != -1 && steps++ <= clustersPerCard) {
                val e = fat(c) ?: return
                if (e and Int.MIN_VALUE == 0) return // already free: stop rather than guess
                val next = e and 0x7FFFFFFF
                setFat(c, next)
                if (e == -1 || next == 0x7FFFFFFF) return
                c = next
            }
        }

        /** The absolute cluster and byte offset of entry [index] of the directory at [rel]. */
        private fun entryAt(rel: Int, index: Int): Pair<Int, Int>? {
            val perEntryCluster = clusterSize / ENTRY
            var c = rel
            repeat(index / perEntryCluster) {
                val e = fat(c) ?: return null
                if (e == -1 || e and Int.MIN_VALUE == 0) return null
                c = e and 0x7FFFFFFF
            }
            return (c + allocOffset) to (index % perEntryCluster) * ENTRY
        }

        /** Marks entry [index] of directory [rel] as gone (clears its "exists" flag). */
        private fun unlink(rel: Int, index: Int) {
            val (abs, off) = entryAt(rel, index) ?: error("entry")
            val bytes = cluster(abs) ?: error("entry")
            val mode = u16(bytes, off) and MODE_EXISTS.inv()
            bytes[off] = (mode and 0xFF).toByte(); bytes[off + 1] = ((mode shr 8) and 0xFF).toByte()
            writeCluster(abs, bytes)
        }

        /** Deletes the save folder [folder]: each of its files, then the folder itself. */
        fun delete(folder: String): Boolean {
            val rootCount = entries(rootCluster, 1).firstOrNull()?.length ?: return false
            val root = entries(rootCluster, rootCount)
            val index = root.indices.drop(2).firstOrNull { i ->
                val e = root[i]
                e.mode and MODE_EXISTS != 0 && e.mode and MODE_DIR != 0 && e.name == folder
            } ?: return false
            val dir = root[index]
            val inside = entries(dir.cluster, dir.length)
            for (i in inside.indices.drop(2)) {
                val f = inside[i]
                if (f.mode and MODE_EXISTS == 0) continue
                if (f.mode and MODE_DIR != 0) return false // nested folders: not a normal save, leave it
                unlink(dir.cluster, i)
                if (f.length > 0) freeChain(f.cluster)
            }
            unlink(rootCluster, index)
            freeChain(dir.cluster)
            raf.fd.sync()
            return true
        }

        private fun entries(rel: Int, count: Int): List<Entry> {
            if (count <= 0 || count > 4096) return emptyList()
            val raw = read(rel, count * ENTRY) ?: return emptyList()
            return (0 until count).map { i ->
                val o = i * ENTRY
                var end = o + 0x40
                while (end < o + 0x60 && raw[end].toInt() != 0) end++
                Entry(
                    mode = u16(raw, o),
                    length = u32(raw, o + 4),
                    cluster = u32(raw, o + 0x10),
                    name = String(raw, o + 0x40, end - (o + 0x40), Charsets.US_ASCII),
                    modified = timestamp(raw, o + 0x18),
                )
            }
        }

        override fun saves(): List<Ps2Save> = runCatching {
            // The root's own "." entry holds how many entries the root has.
            val rootCount = entries(rootCluster, 1).firstOrNull()?.length ?: return emptyList()
            entries(rootCluster, rootCount).drop(2)
                .filter { it.mode and MODE_EXISTS != 0 && it.mode and MODE_DIR != 0 }
                .map { dir ->
                    val files = entries(dir.cluster, dir.length).drop(2)
                        .filter { it.mode and MODE_EXISTS != 0 && it.mode and MODE_FILE != 0 }
                    Ps2Save(
                        folder = dir.name,
                        modifiedMillis = dir.modified,
                        files = files.associate { f -> f.name to { runCatching { read(f.cluster, f.length) }.getOrNull() } },
                        sizeBytes = files.sumOf { it.length.toLong() and 0xFFFFFFFFL },
                    )
                }
        }.getOrDefault(emptyList())

        override fun close() = raf.close()

        companion object {
            fun open(file: File, mode: String = "r"): ImageCard? {
                val raf = RandomAccessFile(file, mode)
                val ok = runCatching {
                    val size = raf.length()
                    // 528-byte pages carry ECC after each 512 bytes of data; an image without it is
                    // a plain multiple of 512. Decided by size, as PCSX2 does.
                    val stride = when {
                        size % 528 == 0L && size / 528 >= 1024 -> 528
                        size % PAGE == 0L && size >= PAGE -> PAGE
                        else -> return@runCatching null
                    }
                    val sb = ByteArray(PAGE)
                    raf.seek(0)
                    raf.readFully(sb)
                    if (String(sb, 0, MAGIC.length, Charsets.US_ASCII) != MAGIC || u16(sb, 0x28) != PAGE) return@runCatching null
                    val ppc = u16(sb, 0x2A)
                    val clusters = u32(sb, 0x30)
                    if (ppc !in 1..16 || clusters !in 1..(1 shl 22)) return@runCatching null
                    ImageCard(
                        raf = raf,
                        stride = stride,
                        pagesPerCluster = ppc,
                        clustersPerCard = clusters,
                        allocOffset = u32(sb, 0x34),
                        rootCluster = u32(sb, 0x3C),
                        ifcList = IntArray(32) { u32(sb, 0x50 + it * 4) },
                        allocEnd = u32(sb, 0x38),
                    )
                }.getOrNull()
                if (ok == null) raf.close()
                return ok
            }
        }
    }

    /** Free and total bytes on a card image (a folder card has no fixed size: null). */
    class Space(val freeBytes: Long, val totalBytes: Long)

    fun space(file: File): Space? =
        if (!file.isFile) null else runCatching { ImageCard.open(file)?.let { c -> c.raf.use { c.space() } } }.getOrNull()

    /**
     * Deletes one save folder from a card. A folder card loses the folder; a card image gets the
     * save's entries and clusters freed, exactly as the PS2 itself deletes, with the ECC of every
     * page it touches written anew. Then the card is read again to check that the save is gone and
     * that every other save is still there; if not, false (the caller restores its backup).
     */
    fun deleteSave(file: File, folder: String): Boolean = runCatching {
        if (folder.isBlank() || folder.contains('/') || folder.contains('\\') || folder == "." || folder == "..") return false
        val before = saveNames(file)
        if (folder !in before) return false
        val ok = if (file.isDirectory) {
            val target = File(file, folder)
            target.canonicalPath.startsWith(file.canonicalPath + File.separator) && target.deleteRecursively()
        } else {
            ImageCard.open(file, "rw")?.let { card -> card.raf.use { card.delete(folder) } } ?: false
        }
        ok && saveNames(file).toSet() == before.toSet() - folder
    }.getOrDefault(false)

    private fun put32(b: ByteArray, o: Int, v: Int) {
        b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte(); b[o + 2] = (v shr 16).toByte(); b[o + 3] = (v shr 24).toByte()
    }

    /** The PS2 card's Hamming code: 3 bytes for each 128 bytes of a page (as the console writes it). */
    internal object Ecc {
        private val parity = IntArray(256) { Integer.bitCount(it) and 1 }
        private val columnMasks = IntArray(256) { b ->
            intArrayOf(0x55, 0x33, 0x0F, 0x00, 0xAA, 0xCC, 0xF0).foldIndexed(0) { i, m, cpm -> m or (parity[b and cpm] shl i) }
        }

        fun calculate(data: ByteArray, offset: Int): ByteArray {
            var column = 0x77
            var line0 = 0x7F
            var line1 = 0x7F
            for (i in 0 until 128) {
                val b = data[offset + i].toInt() and 0xFF
                column = column xor columnMasks[b]
                if (parity[b] != 0) { line0 = line0 xor i.inv(); line1 = line1 xor i }
            }
            return byteArrayOf(column.toByte(), (line0 and 0x7F).toByte(), line1.toByte())
        }
    }

    internal fun u16(b: ByteArray, o: Int): Int = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)

    internal fun u32(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or
            ((b[o + 2].toInt() and 0xFF) shl 16) or ((b[o + 3].toInt() and 0xFF) shl 24)

    /** A card timestamp: unused, sec, min, hour, day, month, then a 16-bit year, in Japan time. */
    private fun timestamp(b: ByteArray, o: Int): Long = runCatching {
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Tokyo")).apply {
            clear()
            set(u16(b, o + 6), (b[o + 5].toInt() and 0xFF) - 1, b[o + 4].toInt() and 0xFF,
                b[o + 3].toInt() and 0xFF, b[o + 2].toInt() and 0xFF, b[o + 1].toInt() and 0xFF)
        }.timeInMillis
    }.getOrDefault(0L)
}
