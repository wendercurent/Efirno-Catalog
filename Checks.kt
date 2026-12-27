package tv.volna.live

fun main() {
    val safe = Source("https://tv.example/news.m3u8")
    val sample = Channel("one.ru","One","","RU",listOf("news"),listOf("Omsk"),emptyList(),false,listOf(safe))
    val restricted = sample.copy(id="two.ru",restricted=true)
    val add = """{"one.ru":{"add":["https://tv.example/next.m3u8"],"remove":["https://tv.example/news.m3u8"],"name":"Morning","genres":["music"]},"two.ru":{"restricted":false}}"""
    val rows = patch(listOf(sample,restricted),add)
    check(rows.first().sources.single().url == "https://tv.example/next.m3u8")
    check(rows.first().name=="Morning" && rows.first().genres==listOf("music"))
    check(rows.last().restricted)
    check(!publishable("https://tv.example/hls?token=temporary"))
    check(!publishable("http://127.0.0.1/live"))
    check(patch(listOf(sample),"""{"one.ru":{"add":["https://tv.example/adult/xxx.m3u8"]}}""").single().restricted)
    checkRegionalSources()
    checkWorldSources()
    checkFastSources(sample, restricted)
    println("Publisher checks passed")
}

private fun checkFastSources(sample: Channel, restricted: Channel) {
    val id = "Fast-0123456789abcdef.us"
    val url = "https://jmp2.uk/stvp-US12345678"
    val row = "$id\tLake\tnews\tfalse\tsamsungtvplus\t$url\t-"
    val backup = "one.ru\tOne\tnews\tfalse\ttest\thttps://tv.example/backup.m3u8\t-"
    val base = listOf(sample, restricted)
    val merged = patch(FastChannels.merge(base, sequenceOf(row, row, backup, backup)), "{}")
    val station = merged.single { it.id == id }
    check(station.sources.single().url == "$url?format=hls" && !station.restricted)
    check(merged.single { it.id == sample.id }.sources.size == 2)
    check(FastChannels.merge(base, sequenceOf(row), blocked = setOf(id)) == base)
    check(FastChannels.merge(base, sequenceOf(row), assigned = setOf(url)) == base)
    val rejected = sequenceOf(row.replace("false","true"), row.replace("Lake","XXX"),
        row.replace(url,"$url?token=secret"), row.replace(".us",".ca"),
        backup.replace("one.ru","two.ru"), backup.replace("one.ru","missing.ru"),
        backup.replace("One","Other"), backup.replace("backup","news"))
    check(FastChannels.merge(base, rejected) == base)

    val lines = java.io.File("fast.tsv").readLines().filterNot { it.startsWith("#") || it.isBlank() }
    val fields = lines.map { it.split('\t') }
    check(fields.isNotEmpty() && fields.all { it.size in listOf(7,9) && it[3] == "false" })
    check(fields.map { it[5] }.toSet().size == lines.size)
    val extra = FastChannels.merge(emptyList(), lines.asSequence())
    check(extra.sumOf { it.sources.size } == fields.count { it[0].startsWith("Fast-") })
}

private fun checkRegionalSources() {
    val dir = java.nio.file.Files.createTempDirectory("efirno-channels").toFile()
    try {
        dir.resolve("blocklist.json").writeText("""[{"channel":"TBN.ru"}]""")
        dir.resolve("channels.json").writeText("""[
            {"id":"MaturTV.ru","country":"RU","name":"Matur TV","is_nsfw":false},
            {"id":"Rus.ru","country":"RU","name":"Rus","alt_names":["Русь"],"is_nsfw":false},
            {"id":"TBN.ru","country":"RU","name":"TBN","is_nsfw":false},
            {"id":"ABCNews.au","country":"AU","name":"ABC News","is_nsfw":false},
            {"id":"MaderoTV.cl","country":"CL","name":"Madero TV","is_nsfw":false}
        ]""")
        dir.resolve("feeds.json").writeText("""[{"channel":"ABCNews.au","id":"Sydney","name":"Sydney"}]""")
        dir.resolve("streams.json").writeText("""[
            {"channel":"MaturTV.ru","feed":"HD","url":"https://public.streaming.matur-tv.ru/hls/h264_aac/stream.m3u8","quality":"1080p"}
        ]""")
        val rows = patch(Importer.compile(dir, emptyMap(), emptyMap()), "{}")
        check(rows.map { it.id }.toSet() == setOf("MaturTV.ru","Rus.ru","ABCNews.au@Sydney","MaderoTV.cl"))
        check(rows.single { it.id == "Rus.ru" }.sources.single().height == 576)
        check(rows.all { publishable(it.sources.single().url) && it.sources.single().url.startsWith("https://") })
        val names = fallbackNames(listOf("MaturTV.ru\tRU\tMatur TV\tМатур ТВ", "Rus.ru\tRU\tRus\tСтарое имя"))
        val backup = "MaturTV.ru\tМатур ТВ\tgeneral\tfalse\ttest\thttps://tv.example/backup.m3u8\t-"
        val localized = Importer.compile(dir, emptyMap(), emptyMap(), fastLines = sequenceOf(backup), fallbackNames = names)
        check(localized.single { it.id == "MaturTV.ru" }.sources.size == 2)
        check(localized.single { it.id == "Rus.ru" }.name == "Русь")
        val renamed = fallbackNames(listOf("MaturTV.ru\tRU\tDifferent TV\tМатур ТВ"))
        check(Importer.compile(dir, emptyMap(), emptyMap(), fastLines = sequenceOf(backup), fallbackNames = renamed) == rows)
    } finally {
        dir.deleteRecursively()
    }
}

private fun checkWorldSources() {
    val dir = java.nio.file.Files.createTempDirectory("efirno-world").toFile()
    try {
        val pin = "Pluto-66b646f9cd0d3100086af83c.us"
        val url = "https://jmp2.uk/plu-66b646f9cd0d3100086af83c.m3u8"
        val entry = "$pin\t60 Minutes\tnews\tfalse\t$url"
        dir.resolve("streams.json").writeText("""[{"channel":null,"title":"60 Minutes","url":"$url"}]""")
        dir.resolve("channels.json").writeText("""[{"id":"Main.in","name":"Main","country":"IN","is_nsfw":false}]""")
        dir.resolve("feeds.json").writeText("""[{"channel":"Main.in","id":"HD","name":"HD"}]""")
        dir.resolve("blocklist.json").writeText("[]")
        dir.resolve("nexonic.m3u").writeText("""#EXTM3U
            #EXTINF:-1 tvg-id="nx-sixty-minutes.us",60 Minutes
            $url
        """)
        dir.resolve("nexus.m3u").writeText("""#EXTM3U
            #EXTINF:-1 tvg-id="Main.in",Main
            https://tv.example/main.m3u8
            #EXTINF:-1 tvg-id="Main.in@City",Main
            https://tv.example/city.m3u8
        """)
        fun compiled(line: String) = patch(Importer.compile(dir,emptyMap(),emptyMap(),listOf(line)),"{}")
        val rows = compiled(entry)
        check(rows.map { it.id }.toSet() == setOf(pin,"Main.in"))
        check(rows.single { it.id == pin }.sources.single().geo)
        check(compiled(entry.replace("false","true")).none { it.id == pin })
        check(compiled(entry.replace("Minutes","Seconds")).none { it.id == pin })
        dir.resolve("blocklist.json").writeText("""[{"channel":"$pin"}]""")
        check(compiled(entry).none { it.id == pin })
    } finally {
        dir.deleteRecursively()
    }
}
