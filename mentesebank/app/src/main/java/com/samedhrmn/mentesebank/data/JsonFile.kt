package com.samedhrmn.mentesebank.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** A small value on disk. A write is either fully there after a crash or not there at all. */
class JsonFile<T>(private val file: File, private val serializer: KSerializer<T>) {

    fun read(): T? {
        if (!file.exists()) return null
        return try {
            json.decodeFromString(serializer, file.readText())
        } catch (_: SerializationException) {
            null
        }
    }

    fun write(value: T) {
        file.parentFile?.mkdirs()
        val temporary = File(file.path + ".tmp")
        FileOutputStream(temporary).use {
            it.write(json.encodeToString(serializer, value).toByteArray())
            it.fd.sync()
        }
        Files.move(
            temporary.toPath(),
            file.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
