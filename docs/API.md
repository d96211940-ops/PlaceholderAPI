# Java API 2.0.0

В plugin.yml потребителя укажите `depend: [PlaceholderAPI]`. Собирайте под JDK 21. Не упаковывайте копии ядра и PlaceholderAPI в свой плагин. Пример Gradle Kotlin DSL

```kotlin
dependencies {
    compileOnly(files("libs/MOT-Performance.jar", "libs/PlaceholderAPI-2.0.0.jar"))
}
```

## Встроенная интеграция

```java
import cn.nukkit.plugin.PluginBase;
import ru.mot.papi.PlaceholderAPI;

public final class Example extends PluginBase {
    @Override public void onEnable() {
        var api = PlaceholderAPI.getInstance();
        if (!api.register(this, "demo", (p,k) ->
                p != null && k.equals("hello") ? "Привет, " + p.getName() : null))
            throw new IllegalStateException("demo уже занят");
        var line = api.compile("%demo_hello% | %skills_kills% | %player_ping% ms");
        for (var p : getServer().getOnlinePlayers().values())
            p.sendMessage(line.render(p));
    }
}
```

Публичные сигнатуры 1.0.0 сохранены. Методы вызываются у объекта API. Реестр привязан к активному экземпляру плагина. Не храните его и шаблоны через перезагрузку самого PlaceholderAPI. Слушатель автоматически снимает регистрации при отключении владельца.

| Вызов | Контракт |
|---|---|
| register(owner,id,handler), unregister(owner,id) | Успех возвращает true. Дубликат или попытка снять чужой префикс возвращает false. Имя начинается с латинской буквы, затем до 31 буквы или цифры |
| identifiers(), getRegisteredIdentifiers(), isRegistered(id) | Снимок имён и проверка регистрации |
| getAvailablePlaceholders(id) | Имена без процентов. Лямбда без метаданных не перечисляет параметры |
| setPlaceholders(p,text), setBracketPlaceholders(p,text) | Обычные %player_name% и отдельно {player_name}. Принимают строку или список |
| setRelationalPlaceholders(viewer,target,text) | Обычные маркеры относятся к цели. %rel_player_distance% показывает расстояние в одном мире. Есть перегрузка для списка |
| getSkill(uuid,"kills"), setOfflinePlaceholders(uuid,text) | Сохранённые Skills, имя, UUID, server, custom и доступные метрики mot |
| compile(text).render(p) | Повторное использование разбора шаблона, без фиксации значений |
| PlaceholderAPI.containsPlaceholders(text), containsBracketPlaceholders(text) | Синтаксическая проверка, без поиска поставщика |
| parseAsync(uuid,text) | CompletableFuture со временем ожидания до 10 секунд. Подстановка поставлена в очередь основного потока. UUID null означает сервер. Отсутствие указанного онлайн-игрока завершает future с исключением |
| clearCache() | Сброс результатов, без обнуления счётчиков профилировщика |
| getExpansionManager(), getExpansion(id) | Управление внешними JAR и получение экземпляра отдельного расширения |

Регистрация, доступ к профилям и подстановка требуют игрового потока. Для фонового кода используйте parseAsync и не блокируйте сервер через join или get. Долгие запросы к БД выполняйте в своём пуле, в handler отдавайте готовое значение. Параметр Player может быть null. Неизвестный параметр должен возвращать null.

## Расширение в отдельном JAR

[Пример Welcome](../example/Welcome.java) наследует PlaceholderExpansion. Обязательны getIdentifier, getAuthor, getVersion, onRequest. Дополнительно реализуйте getRequiredPlugin, getPlaceholders, onRelation и close. Нужен открытый конструктор без аргументов и запись Papi-Expansion с полным именем класса в MANIFEST.MF.

1. Соберите пример командой `bash example/build.sh /path/MOT-Performance.jar /tmp/Welcome.jar`.
2. Переместите Welcome.jar в plugins/PlaceholderAPI/expansions. Он загружается при запуске или через `/papi register Welcome.jar`.
3. Проверьте `/papi parse me %welcome_hello%` и `/papi parserel me Nick %rel_welcome_pair%`.
4. Для освобождения собственных ресурсов реализуйте close. Команда unregister выключает расширение до следующего запуска, файл сохраняется. При reload <id> сначала снимается прежняя регистрация. Если новый JAR неисправен, восстановите предыдущий файл и повторите register.

Менеджер проверяет, включена ли указанная зависимость при загрузке, и выгружает модуль при её отключении. Если другой плагин загружается позже, запустите register после его включения. Модули работают с правами процесса сервера. Устанавливайте только доверенный код.

## Каталог и события

В cloud.properties укажите ID=версия|прямой HTTPS URL|SHA256 без пробелов. После reload проверьте cloud info и выполните в консоли `papi cloud download ID confirm`. Предел 8 МиБ, переходы по редиректам отключены. Проверяются SHA-256 и запись манифеста. Файл попадает в downloads, откуда администратор сам переносит его в expansions. Для обновления замените URL и хеш. Публичный eCloud не подключён.

Для событий зарегистрируйте обработчик PapiEvent и проверяйте поля kind и id. Виды REGISTER, UNREGISTER, LOADED, RELOAD, ERROR, CACHE_CLEAR. Ошибки поставщиков ограничены одним уведомлением на префикс каждые 10 секунд. Счётчик ошибок растёт при каждом исключении.

## Ограничения

До 32 768 символов UTF-16 на входе, 65 536 на выходе, 256 совпадений, 4096 символов на одну замену. Вызовы могут вкладываться до глубины 8 с ограничением 512 разрешений внутри одной цепочки. Циклический маркер остаётся в тексте. Выход поставщиков автоматически повторно не обрабатывается. Обычные параметры состоят из 1–128 букв ASCII, цифр и знаков _.:-. Матвыражение допускает 256 символов, операции + - * / ^, скобки и функции min, max, sqrt, round, ceil, floor. Результат округляется до шести десятичных знаков. Используйте для отображения, а не для финансовых расчётов.
