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
    println("Publisher checks passed")
}
