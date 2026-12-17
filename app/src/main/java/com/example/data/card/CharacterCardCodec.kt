package com.example.data.card

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.util.Base64
import com.example.data.local.AppJson
import com.example.data.local.CharacterEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.Inflater

class CharacterCardCodec(private val context: Context) {

    private val avatarDir: File
        get() = File(context.filesDir, "avatars").apply { mkdirs() }

    fun saveAvatarFromUri(uri: Uri): String? {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scaled = scaleBitmapIfNeeded(bitmap, 1024)
            val file = File(avatarDir, "${UUID.randomUUID()}.png")
            file.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            file.absolutePath
        }.getOrNull()
    }

    fun importCardFromUri(uri: Uri): Result<CharacterEntity> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not open selected file.")

        if (isPng(bytes)) {
            val chunks = readPngTextChunks(bytes)
            val rawBase64 = chunks["ccv3"] ?: chunks["chara"]
                ?: error("This PNG does not contain character card metadata (chara or ccv3 chunk).")
            val jsonText = decodeBase64Utf8(rawBase64)
            val savedAvatarPath = saveRawPngAvatar(bytes)
            parseCharacterJson(jsonText, savedAvatarPath)
        } else {
            val jsonText = bytes.toString(Charsets.UTF_8)
            parseCharacterJson(jsonText, null)
        }
    }

    fun exportCharacterJson(character: CharacterEntity): String {
        val obj = buildV2JsonObject(character, spec = "chara_card_v2", specVersion = "2.0")
        return AppJson.encodeToString(JsonObject.serializer(), obj)
    }

    fun exportCharacterPng(character: CharacterEntity): ByteArray {
        val basePng = loadOrCreateBasePng(character.avatarPath)
        val v2Json = AppJson.encodeToString(
            JsonObject.serializer(),
            buildV2JsonObject(character, spec = "chara_card_v2", specVersion = "2.0")
        )
        val v3Json = AppJson.encodeToString(
            JsonObject.serializer(),
            buildV2JsonObject(character, spec = "chara_card_v3", specVersion = "3.0")
        )
        val charaB64 = Base64.encodeToString(v2Json.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val ccv3B64 = Base64.encodeToString(v3Json.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return injectTextChunks(basePng, mapOf("chara" to charaB64, "ccv3" to ccv3B64))
    }

    private fun buildV2JsonObject(
        c: CharacterEntity,
        spec: String,
        specVersion: String
    ): JsonObject {
        val greetings = c.firstMessages.filter { it.isNotBlank() }
        val primaryFirst = greetings.firstOrNull() ?: c.firstMessages.firstOrNull().orEmpty()
        val alternates = if (greetings.size > 1) greetings.drop(1) else emptyList()
        return buildJsonObject {
            put("spec", spec)
            put("spec_version", specVersion)
            put("data", buildJsonObject {
                put("name", c.name)
                put("description", c.description)
                put("personality", c.personality)
                put("scenario", c.scenario)
                put("first_mes", primaryFirst)
                put("mes_example", c.exampleDialogue)
                put("creator_notes", c.creatorNotes)
                put("system_prompt", c.systemPromptOverride)
                put("post_history_instructions", c.postHistoryInstructions)
                put("alternate_greetings", buildJsonArray {
                    alternates.forEach { add(JsonPrimitive(it)) }
                })
                put("tags", buildJsonArray {
                    c.tags.forEach { add(JsonPrimitive(it)) }
                })
                put("creator", "LoomRP")
                put("character_version", "1.0")
                put("extensions", buildJsonObject {
                    put("loomrp_tagline", c.tagline)
                })
            })
        }
    }

    private fun parseCharacterJson(jsonText: String, avatarPath: String?): CharacterEntity {
        val root = AppJson.parseToJsonElement(jsonText).jsonObject
        val data = (root["data"] as? JsonObject) ?: root

        fun str(key: String, vararg fallbacks: String): String {
            for (k in listOf(key, *fallbacks)) {
                val el = data[k] ?: root[k]
                if (el is JsonPrimitive && el.isString) return el.content
            }
            return ""
        }

        val name = str("name").ifBlank { "Unnamed Character" }
        val description = str("description")
        val personality = str("personality")
        val scenario = str("scenario")
        val firstMes = str("first_mes", "firstMessage", "greeting")
        val mesExample = str("mes_example", "example_dialogue")
        val systemPrompt = str("system_prompt")
        val postHistory = str("post_history_instructions", "post_history")
        val creatorNotes = str("creator_notes")

        val altGreetings = (data["alternate_greetings"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        val allGreetings = buildList {
            if (firstMes.isNotBlank()) add(firstMes)
            addAll(altGreetings)
        }.ifEmpty { listOf("") }

        val tags = (data["tags"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content?.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        val extTagline = ((data["extensions"] as? JsonObject)?.get("loomrp_tagline") as? JsonPrimitive)
            ?.content
            .orEmpty()
        val autoTagline = extTagline.ifBlank {
            description.lineSequence().firstOrNull { it.isNotBlank() }?.take(90).orEmpty()
        }

        return CharacterEntity(
            name = name,
            tagline = autoTagline,
            avatarPath = avatarPath,
            description = description,
            personality = personality,
            scenario = scenario,
            exampleDialogue = mesExample,
            firstMessages = allGreetings,
            systemPromptOverride = systemPrompt,
            postHistoryInstructions = postHistory,
            creatorNotes = creatorNotes,
            tags = tags
        )
    }

    private fun saveRawPngAvatar(bytes: ByteArray): String? {
        return runCatching {
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scaled = scaleBitmapIfNeeded(bitmap, 1024)
            val file = File(avatarDir, "${UUID.randomUUID()}.png")
            file.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            file.absolutePath
        }.getOrNull()
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun loadOrCreateBasePng(avatarPath: String?): ByteArray {
        val bitmap = avatarPath?.let { BitmapFactory.decodeFile(it) } ?: run {
            val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 512f, 512f,
                    0xFF2B224A.toInt(), 0xFF14111E.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, 512f, 512f, paint)
            bmp
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private fun isPng(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val sig = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )
        for (i in sig.indices) if (bytes[i] != sig[i]) return false
        return true
    }

    private fun readPngTextChunks(bytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        var offset = 8
        while (offset + 12 <= bytes.size) {
            val length = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int
            if (length < 0 || offset + 12 + length > bytes.size) break
            val type = String(bytes, offset + 4, 4, Charsets.US_ASCII)
            val dataStart = offset + 8
            val dataEnd = dataStart + length

            when (type) {
                "tEXt" -> {
                    val nul = findNull(bytes, dataStart, dataEnd)
                    if (nul != -1) {
                        val key = String(bytes, dataStart, nul - dataStart, Charsets.ISO_8859_1).lowercase()
                        val value = String(bytes, nul + 1, dataEnd - (nul + 1), Charsets.ISO_8859_1)
                        result[key] = value
                    }
                }
                "zTXt" -> {
                    val nul = findNull(bytes, dataStart, dataEnd)
                    if (nul != -1 && nul + 2 <= dataEnd) {
                        val key = String(bytes, dataStart, nul - dataStart, Charsets.ISO_8859_1).lowercase()
                        val compressed = bytes.copyOfRange(nul + 2, dataEnd)
                        runCatching {
                            result[key] = inflateBytes(compressed).toString(Charsets.ISO_8859_1)
                        }
                    }
                }
                "iTXt" -> {
                    val nul1 = findNull(bytes, dataStart, dataEnd)
                    if (nul1 != -1 && nul1 + 3 <= dataEnd) {
                        val key = String(bytes, dataStart, nul1 - dataStart, Charsets.ISO_8859_1).lowercase()
                        val compFlag = bytes[nul1 + 1].toInt() and 0xFF
                        val nul2 = findNull(bytes, nul1 + 3, dataEnd)
                        if (nul2 != -1) {
                            val nul3 = findNull(bytes, nul2 + 1, dataEnd)
                            if (nul3 != -1) {
                                val textBytes = bytes.copyOfRange(nul3 + 1, dataEnd)
                                runCatching {
                                    val decoded = if (compFlag == 1) {
                                        inflateBytes(textBytes).toString(Charsets.UTF_8)
                                    } else {
                                        textBytes.toString(Charsets.UTF_8)
                                    }
                                    result[key] = decoded
                                }
                            }
                        }
                    }
                }
                "IEND" -> break
            }
            offset += 12 + length
        }
        return result
    }

    private fun injectTextChunks(pngBytes: ByteArray, textMap: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream(pngBytes.size + 4096)
        out.write(pngBytes, 0, 8)
        var offset = 8
        while (offset + 12 <= pngBytes.size) {
            val length = ByteBuffer.wrap(pngBytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int
            if (length < 0 || offset + 12 + length > pngBytes.size) break
            val type = String(pngBytes, offset + 4, 4, Charsets.US_ASCII)
            val dataStart = offset + 8
            val dataEnd = dataStart + length

            if (type == "IEND") {
                textMap.forEach { (key, value) ->
                    val chunkData = (key.toByteArray(Charsets.ISO_8859_1) +
                        byteArrayOf(0) +
                        value.toByteArray(Charsets.ISO_8859_1))
                    writeChunk(out, "tEXt", chunkData)
                }
                out.write(pngBytes, offset, 12 + length)
                break
            }

            val skipOldCardChunk = if (type in listOf("tEXt", "iTXt", "zTXt")) {
                val nul = findNull(pngBytes, dataStart, dataEnd)
                if (nul != -1) {
                    val key = String(pngBytes, dataStart, nul - dataStart, Charsets.ISO_8859_1).lowercase()
                    key == "chara" || key == "ccv3"
                } else false
            } else false

            if (!skipOldCardChunk) {
                out.write(pngBytes, offset, 12 + length)
            }
            offset += 12 + length
        }
        return out.toByteArray()
    }

    private fun writeChunk(out: ByteArrayOutputStream, type: String, data: ByteArray) {
        val lenBytes = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(data.size).array()
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        val crc = CRC32().apply {
            update(typeBytes)
            update(data)
        }.value
        val crcBytes = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc.toInt()).array()
        out.write(lenBytes)
        out.write(typeBytes)
        out.write(data)
        out.write(crcBytes)
    }

    private fun findNull(bytes: ByteArray, start: Int, end: Int): Int {
        for (i in start until end) if (bytes[i] == 0.toByte()) return i
        return -1
    }

    private fun inflateBytes(input: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(input)
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        while (!inflater.finished()) {
            val count = inflater.inflate(buffer)
            if (count == 0 && inflater.needsInput()) break
            out.write(buffer, 0, count)
        }
        inflater.end()
        return out.toByteArray()
    }

    private fun decodeBase64Utf8(raw: String): String {
        val cleaned = raw.trim().replace("\n", "").replace("\r", "")
        val decoded = runCatching {
            Base64.decode(cleaned, Base64.DEFAULT)
        }.getOrElse {
            Base64.decode(cleaned, Base64.URL_SAFE)
        }
        return String(decoded, Charsets.UTF_8)
    }
}
