# Visualizer
Visualizer is a real time application that takes the input sound from the pc and processed it through an FFT in order to display a spectrum representation of the sound.

## Requirements
Install JDK 27 and make sure both `java -version` and `javac -version` report 27.
The Gradle wrapper downloads Gradle 9.9.4. The build resolves JavaFX 27.0.1.1 automatically.

## Audio Setup
1. Right click on windows volume icon from the app tray and select sounds
2. Click on the recording tab
3. Set "Stereo Mix" as the default device

## Optional Audio Setup
If you do not have a "Stereo Mix" device you will have to use "Virtual Cable"
1. Download and install "Virtual Cable" from here: https://www.vb-audio.com/Cable/index.htm
2. Set "CABLE Input" as the default device for playback
3. Set "CABLE Output" as the default device for recording
4. Open the properties window for "CABLE Output"
5. Click on the "Listen" tab
6. Enable the "Listen to this device" feature
7. Select the audio device that you want as the playback device. (ex: "Realtek High Definition Audio")
8. Apply and close

## Build
From the repository root on Windows, run `.\gradlew.bat clean build`.
On Linux or macOS, run `sh gradlew clean build`.

## Run
For direct launch with `java -jar`, download the JavaFX 27.0.1.1 SDK for your
platform and set `JAVAFX_HOME` to its root directory. Music mood recognition uses
`python` from PATH. Activate your Python environment before starting Java.
Run the following command from the repository root in PowerShell.

```powershell
java --module-path "$env:JAVAFX_HOME/lib" --add-modules "javafx.controls,javafx.fxml" "--enable-native-access=javafx.graphics,ALL-UNNAMED" "-Djava.library.path=./dll" -jar spectrum/build/libs/spectrum.jar
```
