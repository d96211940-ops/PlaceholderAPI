# PlaceholderAPI 1.0.0 для MOT-Performance

Плагин заменяет маркеры в тексте по запросу Java-плагина или команды. Рассчитан на Java 21 и [MOT-Performance rc.2](https://github.com/d96211940-ops/MOT-Performance/tree/8c04be8c6a76570b95c56582fffb482afbcfb055). Расширения Bukkit и eCloud не поддерживаются. Для работы не нужны ServerKit, MotPerf или база данных.

## Установка

1. Остановите сервер. Скопируйте только [PlaceholderAPI-1.0.0.jar](dist/PlaceholderAPI-1.0.0.jar) в plugins. Уберите другие версии плагина с тем же именем.
2. Запустите сервер. В консоли выполните `papi parse server %custom_brand% | %server_online% | %mot_tps%`.
3. В игре от имени OP выполните `/papi parse me %player_name% | %player_ping% ms | %world_name%`.
4. Чтобы выводить значения в табло, чате или меню, подключите API в плагине, который формирует этот текст. Автоматического перехвата чата нет.

## Команды

Алиас — `/placeholderapi`. По умолчанию все права у OP. Для любой команды нужно `papi.use`. В консоли уберите начальный слеш.

| Команда | Действие | Дополнительно |
|---|---|---|
| /papi help | Подсказка | — |
| /papi list | Зарегистрированные префиксы | — |
| /papi info [id] | Версия или владелец расширения | — |
| /papi parse me <текст> | Текущий игрок | papi.parse |
| /papi parse server <текст> | Без игрока | papi.parse |
| /papi parse <ник> <текст> | Точное имя онлайн-игрока | papi.parse и papi.others |
| /papi reload | Перечитать константы | papi.reload |

Не выдавайте право parse игрокам, если сторонние расширения возвращают служебные сведения. Команда доступна всем поставщикам данных в реестре. Передавайте в API только доверенные шаблоны, особенно если результат используется в командах.

## Справочник

Каждое имя ниже обрамляется процентами. Например, `%player_health%/%player_max_health%`.

| Имена | Значения в том же порядке |
|---|---|
| player_name, player_displayname, player_uuid | Ник, отображаемое имя, UUID |
| player_health, player_max_health, player_food | Здоровье, максимум, сытость |
| player_level, player_gamemode, player_ping | Уровень опыта, номер режима, задержка в мс |
| player_x, player_y, player_z | Координаты блока с округлением вниз |
| player_world, world_name | Имя текущего мира |
| world_online, world_time | Онлайн мира, игровое время в тиках |
| player_radius, mot_requested_radius, mot_limit | Текущий радиус, запрос клиента и адаптивный предел в чанках. Ноль у предела означает отсутствие ограничения |
| mot_label | Строка ядра с цветом, TPS, MSPT и пингом |
| server_online, server_max_players, server_worlds, server_motd | Онлайн, слоты, число миров, MOTD |
| server_memory_used, server_memory_max | Используемая и максимальная память кучи JVM в МиБ |
| server_tps | Значение Server.getTicksPerSecond() |
| mot_tps, mot_mspt, mot_percent | Последнее окно из 20 тиков, среднее время тика в мс, процент от 20 TPS |
| custom_brand | Константа из файла |

При контексте server доступны server_*, custom_* и три числовых показателя mot_*. Остальные встроенные ключи требуют игрока. До первого замера метрики TickSample останутся в тексте.

## Собственные значения

В `plugins/PlaceholderAPI/constants.properties` (UTF-8) добавьте отдельными строками

```properties
brand=UNMINE
site=unmine.ru
```

Выполните `/papi reload`. Теперь доступны `%custom_brand%` и `%custom_site%`. Регистр ключей констант важен. Файл читается как Java Properties. Последняя запись при повторе ключа побеждает. Подстановка одноуровневая. Недопустимое имя или ошибка чтения сохраняют предыдущие значения.

## Разработка

- [Java API и пример](docs/API.md)
- [Задание для генерации плагина](docs/PROMPT.md)
- [Стенд и результаты](docs/TESTING.md)
- [Контрольная сумма](dist/SHA256SUMS)

Для сборки нужны Bash, JDK 21 и sha256sum. Из корня проекта запустите

```bash
bash build.sh /path/to/MOT-Performance.jar
(cd dist && sha256sum -c SHA256SUMS)
```

Скрипт собирает плагин в dist и выполняет проверки парсера. Ядро в артефакт не входит.
