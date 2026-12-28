## Установка

Пакет с темами содержит FunDesign, FunLibrary и адаптированные сборки TAB 6.2.1, FancyHolograms 3.0.0-SNAPSHOT.95 и WorldGuard 7.0.21. Для WorldGuard требуется WorldEdit 7.4.6. FunDesign также использует LuckPerms и PlaceholderAPI. Сохраняйте единственную копию каждого плагина. После замены JAR нужен перезапуск сервера.

При первом включении WorldGuard создаёт plugins/WorldGuard/messages.yml. Команда /wg reload читает его повторно. В шаблонах сохраняйте номера аргументов {0}, {1}, спецификаторы %s, %what% и %id%. Раздел actions задаёт названия действий для запретов. Собственные флаги регионов имеют приоритет. Командные описания, сообщения других плагинов и диагностические строки сервера остаются в их источниках.

Теги палитры используются прямо в текстах TAB и FancyHolograms. В TAB включите components.minimessage-support. Цвет зависит от темы получателя. Примеры для header, footer, строк скорборда и текста голограмм:

```yaml
- "<primary>FunClassic</primary> <standard>• Анархия"
- "<alt:secondary:#FFAD21>Добро пожаловать!"
- "<alt:gradient:#ff0000:#ff6600:primary>Новости</alt>"
```

Прямые HEX-коды остаются фиксированными. Меняйте их на имена цветов только в тех местах, где нужна смена палитры. Для изменения themes.yml используйте /fundesign reload.

По умолчанию используется SQLite. Для MySQL задайте database.type, host с портом, name, username и password в config.yml и перезапустите сервер. Создайте базу заранее.

## Сборка

GitHub Actions собирает JAR при каждом push в main. Чтобы выпустить новую версию, измените version в build.gradle.kts. Для версий с суффиксом -SNAPSHOT доступен только артефакт сборки. Готовый JAR FunLibrary 1.0.1 можно указать через `-PfunLibraryJar=путь`.

Для сборки нужны JDK 25, собранная FunLibrary с ThemeTags и распакованный сервер Leaf 26.3. Выполните `./gradlew.bat build "-PprojectsDir=E:/Projects" "-PserverDir=F:/Server"`. В каталоге сервера нужны `versions/26.3/leaf-26.3.jar` и `libraries/`. Пути можно сохранить в локальном gradle.properties. Для адаптации внешних JAR выполните `./gradlew.bat themedPlugins`. В integrations/base должны находиться оригинальные TAB.v6.2.1.jar, FancyHolograms-3.0.0-SNAPSHOT.95.jar, worldguard-bukkit-7.0.21.jar и worldedit-bukkit-7.4.6.jar. Не используйте уже изменённые JAR как исходные. Код интеграций находится в integrations/src и integrations/tool. При смене версий перепроверьте точки интеграции и шаблоны WorldGuard.
## Команды

```text
/tdesign dark [игрок]
/theme colorful
/tstyle dark
/fundesign reload
/fundesign grant title:noob Player1
/fundesign revoke title:noob Player1
/fundesign set color:smoke Player1 prefix
/fundesign set color:smoke Player1 title
/fundesign set sound:bell1 Player2 on_join
/fundesign set effect:orbit Player2 on_kill
/fundesign reset sound Player2 on_join
/fundesign reset title Player1
```

Команды принимают UUID или известный серверу либо LuckPerms ник. Без аргументов /theme выводит список бесплатных тем. Право смены чужой темы — fundesign.theme.others. Для /fundesign требуется fundesign.admin.

Типы — prefix, title, bracket, color, medal, sound, effect, elytra, card. Цвет открывается один раз. Для set и reset без указания слота цвета выбирается prefix. У звуков и частиц укажите один из on_join, on_quit, on_kill, on_death, on_teleport, on_respawn, on_world_change. Поле allowed_triggers ограничивает список для конкретного элемента.

grant и set дают постоянное владение. revoke отзывает постоянную выдачу и снимает элемент во всех слотах. Независимый временный доступ задаётся правом LuckPerms вида fundesign.color.smoke. Префикс выбирается по основной группе, доступны также группы меньшего веса. Если ID отличается от группы LuckPerms, укажите group в prefixes/privileges.yml.

## Конфигурация

Каждая папка содержит YAML-файлы с общим разделом по имени папки. ID внутри типа уникальны. Поле cost используется только для информации. Медали выдаются через API. Поле title у медали даёт постоянный титул при получении, например `title: noob`. descriptions.target задаёт цель, descriptions.targets задаёт уровни. При уровнях без отдельной цели медаль выдаётся на первом уровне.

Для анимаций реализованы divine_pillar, nova, orbit. Формулы находятся в AnimationDesign.

Команда reload обновляет каталог и темы. При ошибке загрузки исправьте YAML по сообщению консоли. Смена подключения к базе требует перезапуска. Данные профилей хранятся по UUID. Redis и межсерверная рассылка изменений не используются.

## Темы в других плагинах

Добавьте FunLibrary в depend, скомпилируйте плагин с обновлённым JAR. Передавайте получателя, чтобы выбор цвета зависел от его темы.

```kotlin
import su.funtime.library.extension.component

player.sendMessage("<primary>Привет, <secondary><user>!".component(player, "user" to player.name))
player.sendMessage("<alt:secondary:#FFAD21>Сообщение".component(player))
player.sendMessage("<alt:gradient:#ff0000:#ff6600:primary>Привет!".component(player))
```

Тема default использует явно заданный цвет или градиент в alt. Остальные темы используют именованный цвет. Палитры в themes.yml принимают HEX и строки вида `<gradient:#FF0000:#FF6600>`. Пропущенные цвета наследуются от default. Обычный MiniMessage без получателя не знает его тему. Для своего парсера передайте FunDesignAPI.getResolver(player) в deserialize.

## API и PlaceholderAPI

```kotlin
import su.funtime.design.api.FunDesignAPI

FunDesignAPI.grant(uuid, "card:skulls")
FunDesignAPI.set(uuid, "color:smoke", "title")
FunDesignAPI.addMedalProgress(uuid, "velikiy", 1L)
FunDesignAPI.profile(uuid).thenAccept { profile -> println(profile.owned) }
```

Операции с профилями возвращают CompletableFuture. Не блокируйте серверный поток ожиданием результата. События DesignReceivedEvent, DesignRemovedEvent, DesignAppliedEvent и ThemeAppliedEvent вызываются после сохранения. При сбросе ключ в DesignAppliedEvent равен null.

| Плейсхолдер | Значение |
|---|---|
| %design_prefix% | Название префикса без цвета |
| %design_title% | Название титула без цвета |
| %design_prefcolor% | Псевдоним %design_color_prefix% для TAB |
| %design_titlecolor% | Псевдоним %design_color_title% |
| %design_color_prefix% | Открывающий тег MiniMessage |
| %design_color_title% | Открывающий тег MiniMessage |
| %design_openbracket% | Левая скобка |
| %design_closebracket% | Правая скобка |
| %design_card% | Строка symbol выбранной обложки |

Плейсхолдеры используют кеш онлайн-игроков. Чтобы применить цвет из PlaceholderAPI, потребитель должен интерпретировать полученную разметку как MiniMessage. Ник, оформление чата и таба остаются в ведении соответствующих плагинов.

