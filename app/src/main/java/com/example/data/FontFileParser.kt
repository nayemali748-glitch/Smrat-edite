package com.example.data

import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets

data class ParsedFontMetadata(
    val familyName: String,
    val subfamilyName: String,
    val fullName: String,
    val postScriptName: String,
    val supportsBengaliHint: Boolean,
    val isMonospaceHint: Boolean
)

/**
 * Lightweight binary OpenType/TrueType table parser that reads real metadata
 * from the `name` and `post` tables of uploaded `.ttf` and `.otf` font files.
 */
object FontFileParser {
    fun parse(file: File): ParsedFontMetadata {
        val fallbackName = file.nameWithoutExtension
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { "Custom Font" }

        return try {
            RandomAccessFile(file, "r").use { raf ->
                if (raf.length() < 12) {
                    return ParsedFontMetadata(
                        familyName = fallbackName,
                        subfamilyName = "Regular",
                        fullName = fallbackName,
                        postScriptName = fallbackName.replace(" ", ""),
                        supportsBengaliHint = looksLikeBengali(fallbackName),
                        isMonospaceHint = looksLikeMono(fallbackName)
                    )
                }

                raf.seek(0)
                val sfntVersion = raf.readInt()
                val isValidSfnt = sfntVersion == 0x00010000 ||
                    sfntVersion == 0x4F54544F || // 'OTTO'
                    sfntVersion == 0x74727565    // 'true'
                if (!isValidSfnt) {
                    return ParsedFontMetadata(
                        familyName = fallbackName,
                        subfamilyName = "Regular",
                        fullName = fallbackName,
                        postScriptName = fallbackName.replace(" ", ""),
                        supportsBengaliHint = looksLikeBengali(fallbackName),
                        isMonospaceHint = looksLikeMono(fallbackName)
                    )
                }

                val numTables = raf.readUnsignedShort()
                raf.skipBytes(6) // searchRange, entrySelector, rangeShift

                var nameOffset = -1L
                var nameLength = 0
                var postOffset = -1L
                var cmapOffset = -1L
                var cmapLength = 0

                for (i in 0 until numTables) {
                    val tagBytes = ByteArray(4)
                    raf.readFully(tagBytes)
                    val tag = String(tagBytes, StandardCharsets.US_ASCII)
                    raf.readInt() // checkSum
                    val offset = raf.readInt().toLong() and 0xFFFFFFFFL
                    val length = raf.readInt()
                    when (tag) {
                        "name" -> {
                            nameOffset = offset
                            nameLength = length
                        }
                        "post" -> postOffset = offset
                        "cmap" -> {
                            cmapOffset = offset
                            cmapLength = length
                        }
                    }
                }

                val names = if (nameOffset >= 0 && nameLength > 6) {
                    parseNameTable(raf, nameOffset, nameLength)
                } else emptyMap()

                val isFixedPitch = if (postOffset >= 0 && postOffset + 16 <= raf.length()) {
                    raf.seek(postOffset + 12)
                    raf.readInt() != 0
                } else false

                val family = names[16] ?: names[1] ?: fallbackName
                val subfamily = names[17] ?: names[2] ?: "Regular"
                val full = names[4] ?: "$family $subfamily".trim()
                val ps = names[6] ?: family.replace(" ", "")

                val bengaliByName = looksLikeBengali("$family $full $fallbackName")
                val bengaliByCmap = if (!bengaliByName && cmapOffset >= 0 && cmapLength > 4) {
                    hasBengaliCodepointInCmap(raf, cmapOffset)
                } else false

                ParsedFontMetadata(
                    familyName = family,
                    subfamilyName = subfamily,
                    fullName = full,
                    postScriptName = ps,
                    supportsBengaliHint = bengaliByName || bengaliByCmap,
                    isMonospaceHint = isFixedPitch || looksLikeMono("$family $full")
                )
            }
        } catch (_: Exception) {
            ParsedFontMetadata(
                familyName = fallbackName,
                subfamilyName = "Regular",
                fullName = fallbackName,
                postScriptName = fallbackName.replace(" ", ""),
                supportsBengaliHint = looksLikeBengali(fallbackName),
                isMonospaceHint = looksLikeMono(fallbackName)
            )
        }
    }

    private fun parseNameTable(
        raf: RandomAccessFile,
        offset: Long,
        @Suppress("UNUSED_PARAMETER") length: Int
    ): Map<Int, String> {
        val result = mutableMapOf<Int, String>()
        if (offset + 6 > raf.length()) return result
        raf.seek(offset)
        raf.readUnsignedShort() // format
        val count = raf.readUnsignedShort().coerceAtMost(512)
        val stringOffset = raf.readUnsignedShort().toLong()
        val storageStart = offset + stringOffset

        for (i in 0 until count) {
            if (raf.filePointer + 12 > raf.length()) break
            val platformId = raf.readUnsignedShort()
            val encodingId = raf.readUnsignedShort()
            val languageId = raf.readUnsignedShort()
            val nameId = raf.readUnsignedShort()
            val strLen = raf.readUnsignedShort()
            val strOff = raf.readUnsignedShort()
            val savedPos = raf.filePointer

            if (nameId in setOf(1, 2, 4, 6, 16, 17) && strLen in 1..256) {
                val absPos = storageStart + strOff
                if (absPos + strLen <= raf.length()) {
                    val isPreferable = (platformId == 3 && (encodingId == 1 || encodingId == 10) && languageId == 0x0409) ||
                        (platformId == 0) ||
                        (platformId == 1 && encodingId == 0 && !result.containsKey(nameId))
                    if (isPreferable || !result.containsKey(nameId)) {
                        raf.seek(absPos)
                        val bytes = ByteArray(strLen)
                        raf.readFully(bytes)
                        val decoded = when (platformId) {
                            3, 0 -> String(bytes, StandardCharsets.UTF_16BE)
                            else -> String(bytes, StandardCharsets.ISO_8859_1)
                        }.trim().trim('\u0000')
                        if (decoded.isNotBlank()) {
                            result[nameId] = decoded
                        }
                    }
                }
            }
            raf.seek(savedPos)
        }
        return result
    }

    private fun hasBengaliCodepointInCmap(raf: RandomAccessFile, cmapOffset: Long): Boolean {
        return try {
            raf.seek(cmapOffset)
            raf.readUnsignedShort() // version
            val numTables = raf.readUnsignedShort().coerceAtMost(32)
            var format4Offset = -1L
            for (i in 0 until numTables) {
                val platformId = raf.readUnsignedShort()
                val encodingId = raf.readUnsignedShort()
                val subOffset = raf.readInt().toLong() and 0xFFFFFFFFL
                if ((platformId == 3 && encodingId == 1) || platformId == 0) {
                    format4Offset = cmapOffset + subOffset
                    break
                }
            }
            if (format4Offset < 0 || format4Offset + 16 > raf.length()) return false
            raf.seek(format4Offset)
            val format = raf.readUnsignedShort()
            if (format != 4) return false
            raf.readUnsignedShort() // length
            raf.readUnsignedShort() // language
            val segCountX2 = raf.readUnsignedShort()
            val segCount = segCountX2 / 2
            raf.skipBytes(6)
            val endCodes = IntArray(segCount)
            for (i in 0 until segCount) endCodes[i] = raf.readUnsignedShort()
            raf.readUnsignedShort() // reservedPad
            val startCodes = IntArray(segCount)
            for (i in 0 until segCount) startCodes[i] = raf.readUnsignedShort()
            // Check Bengali Unicode block U+0985 (অ) to U+09B9 (হ)
            for (i in 0 until segCount) {
                if (startCodes[i] <= 0x0995 && endCodes[i] >= 0x0995) return true // ক
                if (startCodes[i] <= 0x0985 && endCodes[i] >= 0x0985) return true // অ
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun looksLikeBengali(name: String): Boolean {
        val lower = name.lowercase()
        return listOf(
            "bengali", "bangla", "solaiman", "kalpurush", "nikosh",
            "mukti", "sutonny", "shonar", "vrinda", "hind siliguri",
            "baloo da", "anek bangla", "tiro bangla", "mina", "adorsho"
        ).any { it in lower }
    }

    private fun looksLikeMono(name: String): Boolean {
        val lower = name.lowercase()
        return listOf("mono", "courier", "consolas", "fixed", "typewriter", "code").any { it in lower }
    }
}
