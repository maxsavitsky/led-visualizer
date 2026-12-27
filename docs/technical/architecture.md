# От аудиовхода до RGB

[Технический указатель](README.md)

Рабочая версия — core и data-sender 1.2.0. Один и тот же движок используется в Windows v2.0 и Android v1.3.0. Границу между приложением и библиотекой удобно проследить по одному кадру.

```mermaid
flowchart TD
    W["Windows · ASIO LINK PRO"] --> T["TarsosCoreAudioEngine"]
    A["Android · захват медиазвука"] --> T
    T --> F["FFT и октавные полосы"]
    F --> B["BeatDetector"]
    F --> H["FFTTimeFilter и BarsHeightCalculator"]
    H --> S["Последний список FrequencyBar"]
    S --> R["StripRenderer"]
    B --> R
    C["CoreConfig и библиотеки палитр"] --> R
    R --> P["StripFrame"]
    P --> V["Превью"]
    P --> D["LedDataSenderService"]
    D --> L["Pico W · TCP 81"]
```

## Границы ответственности

| Модуль | Вход | Результат |
|---|---|---|
| spectrum, Java 25 | Windows-аудиопоток, JavaFX, при необходимости цвет от Python | Параметры, источник PCM, график и превью |
| core, Java 21 | PCM и настройки либо готовые полосы в дБ | Частоты и высоты, событие удара, цветной кадр |
| led-data-sender, Java 21 | Последний готовый кадр либо внешний источник RGB | Двоичные сообщения, контроль соединения и штатный выход |

В Windows поток от ASIO LINK PRO принимается на TCP 13485. Вариант с первым аргументом true принимает сырой PCM на 13486. Удаление служебных байтов выполняется в адаптере Windows. Разбор зависит от границ чтений TCP, поэтому при диагностике сдвига звука сначала проверяют входной адаптер. Android передаёт разрешённый медиазвук через собственный адаптер. JavaFX и Python приложению на телефоне не требуются.

## Три независимых момента времени

1. **Аудио.** На каждом шаге FFT сервис сначала передаёт полосы детектору, затем фильтрует их и публикует новый список через volatile-поле. Время удара фиксируется по монотонным часам. Список и последнее событие читаются раздельно.
2. **Рендеринг.** По часам отрисовки выбираются актуальные данные. Между аудиоокнами спектр может повториться, а возраст волны продолжает расти. Новый объект списка обновляет время получения звука. После 150 мс без обновления спектр перестаёт подпитывать эффекты.
3. **Сеть.** Отправитель берёт последний доступный результат. Пока запись в сокет занята, промежуточные кадры превью могут смениться. Номер сетевого кадра нельзя использовать для подсчёта пропусков FFT.

StripFrame содержит массив цвета, признаки тишины, данные палитры, BPM, уверенность и показание перегрузки. У режимов 0 и 1 дополнительно есть пакет спектра. Метод rgb() возвращает копию массива. Превью отражает расчёт клиента, подтверждение обработки на плате требует отдельного запроса.

## Жизненный цикл

Состояние привязано к экземпляру рендера. В одиночном режиме работают одни часы фона или набор фронтов. В Fusion у каждого идентификатора слоя свой StripRenderer. Изменение порядка сохраняет историю, отключение освобождает экземпляр, замена эффекта создаёт новый. Auto DJ на время перехода удерживает два независимых FusionRenderer.

При отладке сравнивайте последовательно [полосы и время удара](audio-processing.md), [цвет кадра](rendering.md), [результат Fusion](blending.md) и [статус TCP](protocol.md). Пример задержки в одном звене нельзя переносить на весь тракт.
## Где проверить

Реализация — [TarsosCoreAudioEngine](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/audio/TarsosCoreAudioEngine.java), [FrequencyBarsFFTService](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/service/FrequencyBarsFFTService.java), [StripRenderer](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/strip/StripRenderer.java), [StripFrame](../../core/src/main/java/com/lazydash/audio/visualizer/spectrum/core/strip/StripFrame.java), [LedDataSenderService](../../led-data-sender/src/main/java/com/maxsavitsky/visualizer/datasender/LedDataSenderService.java), [SpectralView](../../spectrum/src/main/java/com/lazydash/audio/visualizer/spectrum/ui/code/spectral/SpectralView.java).

Контрольные сценарии — [EffectChartTest](../../core/src/test/java/com/lazydash/audio/visualizer/spectrum/core/strip/EffectChartTest.java), [LedDataSenderTest](../../led-data-sender/src/test/java/com/maxsavitsky/visualizer/datasender/LedDataSenderTest.java).
