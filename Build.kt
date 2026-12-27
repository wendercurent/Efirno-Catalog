package tv.volna.live

import java.io.File
import com.google.gson.JsonParser

internal object Lang { val english = false }
internal fun tr(ru:String, en:String) = if (Lang.english) en else ru
    private val transientLink = Regex(
        """(?i)eyJ[\w-]+\.|[?&/;](?:[\w.-]*token|[\w.-]*auth[\w.-]*|hdnt[ls]|(?:api[_-]?)?key|""" +
            """pass(?:word)?|secret|signature|sign|ticket|session(?:id)?|admin|account|user(?:name)?|""" +
            """[\w.-]*uuid|(?:ads\.)?device_?id|advertisingid|rdid)="""
    )


internal fun publishable(url:String) = Importer.usable(url) && !transientLink.containsMatchIn(url)

fun patch(rows:List<Channel>, rules:String):List<Channel> {
    val fixes=JsonParser.parseString(rules).asJsonObject
    val known=rows.mapTo(hashSetOf()) { it.id }
    require(fixes.keySet().all { it in known }) { "Unknown feed in corrections.json" }
    return rows.mapNotNull { c ->
        val fix=fixes.getAsJsonObject(c.id)
        fun strings(key:String)=fix?.getAsJsonArray(key)?.map { it.asString.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        if (fix?.get("hide")?.asBoolean==true) return@mapNotNull null
        val added=strings("add").map { require(publishable(it)); Source(it) }
        val remove=strings("remove").toSet()
        val sources=(added+c.sources).filter { it.url !in remove && publishable(it.url) &&
            (!transientLink.containsMatchIn(it.referer)) }.distinctBy { it.url }.take(64)
        if (sources.isEmpty()) return@mapNotNull null
        val name=fix?.str("name").orEmpty().ifEmpty { c.name }
        val genres=strings("genres").ifEmpty { c.categories }
        val locked=c.restricted || fix?.get("restricted")?.asBoolean==true ||
            Importer.explicit(name+" "+genres.joinToString()) || added.any { Importer.sensitiveStream("",it.url) }
        c.copy(name=name, restricted=locked,sources=sources,
            aliases=c.aliases + strings("guideIds").joinToString("") { " [xmltv="+it+"]" },
            categories=if(locked) listOf("xxx") else genres,
            regions=strings("regions").ifEmpty { c.regions },
            logos=if(locked) emptyList() else (strings("logos")+c.logos).filter(::publishable).distinct().take(6))
    }
}

internal fun fallbackNames(lines: List<String>): Map<Triple<String,String,String>,String> {
    val names = mutableMapOf<Triple<String,String,String>,String>()
    for (line in lines) {
        if (line.startsWith("#") || line.isBlank()) continue
        val fields = line.split('\t')
        require(fields.size == 4 && fields.none { it.isBlank() })
        val (id, country, canonical, display) = fields
        require(names.put(Triple(id, country, canonical), display) == null) { "Duplicate name for $id" }
    }
    return names
}

fun main(args:Array<String>) {
    val directory=File(args.firstOrNull() ?: "data")
    val subdivisions=mutableMapOf<String,String>()
    val cities=mutableMapOf<String,String>()
    File(directory,"subdivisions.json").rows { subdivisions[it.str("code")]=it.str("name") }
    File(directory,"cities.json").rows { if(it.str("subdivision").isNotEmpty()) cities[it.str("code")]=it.str("subdivision") }
    val editions=File("editions.tsv").readLines()
    val fallback=fallbackNames(File("fallback-names.tsv").readLines())
    val imported=File("fast.tsv").useLines { Importer.compile(directory,subdivisions,cities,editions,it,fallback) }
    val rows=patch(imported,File("corrections.json").readText())
    require(rows.size in 9500..40000 && rows.map { it.id }.distinct().size==rows.size && rows.count { it.country=="RU" }>200)
    val file=File("catalog.bin")
    CatalogFile.write(rows,file)
    check(CatalogFile.read(file.inputStream())==rows)
    println("Channels = "+rows.size+", streams = "+rows.sumOf { it.sources.size })
    println("Unique URLs = "+rows.flatMap { it.sources }.map { it.url }.toSet().size+
        ", restricted = "+rows.count { it.restricted })
}
