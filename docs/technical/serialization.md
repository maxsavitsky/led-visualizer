# Настройки и перенос данных

[Технический указатель](README.md)

## Где хранится состояние

В Windows свойства сохраняются в application.properties рабочего каталога. Android использует локальные настройки. CoreConfig содержит значения активного процесса, включая сериализованные строки. Редактор Fusion меняет рабочую копию и публикует целую строку конфигурации. Это позволяет читать её на потоке рендеринга без обхода элементов управления.

| Представление | Назначение |
|---|---|
| fusionLayers | Текущая комбинация, поля разделены запятыми, слои — точкой с запятой |
| presetLibrary | Пользовательские пресеты в виде отдельных JSON по строкам. Встроенная коллекция создаётся программно |
| activePreset и fusionBackup | Имя активного пресета и сохранённая рабочая комбинация для возврата к Fusion |
| automation | Локальные настройки Auto DJ с версией 1 и разделителем вертикальной чертой |

В локальном формате Fusion с префиксом `v3:` сначала идут mode, enabled, intensity, blend, palette, id, target, minimum, contrast, smoothing. Затем следуют значения LayerOptions.Key в порядке объявления. При изменении порядка ключей нужно предусмотреть миграцию. Повреждённая конфигурация может привести к восстановлению настроек по умолчанию. Наружу передаётся именованный JSON.

## Палитра led-palette

UTF-8, версия 1, максимум 16 КиБ. От 1 до 16 точек, позиции строго возрастают в диапазоне 0…1. Цвет задаётся шестью цифрами sRGB. Имя длиной до 64 кодовых единиц UTF-16 после удаления крайних пробелов не должно быть пустым. Управляющие символы и вертикальная черта запрещены.

```json
{
  "type": "led-palette",
  "version": 1,
  "name": "Два берега",
  "stops": [
    {"position": 0.0, "color": "#101045"},
    {"position": 1.0, "color": "#FF8844"}
  ]
}
```

[Реальный пример](../examples/palettes/polar-night.json). При импорте палитры редактор открывает копию. Автосмена, схема настроения и захват не входят в файл.

## Композиция led-fusion

UTF-8, версия 1, максимум 64 КиБ. Полный пример — [Aurora Wake](../examples/presets/aurora-wake.json). В корне присутствуют type, version, name, silence, fallback, layers и palettes. Silence имеет значения 0, 1, 2 для темноты, слабого фона и волн.

- В palettes первый объект задаёт общую палитру. Fallback — индекс в этом массиве. Значение palette=−1 у слоя означает Shared, остальные значения ссылаются на палитры файла. Индексы локальной библиотеки другого устройства не переносятся.
- В layers от 1 до 12 записей. id уникален в пределах композиции. mode допускает 2–7 и 10–16. Коды Fusion и Auto DJ вложить в слой нельзя.
- В слое обязательны id, mode, enabled, intensity, blend, target, minimum, contrast, smoothing, palette и options. В options хранятся все именованные ключи, в том числе скрытые для данного эффекта. Разрешение ссылок target выполняется после чтения всех строк. Ссылка маски ведёт на обычную строку либо на STACK.
- Импорт проверяет версию, типы, диапазоны и повторяющиеся поля. Одинаковые градиенты могут переиспользоваться. Конфликт имён разрешается добавлением номера. Передача файла не активирует расписание отправителя и не изменяет настройки захвата.

Для проверки переноса сравнивайте порядок и параметры слоёв, координаты точек, разрешённые ссылки масок и цвета после повторного открытия. Числа локальных индексов палитр на устройствах могут различаться.
## Где проверить

Реализация — [CoreConfig](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/CoreConfig.java), [FusionSettings](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/strip/FusionSettings.java), [LayerOptions](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/strip/LayerOptions.java), [PaletteFile](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/strip/PaletteFile.java), [PresetFile](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/strip/PresetFile.java), [PresetBook](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/strip/PresetBook.java), [PresetCollection](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/strip/PresetCollection.java), [AutoSettings](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/strip/AutoSettings.java).

Контрольные сценарии — [PaletteFileTest](../../core/src/test/java/com/lazydash/audio/visualizer/spectrum/core/strip/PaletteFileTest.java), [PresetTest](../../core/src/test/java/com/lazydash/audio/visualizer/spectrum/core/strip/PresetTest.java), [FusionTest](../../core/src/test/java/com/lazydash/audio/visualizer/spectrum/core/strip/FusionTest.java).
