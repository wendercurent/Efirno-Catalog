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
    println("Publisher checks passed")
}

private fun checkRegionalSources() {
    val dir = java.nio.file.Files.createTempDirectory("efirno-channels").toFile()
    try {
        dir.resolve("blocklist.json").writeText("""[{"channel":"TBN.ru"}]""")
        dir.resolve("channels.json").writeText("""[
            {"id":"MaturTV.ru","country":"RU","name":"Matur TV","is_nsfw":false},
            {"id":"TBN.ru","country":"RU","name":"TBN","is_nsfw":false},
            {"id":"ABCNews.au","country":"AU","name":"ABC News","is_nsfw":false},
            {"id":"MaderoTV.cl","country":"CL","name":"Madero TV","is_nsfw":false}
        ]""")
        dir.resolve("feeds.json").writeText("""[{"channel":"ABCNews.au","id":"Sydney","name":"Sydney"}]""")
        dir.resolve("streams.json").writeText("""[
            {"channel":"MaturTV.ru","feed":"HD","url":"https://public.streaming.matur-tv.ru/hls/h264_aac/stream.m3u8","quality":"1080p"}
        ]""")
        val rows = patch(Importer.compile(dir, emptyMap(), emptyMap()), "{}")
        check(rows.map { it.id }.toSet() == setOf("MaturTV.ru","ABCNews.au@Sydney","MaderoTV.cl"))
        check(rows.all { publishable(it.sources.single().url) && it.sources.single().url.startsWith("https://") })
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
