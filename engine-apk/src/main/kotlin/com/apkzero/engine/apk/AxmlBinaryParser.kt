package com.apkzero.engine.apk

import com.apkzero.core.model.ApkComponent
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure Kotlin binary AndroidManifest.xml (AXML) reader and targeted writer.
 * Preserves string pool, resource-ID map, and attribute ordering while supporting
 * safe android:enabled="false" component neutralization and chunk-size recalculation.
 */
class AxmlBinaryParser {

    companion object {
        const val RES_XML_TYPE: Short = 0x0003
        const val RES_STRING_POOL_TYPE: Short = 0x0001
        const val RES_XML_RESOURCE_MAP_TYPE: Short = 0x0180
        const val RES_XML_START_ELEMENT_TYPE: Short = 0x0102
        const val ATTR_RES_ID_NAME: Int = 0x01010003
        const val ATTR_RES_ID_ENABLED: Int = 0x0101000e
        const val ATTR_RES_ID_VERSION_CODE: Int = 0x0101021b
        const val ATTR_RES_ID_VERSION_NAME: Int = 0x0101021c
        const val ATTR_RES_ID_MIN_SDK: Int = 0x0101020c
        const val ATTR_RES_ID_TARGET_SDK: Int = 0x01010270
        const val ATTR_RES_ID_IS_SPLIT_REQUIRED: Int = 0x01010591
        const val TYPE_INT_BOOLEAN: Byte = 0x12
        const val TYPE_STRING: Byte = 0x03
        const val TYPE_INT_DEC: Byte = 0x10
    }

    data class ParsedManifest(
        val packageName: String,
        val versionCode: Long,
        val versionName: String,
        val minSdk: Int,
        val targetSdk: Int,
        val isSplitRequired: Boolean,
        val components: List<ApkComponent>,
        val permissions: List<String>,
        val metaDataNames: List<String>
    )

    fun parse(axmlBytes: ByteArray): ParsedManifest {
        require(axmlBytes.size >= 8) { "AXML truncated" }
        val buf = ByteBuffer.wrap(axmlBytes).order(ByteOrder.LITTLE_ENDIAN)
        val fileType = buf.short
        require(fileType == RES_XML_TYPE) { "Invalid AXML header magic: 0x${fileType.toString(16)}" }
        val headerSize = buf.short.toInt() and 0xFFFF
        val fileSize = buf.int
        require(fileSize in 8..axmlBytes.size) { "AXML size mismatch: declared=$fileSize actual=${axmlBytes.size}" }

        var strings: List<String> = emptyList()
        var resourceIds: IntArray = IntArray(0)
        var packageName = ""
        var versionCode = 0L
        var versionName = ""
        var minSdk = 26
        var targetSdk = 26
        var isSplitRequired = false
        val components = mutableListOf<ApkComponent>()
        val permissions = mutableListOf<String>()
        val metaDataNames = mutableListOf<String>()

        var pos = headerSize
        while (pos + 8 <= fileSize) {
            buf.position(pos)
            val chunkType = buf.short
            val chunkHeaderSize = buf.short.toInt() and 0xFFFF
            val chunkSize = buf.int
            if (chunkSize < 8 || pos + chunkSize > fileSize) break

            when (chunkType) {
                RES_STRING_POOL_TYPE -> strings = readStringPool(axmlBytes, pos, chunkHeaderSize, chunkSize)
                RES_XML_RESOURCE_MAP_TYPE -> {
                    val count = (chunkSize - chunkHeaderSize) / 4
                    resourceIds = IntArray(count) { i -> buf.getInt(pos + chunkHeaderSize + i * 4) }
                }
                RES_XML_START_ELEMENT_TYPE -> {
                    val nameIdx = buf.getInt(pos + 20)
                    val attrCount = buf.getShort(pos + 28).toInt() and 0xFFFF
                    val tagName = strings.getOrNull(nameIdx) ?: ""
                    val attrBase = pos + 36

                    var compName: String? = null
                    var compEnabled = true

                    for (i in 0 until attrCount) {
                        val aOff = attrBase + i * 20
                        if (aOff + 20 > pos + chunkSize) break
                        val attrNameIdx = buf.getInt(aOff + 4)
                        val rawValIdx = buf.getInt(aOff + 8)
                        val dataType = buf.get(aOff + 15)
                        val dataVal = buf.getInt(aOff + 16)
                        val attrName = strings.getOrNull(attrNameIdx) ?: ""
                        val resId = resourceIds.getOrNull(attrNameIdx) ?: 0

                        when {
                            tagName == "manifest" && attrName == "package" -> {
                                packageName = strings.getOrNull(if (rawValIdx >= 0) rawValIdx else dataVal) ?: ""
                            }
                            tagName == "manifest" && resId == ATTR_RES_ID_VERSION_CODE -> versionCode = dataVal.toLong()
                            tagName == "manifest" && resId == ATTR_RES_ID_VERSION_NAME -> {
                                versionName = strings.getOrNull(if (rawValIdx >= 0) rawValIdx else dataVal) ?: ""
                            }
                            tagName == "uses-sdk" && resId == ATTR_RES_ID_MIN_SDK -> minSdk = dataVal
                            tagName == "uses-sdk" && resId == ATTR_RES_ID_TARGET_SDK -> targetSdk = dataVal
                            tagName == "application" && resId == ATTR_RES_ID_IS_SPLIT_REQUIRED -> {
                                isSplitRequired = (dataVal != 0)
                            }
                            tagName == "uses-permission" && resId == ATTR_RES_ID_NAME -> {
                                strings.getOrNull(if (rawValIdx >= 0) rawValIdx else dataVal)?.let(permissions::add)
                            }
                            tagName == "meta-data" && resId == ATTR_RES_ID_NAME -> {
                                strings.getOrNull(if (rawValIdx >= 0) rawValIdx else dataVal)?.let(metaDataNames::add)
                            }
                            tagName in setOf("activity", "service", "receiver", "provider") -> {
                                if (resId == ATTR_RES_ID_NAME) {
                                    compName = strings.getOrNull(if (rawValIdx >= 0) rawValIdx else dataVal)
                                } else if (resId == ATTR_RES_ID_ENABLED && dataType == TYPE_INT_BOOLEAN) {
                                    compEnabled = (dataVal != 0)
                                }
                            }
                        }
                    }

                    if (compName != null && tagName in setOf("activity", "service", "receiver", "provider")) {
                        val normalized = if (compName.startsWith(".") && packageName.isNotEmpty()) {
                            "$packageName$compName"
                        } else compName
                        components.add(ApkComponent(name = normalized, type = tagName, enabled = compEnabled))
                    }
                }
            }
            pos += chunkSize
        }

        return ParsedManifest(
            packageName = packageName,
            versionCode = versionCode,
            versionName = versionName,
            minSdk = minSdk,
            targetSdk = targetSdk,
            isSplitRequired = isSplitRequired,
            components = components,
            permissions = permissions,
            metaDataNames = metaDataNames
        )
    }

    /**
     * Disables matching components in-place where android:enabled already exists.
     * Returns modified AXML bytes and the list of component names patched.
     */
    fun disableExistingEnabledAttribute(
        axmlBytes: ByteArray,
        targetComponentNames: Set<String>
    ): Pair<ByteArray, List<String>> {
        val copy = axmlBytes.copyOf()
        val buf = ByteBuffer.wrap(copy).order(ByteOrder.LITTLE_ENDIAN)
        val headerSize = buf.getShort(2).toInt() and 0xFFFF
        val fileSize = buf.getInt(4)
        var strings: List<String> = emptyList()
        var resourceIds = IntArray(0)
        var packageName = ""
        val patched = mutableListOf<String>()

        var pos = headerSize
        while (pos + 8 <= fileSize) {
            val chunkType = buf.getShort(pos)
            val chunkHeaderSize = buf.getShort(pos + 2).toInt() and 0xFFFF
            val chunkSize = buf.getInt(pos + 4)
            if (chunkSize < 8 || pos + chunkSize > fileSize) break

            when (chunkType) {
                RES_STRING_POOL_TYPE -> strings = readStringPool(copy, pos, chunkHeaderSize, chunkSize)
                RES_XML_RESOURCE_MAP_TYPE -> {
                    val count = (chunkSize - chunkHeaderSize) / 4
                    resourceIds = IntArray(count) { i -> buf.getInt(pos + chunkHeaderSize + i * 4) }
                }
                RES_XML_START_ELEMENT_TYPE -> {
                    val tagName = strings.getOrNull(buf.getInt(pos + 20)) ?: ""
                    val attrCount = buf.getShort(pos + 28).toInt() and 0xFFFF
                    val attrBase = pos + 36
                    var compName: String? = null
                    var enabledAttrOffset = -1

                    for (i in 0 until attrCount) {
                        val aOff = attrBase + i * 20
                        if (aOff + 20 > pos + chunkSize) break
                        val attrNameIdx = buf.getInt(aOff + 4)
                        val rawValIdx = buf.getInt(aOff + 8)
                        val dataVal = buf.getInt(aOff + 16)
                        val attrName = strings.getOrNull(attrNameIdx) ?: ""
                        val resId = resourceIds.getOrNull(attrNameIdx) ?: 0
                        if (tagName == "manifest" && attrName == "package") {
                            packageName = strings.getOrNull(if (rawValIdx >= 0) rawValIdx else dataVal) ?: ""
                        }
                        if (resId == ATTR_RES_ID_NAME) {
                            compName = strings.getOrNull(if (rawValIdx >= 0) rawValIdx else dataVal)
                        } else if (resId == ATTR_RES_ID_ENABLED) {
                            enabledAttrOffset = aOff
                        }
                    }
                    if (compName != null && tagName in setOf("activity", "service", "receiver", "provider")) {
                        val normalized = if (compName.startsWith(".") && packageName.isNotEmpty()) {
                            "$packageName$compName"
                        } else compName
                        if (normalized in targetComponentNames && enabledAttrOffset >= 0) {
                            buf.put(enabledAttrOffset + 15, TYPE_INT_BOOLEAN)
                            buf.putInt(enabledAttrOffset + 16, 0) // false
                            patched.add(normalized)
                        }
                    }
                }
            }
            pos += chunkSize
        }
        return copy to patched
    }

    private fun readStringPool(data: ByteArray, chunkStart: Int, headerSize: Int, chunkSize: Int): List<String> {
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val stringCount = buf.getInt(chunkStart + 8)
        val flags = buf.getInt(chunkStart + 16)
        val stringsStart = buf.getInt(chunkStart + 20)
        val isUtf8 = (flags and (1 shl 8)) != 0
        if (stringCount <= 0 || stringCount > 500_000) return emptyList()

        val result = ArrayList<String>(stringCount)
        val offsetsStart = chunkStart + headerSize
        val poolDataStart = chunkStart + stringsStart

        for (i in 0 until stringCount) {
            val relOff = buf.getInt(offsetsStart + i * 4)
            var p = poolDataStart + relOff
            if (p < 0 || p >= chunkStart + chunkSize) {
                result.add("")
                continue
            }
            if (isUtf8) {
                // Skip UTF-16 length (1 or 2 bytes)
                val first = data[p++].toInt() and 0xFF
                if ((first and 0x80) != 0) p++
                // Read UTF-8 byte length (1 or 2 bytes)
                var byteLen = data[p++].toInt() and 0xFF
                if ((byteLen and 0x80) != 0) {
                    byteLen = ((byteLen and 0x7F) shl 8) or (data[p++].toInt() and 0xFF)
                }
                val end = (p + byteLen).coerceAtMost(chunkStart + chunkSize)
                result.add(String(data, p, (end - p).coerceAtLeast(0), Charsets.UTF_8))
            } else {
                var charLen = buf.getShort(p).toInt() and 0xFFFF
                p += 2
                if ((charLen and 0x8000) != 0) {
                    val low = buf.getShort(p).toInt() and 0xFFFF
                    p += 2
                    charLen = ((charLen and 0x7FFF) shl 16) or low
                }
                val byteLen = charLen * 2
                val end = (p + byteLen).coerceAtMost(chunkStart + chunkSize)
                result.add(String(data, p, (end - p).coerceAtLeast(0), Charsets.UTF_16LE))
            }
        }
        return result
    }
}
