# Pico W stream sender

The existing constructors and `start()` still send the height or mood spectrum on TCP 81. Use `sender.useRgb(source)` to switch to a supplier of 852 bytes in strip order (284 R,G,B triples). Return null to skip a tick. The supplier runs on the sender thread and should return the latest complete frame promptly. `sender.useSpectrum()` resumes legacy output without stopping the stream. Neither selection changes CoreConfig. The source is independent of the effect index.

Before the first RGB frame on each connection, the sender writes `00 01 FC` and expects `00 04 02 valid hi lo`. Firmware without RGB support closes the socket. A failed probe triggers the connection failure callback and retry delay. It never sends RGB on an unverified connection. A sender using only the two original modes sends no probe.

RGB packets start with `03 57 02 hi lo`, followed by the triples. The frame number starts at zero, wraps at 65536 and continues across reconnects within a sender instance. The optional blocking call `lastProcessedRgb()` repeats the query and returns the last completed RGB sequence on this connection or -1 before RGB. Use it sparingly off the UI thread. It measures completion of the buffer write. There is no per-frame acknowledgement. Only `00 01 FE` on TCP 81 exits visualization. Closing a connection leaves the last frame on the strip.

The desktop and Android apps call `startVisualization()` to render the selected mode and transmit it. `startPreview()` runs only the rendering clock. Choose one start method per instance and stop it with `stopAndReport()`. The UI reads `preview()` independently of socket retries. The value is null before the first FFT frame. For legacy packets the preview decodes the quantized HSV values before hardware gamma correction. For Harmonic Spectrum it shows the generated RGB bytes.

## Console check

Start the TCP emulator with the stage 2 firmware. From the visualizer root on the Pi, use the JDK 25 launcher after compilation. The example sends 310 dim frames and requests explicit exit. Use an idle emulator because the check takes over its display.

```sh
./gradlew --max-workers=2 build
/usr/lib/jvm/java-25-openjdk-arm64/bin/java -cp led-data-sender/build/classes/java/main:core/build/classes/java/main led-data-sender/tools/RgbStreamCheck.java 127.0.0.1 10081 310
```

The check queries the last processed sequence every 300 frames and at the end. Reply time includes the network round trip and the diagnostic read. The existing 33 ms timer corresponds to approximately 30.30 source frames per second.
