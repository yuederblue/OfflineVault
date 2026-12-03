package com.example.passwordmanager.export

import android.content.ContentResolver
import android.net.Uri
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JsonExportService {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun export(resolver: ContentResolver, uri: Uri, payload: ExportPayloadV2, masterPassword: String) {
        val secured = encryptPayload(payload, masterPassword)
        resolver.openOutputStream(uri)?.use { output ->
            output.write(json.encodeToString(secured).toByteArray(Charsets.UTF_8))
        } ?: error("无法写入导出文件")
    }

    fun exportToFile(file: File, payload: ExportPayloadV2, masterPassword: String) {
        val secured = encryptPayload(payload, masterPassword)
        file.writeText(json.encodeToString(secured), Charsets.UTF_8)
    }

    fun importPayload(resolver: ContentResolver, uri: Uri, masterPassword: String): ImportPayload {
        val raw = resolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("无法读取导入文件")
        val root = json.parseToJsonElement(raw).jsonObject
        val ver = root["schemaVersion"]?.jsonPrimitive?.int
            ?: error("缺少 schemaVersion")
        val encrypted = root.containsKey("encrypted") &&
                root["encrypted"]?.jsonPrimitive?.content == "true"
        return when (ver) {
            1 -> ImportPayload.V1(json.decodeFromString<ExportPayloadV1>(raw))
            2 -> {
                val parsed = json.decodeFromString<ExportPayloadV2>(raw)
                if (encrypted) {
                    ImportPayload.V2(decryptPayload(parsed, masterPassword))
                } else {
                    ImportPayload.V2(parsed)
                }
            }
            else -> error("不支持的 JSON 版本: $ver")
        }
    }

    private fun encryptPayload(payload: ExportPayloadV2, password: String): ExportPayloadV2 {
        return payload.copy(
            encrypted = "true",
            items = payload.items.map { item ->
                item.copy(
                    password = ExportCrypto.encrypt(item.password, password),
                    account = ExportCrypto.encrypt(item.account, password)
                )
            }
        )
    }

    private fun decryptPayload(payload: ExportPayloadV2, password: String): ExportPayloadV2 {
        return payload.copy(
            encrypted = null,
            items = payload.items.map { item ->
                item.copy(
                    password = ExportCrypto.decrypt(item.password, password),
                    account = ExportCrypto.decrypt(item.account, password)
                )
            }
        )
    }
}

sealed class ImportPayload {
    data class V1(val payload: ExportPayloadV1) : ImportPayload()
    data class V2(val payload: ExportPayloadV2) : ImportPayload()
}

@Serializable
data class ExportPayloadV1(
    val schemaVersion: Int,
    val exportedAt: Long,
    val fieldDefinitions: List<ExportFieldDef>,
    val items: List<ExportItemV1>
)

@Serializable
data class ExportItemV1(
    val id: Long,
    val title: String,
    val account: String,
    val password: String,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
    val customFields: Map<String, String> = emptyMap()
)

@Serializable
data class ExportPayloadV2(
    val schemaVersion: Int = 2,
    val exportedAt: Long,
    val encrypted: String? = null,
    val items: List<ExportItemV2>
)

@Serializable
data class ExportItemV2(
    val title: String,
    val account: String,
    val password: String,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
    val accentColorArgb: Int = 0,
    val fieldDefinitions: List<ExportFieldDef> = emptyList(),
    val customFields: Map<String, String> = emptyMap()
)

@Serializable
data class ExportFieldDef(
    val id: Long,
    val name: String,
    val type: String,
    val required: Boolean,
    val sortOrder: Int
)
