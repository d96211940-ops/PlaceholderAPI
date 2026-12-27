# PlaceholderAPI 2.0.0 · MOT-Performance

Плагин для [MOT-Performance rc.2](https://github.com/d96211940-ops/MOT-Performance/tree/8c04be8c6a76570b95c56582fffb482afbcfb055), Java 21, API Nukkit 1.0.0. Подставляет данные в строки, списки, табло и меню по вызову из плагина. Не перехватывает сообщения и команды других плагинов. Bukkit-расширения и Java eCloud несовместимы.

**[Скачать JAR](dist/PlaceholderAPI-2.0.0.jar)** · [Статистика Skills](docs/SKILLS.md) · [Все ключи](docs/KEYS.md) · [Java API](docs/API.md) · [Тесты](docs/TESTING.md)

## Установка и обновление

1. Остановите сервер и сохраните резервную копию plugins/PlaceholderAPI. Уберите JAR версии 1.0.0 из plugins. Оставьте существующий constants.properties.
2. Скопируйте в plugins только PlaceholderAPI-2.0.0.jar. Включите сервер. MotPerf, ServerKit, сеть и отдельная БД для запуска не нужны.
3. Проверьте с OP в игре

```text
/papi skills me
/papi parse me %player_name% | %skills_kills% / %skills_deaths% | %skills_playtime_clock%
/papi parse me %bedrock_version% %bedrock_transport% %mot_tps% TPS
/papi parse me %math_{player_health}/{player_max_health}*100%%
/papi placeholders skills
```

В консоли используйте `papi parse server %server_online% %mot_tps%`. Маркеры без данных сохраняются. TPS и MSPT ядра появляются после первого окна из 20 тиков, p95 и p99 плагина после 200 тиков. При откате верните прежний JAR и резервную копию, сохранив отдельно накопленную статистику.

## Команды

Алиасы /papi и /placeholderapi. Все права по умолчанию у OP. Любая команда требует papi.use. Дополнительные права перечислены ниже.

| Подкоманда | Действие | Дополнительные права |
|---|---|---|
| help, version, list, info [id] | Версия, список, владелец, метаданные | — |
| placeholders <id>, search <часть> | Справочник и поиск | — |
| parse <me\|server\|ник> <текст> | Подстановка для игрока или сервера. --null равен server | papi.parse |
| skills [me\|ник\|UUID], skils | Сводка, включая офлайн | papi.parse |
| offline <ник\|UUID> <текст> | Подстановка по сохранённому профилю | papi.parse + papi.others |
| parserel <me\|ник> <me\|ник> <текст> | Наблюдатель и цель | papi.parse |
| test <текст> | Результат и микросекунды | papi.parse |
| bcparse <me\|server\|ник> <текст> | Отправить результат всем | papi.parse + papi.broadcast |
| reload | Перечитать настройки, сбросить кеш | papi.reload |
| register <файл.jar>, unregister <id>, reload <id> | Загрузить, выгрузить или перезапустить внешний модуль | papi.admin |
| stats, timings, cache clear, dump | Статистика, сброс кеша, локальный dump.txt | papi.admin |
| cloud list, cloud info <ID> | Посмотреть локальный каталог | papi.admin |
| cloud download <ID> confirm | Скачать в downloads с проверкой SHA-256 | papi.admin, только консоль |

Для выбора игрока по нику или UUID дополнительно нужно papi.others. Для себя используйте me. Не давайте доступ к произвольному разбору шаблонов, если установленные расширения показывают закрытые сведения. Подстановка не исполняет введённые команды.

## Конфигурация

Все файлы в plugins/PlaceholderAPI читаются как Java Properties в UTF-8. Меняйте их на диске и выполняйте /papi reload. При ошибке чтения или проверки новые настройки не применяются. Расширения перезагружаются отдельно.

- [config.properties](resources/config.properties) хранит периоды сохранения и кеша, кадры анимации, условия. Кеш настраивается по полному имени ключа в тиках. Без настройки результат вычисляется каждый раз. Не кешируйте быстро изменяющиеся данные.
- [constants.properties](resources/constants.properties) хранит константы. Запись site=unmine.ru даёт %custom_site%.
- [messages.properties](resources/messages.properties) меняет сообщения об отказе, поиске игрока и перезагрузке.
- [cloud.properties](resources/cloud.properties) хранит утверждённые администратором ссылки и контрольные суммы. Изначально пуст. Нет автоматических скачиваний, установки и подключения к публичному каталогу.
- skills.properties создаётся автоматически. Не редактируйте его при работающем сервере.

```properties
animation.logo=5|§dU§fNMINE|§fU§dN§fMINE
condition.ping_status=player_ping|<=|80|§aХороший|§cВысокий
```

Вызовите %animation_logo% и %condition_ping_status%. Для движения анимации потребитель должен обновлять текст. Условия сравнивают число с порогом через <, <=, >, >=, ==, !=. Для нескольких границ можно создать отдельные ключи. Кадры и результаты условий возвращаются буквально.

## Сборка

Нужны Bash, JDK 21, sha256sum и собранное ядро. Запустите из корня проекта

```bash
bash build.sh /path/MOT-Performance.jar
(cd dist && sha256sum -c SHA256SUMS)
bash example/build.sh /path/MOT-Performance.jar /tmp/Welcome.jar
```

Сборка запускает автономные тесты. Для изменения списка ключей предусмотрен генератор tests/keys.py. [Исходное задание](docs/PROMPT.md) относится к версии 1.0.0.
