package tv.volna.live

import java.io.*
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class Source(
    val url: String,
    val height: Int = 0,
    val agent: String = "",
    val referer: String = "",
    val geo: Boolean = false,
    val intermittent: Boolean = false,
    val freeTv: Boolean = false,
) {
    val quality get() = if (height > 0) height.toString() + "p" else tr("Авто", "Auto")
}

data class Channel(
    val id: String,
    val name: String,
    val aliases: String,
    val country: String,
    val categories: List<String>,
    val regions: List<String>,
    val zones: List<String>,
    val restricted: Boolean,
    val sources: List<Source>,
    val logos: List<String> = emptyList()
) {
    val bestHeight = sources.maxOf { it.height }
    val genres = when {
        restricted -> listOf("xxx")
        id == "scifi.ru" || id == "AmediaPremium.ru" -> listOf("movies", "series")
        else -> categories
    }
}

// Compact, versioned cache. The same codec and compiler produce the bundled catalogue
// and later updates. No Java object deserialization or reflection on network data.
object CatalogFile {
    private const val VERSION = "Efirno.3"

    private fun DataOutputStream.strings(values: List<String>) {
        writeInt(values.size)
        values.forEach(::writeUTF)
    }

    private fun DataInputStream.count(max: Int) = readInt().also { require(it in 0..max) }
    private fun DataInputStream.strings() = List(count(2048)) { readUTF() }

    fun write(channels: List<Channel>, file: File) {
        file.parentFile?.mkdirs()
        DataOutputStream(GZIPOutputStream(file.outputStream()).buffered()).use { out ->
            out.writeUTF(VERSION)
            out.writeInt(channels.size)
            for (c in channels) with(out) {
                writeUTF(c.id)
                writeUTF(c.name)
                writeUTF(c.aliases)
                writeUTF(c.country)
                strings(c.categories)
                strings(c.regions)
                strings(c.zones)
                writeBoolean(c.restricted)
                writeInt(c.sources.size)
                for (s in c.sources) {
                    writeUTF(s.url)
                    writeInt(s.height)
                    writeUTF(s.agent)
                    writeUTF(s.referer)
                    writeBoolean(s.geo)
                    writeBoolean(s.intermittent)
                    writeBoolean(s.freeTv)
                }
                strings(c.logos)
            }
        }
    }

    fun read(input: InputStream): List<Channel> =
        DataInputStream(GZIPInputStream(input.buffered()).buffered()).use { stream ->
            with(stream) {
                require(readUTF() == VERSION)
                val result = List(count(100000)) {
                    Channel(readUTF(), readUTF(), readUTF(), readUTF(),
                        strings(), strings(), strings(), readBoolean(),
                        List(count(512)) {
                            Source(readUTF(), readInt(), readUTF(), readUTF(), readBoolean(),
                                readBoolean(), readBoolean())
                        }, strings())
                }
                require(result.isNotEmpty() && read() == -1)
                result
            }
        }
}
