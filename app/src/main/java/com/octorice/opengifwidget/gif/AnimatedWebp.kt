package com.octorice.opengifwidget.gif

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream

/**
 * Joins saved WebP frames into ONE animated WebP file, for home screens that play animated pictures
 * by themselves (HyperOS 4, see widget/XiaomiHome).
 *
 * Nothing is decoded or compressed again: a WebP file is a few labelled blocks ("chunks"), and an
 * animated one simply holds each frame's blocks inside a frame block (ANMF) that also says how long
 * the frame stays on screen. So this only copies bytes around: fast, and the pictures stay exactly
 * the same. Format: https://developers.google.com/speed/webp/docs/riff_container
 */
object AnimatedWebp {

    /** One frame's picture blocks (its transparency "ALPH", if any, then the image "VP8 "/"VP8L") and size. */
    private class Frame(val width: Int, val height: Int, val hasAlpha: Boolean, val chunks: ByteArray)

    /**
     * Writes [frames] (shown in this order, each for [durationsMs]) to [target] as an animation that loops
     * forever. Written to a temporary file first, so a launcher reading [target] never sees half a file.
     * Throws IOException if a frame isn't a WebP this understands.
     */
    fun write(frames: List<File>, durationsMs: List<Int>, target: File) {
        require(frames.isNotEmpty() && frames.size == durationsMs.size)
        val parsed = frames.map { parse(it.readBytes()) }
        val width = parsed.maxOf { it.width }
        val height = parsed.maxOf { it.height }
        val alpha = parsed.any { it.hasAlpha }

        val body = ByteArrayOutputStream()
        body.write("WEBP".toByteArray())
        // VP8X: "this file has extras": animation (bit 1), transparency (bit 4), and the canvas size.
        body.writeChunk("VP8X", ByteArray(10).also {
            it[0] = (0x02 or (if (alpha) 0x10 else 0)).toByte()
            it.put24(4, width - 1)
            it.put24(7, height - 1)
        })
        // ANIM: transparent background, loop count 0 = forever.
        body.writeChunk("ANIM", ByteArray(6))
        for ((frame, duration) in parsed.zip(durationsMs)) {
            val header = ByteArray(16)
            // x and y offsets stay 0: every frame covers the whole picture, from the top left.
            header.put24(6, frame.width - 1)
            header.put24(9, frame.height - 1)
            header.put24(12, duration.coerceIn(1, 0xFFFFFF))
            // "Don't blend" (bit 1): each frame replaces the one before, transparent parts included,
            // instead of being drawn over it (shaped pictures would pile up at their see-through edges).
            header[15] = 0x02
            body.writeChunk("ANMF", header + frame.chunks)
        }

        val temp = File(target.parentFile, target.name + ".part")
        temp.outputStream().buffered().use { out ->
            out.write("RIFF".toByteArray())
            out.writeLe32(body.size())
            body.writeTo(out)
        }
        if (!temp.renameTo(target)) {
            temp.delete()
            throw IOException("Couldn't save the animation")
        }
    }

    /** Reads the picture blocks out of one still WebP file. */
    private fun parse(bytes: ByteArray): Frame {
        if (bytes.size < 20 || bytes.ascii(0) != "RIFF" || bytes.ascii(8) != "WEBP") throw IOException("Not a WebP frame")
        var width = 0
        var height = 0
        var alpha = false
        val picture = ByteArrayOutputStream()
        var offset = 12
        while (offset + 8 <= bytes.size) {
            val name = bytes.ascii(offset)
            val size = bytes.le32(offset + 4)
            val dataStart = offset + 8
            if (size < 0 || dataStart + size > bytes.size) throw IOException("Broken WebP frame")
            val padded = size + (size and 1)
            when (name) {
                // The canvas size, when the file has extras (lossy pictures with transparency do).
                "VP8X" -> {
                    width = bytes.le24(dataStart + 4) + 1
                    height = bytes.le24(dataStart + 7) + 1
                }
                "ALPH" -> {
                    alpha = true
                    picture.write(bytes, offset, minOf(8 + padded, bytes.size - offset))
                }
                "VP8 " -> {
                    // Lossy picture: the size sits after a 3-byte tag and the 3-byte start code.
                    if (width == 0) {
                        width = bytes.le16(dataStart + 6) and 0x3FFF
                        height = bytes.le16(dataStart + 8) and 0x3FFF
                    }
                    picture.write(bytes, offset, minOf(8 + padded, bytes.size - offset))
                }
                "VP8L" -> {
                    // Lossless picture: after a 1-byte signature, 14 bits of width - 1, 14 of height - 1,
                    // then one bit saying whether it uses transparency.
                    val bits = bytes.le32(dataStart + 1)
                    if (width == 0) {
                        width = (bits and 0x3FFF) + 1
                        height = ((bits ushr 14) and 0x3FFF) + 1
                    }
                    if ((bits ushr 28) and 1 == 1) alpha = true
                    picture.write(bytes, offset, minOf(8 + padded, bytes.size - offset))
                }
                // Anything else (colour profile, EXIF, ...) isn't needed to show the picture.
            }
            offset = dataStart + padded
        }
        if (width <= 0 || height <= 0 || picture.size() == 0) throw IOException("WebP frame without a picture")
        return Frame(width, height, alpha, picture.toByteArray())
    }

    private fun ByteArrayOutputStream.writeChunk(name: String, data: ByteArray) {
        write(name.toByteArray())
        writeLe32(data.size)
        write(data)
        if (data.size % 2 == 1) write(0) // every block has an even length
    }

    private fun OutputStream.writeLe32(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 24) and 0xFF)
    }

    private fun ByteArray.put24(at: Int, value: Int) {
        this[at] = (value and 0xFF).toByte()
        this[at + 1] = ((value ushr 8) and 0xFF).toByte()
        this[at + 2] = ((value ushr 16) and 0xFF).toByte()
    }

    private fun ByteArray.ascii(at: Int) = String(this, at, 4, Charsets.US_ASCII)
    private fun ByteArray.u8(at: Int) = this[at].toInt() and 0xFF
    private fun ByteArray.le16(at: Int) = u8(at) or (u8(at + 1) shl 8)
    private fun ByteArray.le24(at: Int) = le16(at) or (u8(at + 2) shl 16)
    private fun ByteArray.le32(at: Int) = le24(at) or (u8(at + 3) shl 24)
}
