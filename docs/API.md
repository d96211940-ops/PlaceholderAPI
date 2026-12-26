# Java API

Добавьте в Gradle Kotlin DSL и поместите оба JAR в libs. Используйте compileOnly, чтобы загрузчик сервера видел один экземпляр API.

```kotlin
dependencies {
    compileOnly(files("libs/MOT-Performance.jar", "libs/PlaceholderAPI-1.0.0.jar"))
}
```

В plugin.yml потребителя укажите `depend: [PlaceholderAPI]`. Для необязательной интеграции используйте softdepend и загружайте класс интеграции только после проверки наличия включённого плагина.

## Пример

```java
package demo;

import cn.nukkit.plugin.PluginBase;
import ru.mot.papi.PlaceholderAPI;

public final class Welcome extends PluginBase {
    private PlaceholderAPI api;
    @Override public void onEnable() {
        api = (PlaceholderAPI) getServer().getPluginManager().getPlugin("PlaceholderAPI");
        if (!api.register(this, "welcome", (p, key) -> {
            if (p == null || !key.equals("hello")) return null;
            return "Привет, " + p.getName();
        })) throw new IllegalStateException("Префикс welcome занят");
        for (var player : getServer().getOnlinePlayers().values()) {
            player.sendMessage(api.setPlaceholders(player, "%welcome_hello% | %mot_tps% TPS"));
        }
    }
}
```

Полный тестовый потребитель — [Probe.java](../tests/Probe.java) с [plugin.yml](../tests/plugin.yml). Он предназначен только для закрытого стенда.

## Контракт ru.mot.papi.PlaceholderAPI

Все вызовы выполняются в игровом потоке при включённом API. Выход за эти условия вызывает IllegalStateException. К данным БД обращайтесь заранее асинхронно и читайте из быстрого кеша. Один плейсхолдер вызывает обработчик один раз на каждое вхождение.

| Метод | Результат |
|---|---|
| setPlaceholders(Player, String) | Строка с подстановками. null-строка возвращает null |
| setPlaceholders(Player, List&lt;String&gt;) | Новый неизменяемый список в том же порядке |
| register(Plugin, String, Expansion) | true при регистрации, false при совпадении префикса. Невалидный ID или выключенный владелец вызывает IllegalArgumentException |
| unregister(Plugin, String) | true при удалении по совпадающему владельцу. Встроенные префиксы защищены |
| identifiers() | Отсортированный неизменяемый снимок имён |
| Expansion.resolve(Player, String) | Строка результата или null для неизвестного параметра. Player бывает null |

Идентификатор начинается латинской буквой и содержит до 32 латинских букв и цифр. Регистр ID не важен. После первого подчёркивания идут 1–128 символов из `[a-zA-Z0-9_.:-]`. Параметр передаётся расширению без изменения регистра. Встроенные ключи, кроме custom, допускают любой регистр.

При отключении плагина его регистрации удаляются автоматически. Для ручного снятия передайте тот же объект владельца. Сторонние плагины в JVM считаются доверенными.

## Границы

- Нет игрока, данных или расширения, обработчик вернул null или выбросил RuntimeException — маркер остаётся как был. Предупреждения обработчиков ограничены одним за 10 секунд на весь API.
- Не более 256 совпадений на строку. Следующие маркеры сохраняются. Результат одной замены свыше 4096 символов игнорируется.
- Вход длиннее 32768 или итог длиннее 65536 кодовых единиц UTF-16 возвращает исходную строку. Лимиты относятся к каждой строке списка.
- Повторный вход в парсер из обработчика возвращает исходный текст. Цвета и переводы строк сохраняются без преобразования. Подстановка не экранирует пользовательский ввод.
