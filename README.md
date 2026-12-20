# Эфирно · каталог каналов

Подписанные обновления для [Эфирно](https://github.com/wendercurent/Efirno). Здесь хранятся адреса публичных трансляций и описание каналов. Видео идёт напрямую от вещателей.

GitHub Actions проверяет данные каждые шесть часов и при изменениях в main. При ошибке остаётся предыдущий релиз. Файл catalog.idx содержит версию формата, время сборки UTC, размер, SHA-256 и подпись RSA. По этому номеру клиент получает catalog.bin из конкретного релиза. [Последнее обновление](../../releases/latest).

## Исправление адреса

В corrections.json используйте точный идентификатор канала вместе с региональным суффиксом, если он есть. Пример для вымышленного канала

```json
{"Demo.ru":{"add":["https://tv.example/live.m3u8"],"remove":["https://tv.example/old.m3u8"],"guideIds":["demo.hd"]}}
```

Доступны поля name, genres, regions, logos, guideIds, add, remove, restricted и hide. Исправление не снимает установленное ограничение 18+. Не добавляйте временные ссылки, учётные данные или ссылки для обхода ограничений. Перед добавлением адреса проверьте вещателя и регион. Сборка проверяет формат и соответствие справочнику. Реальная доступность проверяется в сети зрителя.

Для локальной сборки нужны JDK 17, Kotlin и Python 3.10+. Выполните `python3 fetch.py`, затем `python3 compile.py`. Закрытый ключ находится только в секрете Actions CATALOG_SIGNING_KEY, отдельно от ключа приложения. Проверяйте изменения workflow перед слиянием. Для отката верните исходные правила и запустите новую сборку.

Источники включают [iptv-org](https://github.com/iptv-org/iptv), [Free-TV](https://github.com/Free-TV/IPTV), [Kodinerds](https://github.com/jnk22/kodinerds-iptv), [Nexonic](https://github.com/nexonic-technologies/nexonic-iptv), [FreeCastHub](https://github.com/freecasthub/public-iptv), [ngrch](https://github.com/ngrch/iptv), [IPTV Italia](https://github.com/Nanobuo/iptv-italia) и [TDTChannels](https://github.com/LaQuay/TDTChannels). Права на видео и эмблемы остаются у правообладателей. Лицензия MIT относится к коду.
