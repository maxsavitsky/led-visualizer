package com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.settings;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.FusionSettings;
import com.lazydash.audio.visualizer.spectrum.core.strip.PaletteBook;
import com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer;
import com.lazydash.audio.visualizer.spectrum.core.strip.RotationSettings;
import com.lazydash.audio.visualizer.spectrum.system.config.WindowProperty;
import com.lazydash.audio.visualizer.spectrum.core.strip.MoodPalette;
import com.lazydash.audio.visualizer.spectrum.core.strip.ColorGradient;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import com.lazydash.audio.visualizer.spectrum.core.strip.PaletteFile;
import com.lazydash.audio.visualizer.spectrum.core.strip.SoftClip;
import com.lazydash.audio.visualizer.spectrum.core.strip.WaveType;
import com.lazydash.audio.visualizer.spectrum.core.strip.WaveStyle;
import javafx.stage.FileChooser;
import com.lazydash.audio.visualizer.spectrum.core.strip.AutoPlayer;
import com.lazydash.audio.visualizer.spectrum.core.strip.PresetBook;
import com.lazydash.audio.visualizer.spectrum.core.strip.PresetFile;
import java.io.IOException;
import java.nio.file.Files;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.paint.Color;

public class SpectralColorController {
    public Button fusion;
    public javafx.scene.layout.HBox fusionTools;
    public MenuButton presetMenu;
    public MenuItem updatePreset, renamePreset, deletePreset;
    private final PresetBook presets = new PresetBook();
    private boolean loadingModes;
    private static final int FIRST_PRESET = StripRenderer.AUTO+1;
    public javafx.scene.layout.VBox autoTools;
    public Label autoStatus;
    public void configureAuto() { AutoDialog.show(autoTools.getScene().getWindow(),presets); }
    public void nextAuto() { AutoPlayer.next(); }

    private void refreshModes() {
        loadingModes=true;
        try {
            barsColor.getItems().remove(FIRST_PRESET,barsColor.getItems().size());
            barsColor.getItems().addAll(presets.names());
            barsColor.getSelectionModel().select(presets.active()<0 ? StripRenderer.FUSION : FIRST_PRESET+presets.active());
        } finally {
            loadingModes=false;
        }
        showPreset();
    }

    private void showPreset() {
        silence.getSelectionModel().select(CoreConfig.harmonicSilence);
        WindowProperty.paletteIndex.set(-1);
        refresh(selectedPalette());
        loadClip();
        showRhythm();
        chart.getSelectionModel().select(CoreConfig.effectChart() ? 1 : 0);
    }

    private void namePreset(boolean rename) {
        var dialog=new TextInputDialog(rename ? presets.title() : presets.unique(presets.title()));
        dialog.initOwner(fusion.getScene().getWindow());
        dialog.setTitle(rename ? "Rename preset" : "Save as new preset");
        dialog.setHeaderText("Preset name");
        dialog.showAndWait().ifPresent(name -> {
            try {
                if (rename) presets.rename(name);
                else presets.saveAs(name);
                refreshModes();
            } catch (IllegalArgumentException ex) {
                fileError("Choose a unique name of 1–64 characters without vertical bars.");
            }
        });
    }

    public void copyPreset() { namePreset(false); }
    public void renameCurrent() { namePreset(true); }
    public void savePreset() { presets.update(); }
    public void deleteCurrent() {
        var confirm=new Alert(Alert.AlertType.CONFIRMATION,"Delete “"+presets.title()+"”?");
        confirm.initOwner(fusion.getScene().getWindow());
        if (confirm.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK) {
            presets.delete();
            refreshModes();
        }
    }

    public void importPreset() {
        var file=chooser("Import Fusion preset").showOpenDialog(fusion.getScene().getWindow());
        if (file==null) return;
        try (var in=Files.newInputStream(file.toPath())) {
            presets.importFile(PresetFile.read(in));
            refreshModes();
        } catch (IOException | SecurityException ex) {
            fileError("Choose a valid version 1 Fusion JSON file up to 64 KiB.");
        }
    }

    public void exportPreset() {
        var snapshot=PresetFile.capture(presets.title());
        var dialog=chooser("Export Fusion preset");
        dialog.setInitialFileName(snapshot.fileName());
        var file=dialog.showSaveDialog(fusion.getScene().getWindow());
        if (file==null) return;
        try { Files.write(file.toPath(),snapshot.encode()); }
        catch (IOException | SecurityException ex) { fileError("Cannot write the Fusion preset."); }
    }


    public void editFusion() {
        FusionDialog.show(fusion.getScene().getWindow());
    }

    public ComboBox<String> barsColor, chart, preview, silence, direction;
    public ComboBox<String> palette, mood;
    public Label paletteLabel, moodStatus;
    public Canvas moodSample;
    private final ChangeListener<ColorGradient> moodChanged = (obs, old, next) -> drawPalette();

    private boolean usingMood() { return MoodPalette.enabled(CoreConfig.moodScheme); }

    private int selectedPalette() {
        return usingMood() ? CoreConfig.moodFallback : CoreConfig.harmonicPalette;
    }
    public Button editPalette, deletePalette, rotation;
    public CheckBox showWindowCheckBox, invert;
    public GridPane harmonic, gradient;
    public Slider radius, gain, threshold, strength;
    public GridPane compression, rhythm;
    public ComboBox<String> beatReaction, beatDirection;
    public Label beatLabel, tempo, sensitivityText, strengthText, decayText;
    public Slider beatSensitivity, beatStrength, beatDecay;
    public Canvas origin;

    private void drawOrigin() {
        var g = origin.getGraphicsContext2D();
        g.setFill(Color.web("#171927"));
        g.fillRect(0,0,220,142);
        var room = new com.lazydash.audio.visualizer.spectrum.core.strip.StripLayout(200, 125, true);
        g.setFill(Color.AQUAMARINE);
        for (int i=0; i<CoreConfig.MAX_LED_COUNT; i++)
            g.fillRect(9+room.x(i), 8+room.y(i), 2, 2);
        g.setFill(Color.ORANGE);
        g.fillOval(5+(CoreConfig.multipleWaves() ? CoreConfig.multiX : CoreConfig.beatX)*2, 4+(CoreConfig.multipleWaves() ? CoreConfig.multiY : CoreConfig.beatY)*1.25, 10, 10);
    }

    private void setOrigin(double x, double y) {
        int px = Math.max(0, Math.min(100,(int)Math.round((x-10)/2)));
        int py = Math.max(0, Math.min(100,(int)Math.round((y-9)/1.25)));
        if (CoreConfig.multipleWaves()) {
            CoreConfig.multiX = px;
            CoreConfig.multiY = py;
        } else {
            CoreConfig.beatX = px;
            CoreConfig.beatY = py;
        }
        drawOrigin();
    }

    public GridPane waveSettings;
    public ComboBox<String> waveType, waveSpeed, waveSync, waveStride;
    public Slider waveTravel, waveLife, waveWidth;
    public Label waveTypeLabel, waveSpeedLabel, waveSyncLabel, waveStrideLabel,
            waveTravelLabel, waveLifeLabel, waveWidthLabel, waveTravelValue, waveLifeValue, waveWidthValue;

    public Slider shockFlash, rippleCount, rippleIntervalMs;
    public Label shockFlashLabel, shockFlashValue, rippleCountLabel, rippleCountValue,
            rippleIntervalMsLabel, rippleIntervalMsValue;

    private void loadWaveControls() {
        waveSpeed.getSelectionModel().select(valid(waveSpeed, CoreConfig.waveSpeed));
        waveSync.getSelectionModel().select(valid(waveSync, CoreConfig.waveSync));
        waveStride.getSelectionModel().select(valid(waveStride, CoreConfig.waveStride));
        waveTravel.setValue(CoreConfig.waveTravelMs/100.0);
        waveLife.setValue(CoreConfig.waveLifeMs/100.0);
        waveWidth.setValue(CoreConfig.waveWidth);
    }

    private void initWaves() {
        waveSettings.managedProperty().bind(waveSettings.visibleProperty());
        for (var node : waveSettings.getChildren()) node.managedProperty().bind(node.visibleProperty());
        waveType.getItems().addAll("Classic", "Multiple Waves", "Shockwave", "Pulse", "Ripple");
        waveType.getSelectionModel().select(valid(waveType, CoreConfig.waveType));
        waveType.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> {
            WaveProfiles.select(b.intValue());
            loadClip();
            loadWaveControls();
            showRhythm();
        });
        waveSpeed.getItems().addAll("Manual", "BPM Sync");
        waveSpeed.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> {
            CoreConfig.waveSpeed = b.intValue();
            showRhythm();
        });
        waveSync.getItems().addAll("½", "1", "2", "4", "8");
        waveSync.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> {
            CoreConfig.waveSync = b.intValue();
        });
        waveStride.getItems().addAll("Every beat", "Every 2nd beat", "Every 3rd beat", "Every 4th beat", "Every 8th beat");
        waveStride.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> {
            CoreConfig.waveStride = b.intValue();
        });
        waveTravelValue.textProperty().bind(waveTravel.valueProperty().divide(10.0).asString("%.1f s"));
        waveTravel.valueProperty().addListener((o,a,b) -> CoreConfig.waveTravelMs = (int)Math.round(b.doubleValue())*100);
        waveLifeValue.textProperty().bind(waveLife.valueProperty().divide(10.0).asString("%.1f s"));
        waveLife.valueProperty().addListener((o,a,b) -> CoreConfig.waveLifeMs = (int)Math.round(b.doubleValue())*100);
        waveWidthValue.textProperty().bind(waveWidth.valueProperty().asString("%.0f%%"));
        waveWidth.valueProperty().addListener((o,a,b) -> CoreConfig.waveWidth = (int)Math.round(b.doubleValue()));
        shockFlash.setValue(CoreConfig.shockFlash);
        shockFlashValue.textProperty().bind(shockFlash.valueProperty().asString("%.0f%%"));
        shockFlash.valueProperty().addListener((o,a,b) -> CoreConfig.shockFlash = (int)Math.round(b.doubleValue()));
        rippleCount.setValue(CoreConfig.rippleCount);
        rippleCountValue.textProperty().bind(rippleCount.valueProperty().asString("%.0f"));
        rippleCount.valueProperty().addListener((o,a,b) -> CoreConfig.rippleCount = (int)Math.round(b.doubleValue()));
        rippleIntervalMs.setValue(CoreConfig.rippleIntervalMs);
        rippleIntervalMsValue.textProperty().bind(rippleIntervalMs.valueProperty().asString("%.0f ms"));
        rippleIntervalMs.valueProperty().addListener((o,a,b) -> CoreConfig.rippleIntervalMs = (int)Math.round(b.doubleValue()));
        loadWaveControls();
    }

    private void showRhythm() {
        int mode = CoreConfig.barsColorMode;
        boolean waves = mode == StripRenderer.BEAT_WAVES;
        boolean multi = CoreConfig.multipleWaves();
        waveSettings.setVisible(waves);
        for (var node : waveSettings.getChildren())
            node.setVisible(multi || node == waveType || node == waveTypeLabel);
        boolean pulse = multi && CoreConfig.waveType == WaveType.PULSE;
        boolean moving = multi && !pulse;
        boolean ripple = multi && CoreConfig.waveType == WaveType.RIPPLE;
        boolean shock = multi && CoreConfig.waveType == WaveType.SHOCKWAVE;
        for (var node : new javafx.scene.Node[]{shockFlash,shockFlashLabel,shockFlashValue})
            node.setVisible(shock);
        for (var node : new javafx.scene.Node[]{rippleCount,rippleCountLabel,rippleCountValue,
                rippleIntervalMs,rippleIntervalMsLabel,rippleIntervalMsValue}) node.setVisible(ripple);
        for (var node : new javafx.scene.Node[]{waveSpeed,waveSpeedLabel,waveWidth,waveWidthLabel,waveWidthValue})
            node.setVisible(moving);
        boolean synced = moving && CoreConfig.waveSpeed == 1;
        waveSync.setVisible(synced);
        waveSyncLabel.setVisible(synced);
        waveTravel.setVisible(moving && !synced);
        waveTravelLabel.setVisible(waveTravel.isVisible());
        waveTravelValue.setVisible(waveTravel.isVisible());
        int direction = multi ? CoreConfig.multiDirection : CoreConfig.beatDirection;
        beatDirection.getSelectionModel().select(valid(beatDirection, direction));
        beatSensitivity.setValue(multi ? CoreConfig.multiSensitivity : CoreConfig.beatSensitivity);
        beatStrength.setValue(multi ? CoreConfig.multiStrength : CoreConfig.beatStrength);
        beatDecay.setValue(multi ? CoreConfig.multiDecay : CoreConfig.beatDecay);
        rhythm.setVisible(StripRenderer.rgbMode(mode) && mode < StripRenderer.FUSION);
        beatLabel.setText(waves ? "Wave direction" : "Beat reaction");
        beatReaction.setVisible(!waves);
        beatDirection.setVisible(waves && !pulse);
        beatLabel.setVisible(!pulse);
        if (!waves) beatReaction.getSelectionModel().select(CoreConfig.beatReaction(mode));
        origin.setVisible(waves && !pulse && direction == 6);
        if (origin.isVisible()) drawOrigin();
    }

    private void initRhythm() {
        rhythm.managedProperty().bind(rhythm.visibleProperty());
        beatLabel.managedProperty().bind(beatLabel.visibleProperty());
        origin.managedProperty().bind(origin.visibleProperty());
        beatReaction.managedProperty().bind(beatReaction.visibleProperty());
        beatDirection.managedProperty().bind(beatDirection.visibleProperty());
        tempo.textProperty().bind(WindowProperty.tempo);
        beatReaction.getItems().addAll("Off","Brightness","Palette shift","Both");
        beatDirection.getItems().addAll("Start to end","End to start","From center","To center",
                "Random origin","Room center","Point in room");
        beatDirection.getSelectionModel().select(valid(beatDirection, CoreConfig.beatDirection));
        beatDirection.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> {
            if (CoreConfig.multipleWaves()) CoreConfig.multiDirection = b.intValue();
            else CoreConfig.beatDirection = b.intValue();
            showRhythm();
        });
        beatReaction.getSelectionModel().selectedIndexProperty().addListener((o,a,b) ->
                CoreConfig.setBeatReaction(CoreConfig.barsColorMode, b.intValue()));
        origin.setOnMousePressed(e -> setOrigin(e.getX(),e.getY()));
        origin.setOnMouseDragged(e -> setOrigin(e.getX(),e.getY()));
        sensitivityText.textProperty().bind(beatSensitivity.valueProperty().asString("%.0f%%"));
        beatSensitivity.valueProperty().addListener((o,a,b) -> {
            int value = (int)Math.round(b.doubleValue());
            if (CoreConfig.multipleWaves()) CoreConfig.multiSensitivity = value;
            else CoreConfig.beatSensitivity = value;
        });
        strengthText.textProperty().bind(beatStrength.valueProperty().asString("%.0f%%"));
        beatStrength.valueProperty().addListener((o,a,b) -> {
            int value = (int)Math.round(b.doubleValue());
            if (CoreConfig.multipleWaves()) CoreConfig.multiStrength = value;
            else CoreConfig.beatStrength = value;
        });
        decayText.textProperty().bind(beatDecay.valueProperty().asString("%.0f%%"));
        beatDecay.valueProperty().addListener((o,a,b) -> {
            int value = (int)Math.round(b.doubleValue());
            if (CoreConfig.multipleWaves()) CoreConfig.multiDecay = value;
            else CoreConfig.beatDecay = value;
        });
        showRhythm();
    }

    public GridPane waveStyle;
    public ComboBox<String> waveColor, waveBlend;
    public Slider fixedPosition, waveResponse;
    public Label fixedLabel, responseValue, blendLabel;
    public Canvas fixedSample;

    private void initStyle() {
        waveStyle.managedProperty().bind(waveStyle.visibleProperty());
        for (var node : waveStyle.getChildren()) node.managedProperty().bind(node.visibleProperty());
        waveBlend.getItems().addAll("Screen","Add","Lighten");
        waveColor.getItems().addAll("Position","Fixed","Random per beat","Beat strength","Sequence");
        waveBlend.valueProperty().addListener((o,a,b) -> saveStyle());
        waveColor.valueProperty().addListener((o,a,b) -> {
            boolean fixed = waveColor.getSelectionModel().getSelectedIndex() == WaveStyle.FIXED;
            fixedLabel.setVisible(fixed);
            fixedPosition.setVisible(fixed);
            fixedSample.setVisible(fixed);
            saveStyle();
            drawFixed();
        });
        fixedPosition.valueProperty().addListener((o,a,b) -> {
            saveStyle();
            drawFixed();
        });
        waveResponse.valueProperty().addListener((o,a,b) -> saveStyle());
        responseValue.textProperty().bind(waveResponse.valueProperty().asString("%.0f%%"));
    }

    private void drawFixed() {
        if (!waveStyle.isVisible() || !fixedSample.isVisible()) return;
        var colors = usingMood() ? WindowProperty.moodColors.get() : null;
        if (colors == null) colors = PaletteBook.current().get(palette.getSelectionModel().getSelectedIndex());
        int rgb = colors.color(Math.round(fixedPosition.getValue())/100.0,1);
        var g = fixedSample.getGraphicsContext2D();
        g.setFill(Color.rgb(rgb>>16,(rgb>>8)&255,rgb&255));
        g.fillRoundRect(0,0,38,20,6,6);
    }

    private void saveStyle() {
        if (loadingClip) return;
        var clip = new SoftClip((int)Math.round(gain.getValue()),(int)Math.round(threshold.getValue()),
                (int)Math.round(strength.getValue()));
        if (CoreConfig.barsColorMode == StripRenderer.BEAT_WAVES) {
            new WaveStyle(waveBlend.getSelectionModel().getSelectedIndex(),
                    waveColor.getSelectionModel().getSelectedIndex(), (int)Math.round(fixedPosition.getValue()),
                    (int)Math.round(waveResponse.getValue()),clip).save(CoreConfig.waveType);
        } else clip.save(CoreConfig.barsColorMode);
    }

    public Label gainValue, thresholdValue, strengthValue, overLimit;
    private boolean loadingClip;

    private void loadClip() {
        int mode = CoreConfig.barsColorMode;
        boolean waves = mode == StripRenderer.BEAT_WAVES;
        waveStyle.setVisible(waves);
        compression.setVisible(waves || StripRenderer.ambient(mode));
        WindowProperty.overLimitTenths.set(0);
        if (!compression.isVisible()) return;
        loadingClip = true;
        SoftClip settings;
        if (waves) {
            var style = WaveStyle.parse(WaveStyle.settings(CoreConfig.waveType));
            boolean overlap = CoreConfig.waveType != WaveType.CLASSIC;
            waveBlend.setVisible(overlap);
            blendLabel.setVisible(overlap);
            waveBlend.getSelectionModel().select(style.blend);
            waveColor.getSelectionModel().select(style.color);
            fixedPosition.setValue(style.fixed);
            waveResponse.setValue(style.response);
            settings = style.clip;
            drawFixed();
        } else settings = SoftClip.parse(SoftClip.settings(mode));
        gain.setValue(settings.gain());
        threshold.setValue(settings.threshold());
        strength.setValue(settings.strength());
        loadingClip = false;
    }

    private void bindClip(Slider slider, Label value) {
        value.textProperty().bind(slider.valueProperty().asString("%.0f%%"));
        slider.valueProperty().addListener((o,a,b) -> saveStyle());
    }
    public Label radiusText, radiusLabel;
    public Canvas swatch;

    private final ChangeListener<Number> paletteChanged = (obs, old, next) -> display(next.intValue());
    private boolean syncing;

    private void display(int index) {
        if (usingMood() || index < 0 || index >= palette.getItems().size() || palette.isShowing()
                || index == palette.getSelectionModel().getSelectedIndex()) return;
        syncing = true;
        try {
            palette.getSelectionModel().select(index);
            drawPalette();
        } finally {
            syncing = false;
        }
    }

    public void initialize() {
        barsColor.getItems().addAll("Bars' height", "Music mood", "Harmonic Spectrum", "Frequency Gradient", "Aurora", "Cinematic", "Fluid", "Beat Waves", "Fusion", "Auto DJ");
        autoTools.managedProperty().bind(autoTools.visibleProperty());
        autoStatus.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(() -> {
            var status=WindowProperty.autoStatus.get();
            if (status==null) return "Waiting for audio";
            return status.preset()+"   ·   "+AutoDialog.STATES[status.state()]+"   ·   Energy "+status.energy()+"%   ·   "
                    +(status.bpm()==0 ? "—" : status.bpm())+" BPM"+
                    (status.progress()<100 ? "   ·   Fade "+status.progress()+"%" : "");
        },WindowProperty.autoStatus));
        if (CoreConfig.barsColorMode==StripRenderer.AUTO) AutoPlayer.prepare(presets);
        barsColor.getItems().addAll(presets.names());
        fusionTools.managedProperty().bind(fusionTools.visibleProperty());
        fusionTools.visibleProperty().bind(fusion.visibleProperty());
        direction.getItems().addAll("Start to end", "Center to edges", "Edges to center");
        direction.getSelectionModel().select(valid(direction, CoreConfig.gradientDirection));
        invert.setSelected(CoreConfig.gradientInverted);
        gradient.managedProperty().bind(gradient.visibleProperty());
        chart.getItems().addAll("Spectrum", "Effect");
        preview.getItems().addAll("Strip", "Room");
        mood.getItems().addAll("Off", "Monochromatic", "Analogous", "Complementary", "Triadic");
        mood.getSelectionModel().select(valid(mood, CoreConfig.moodScheme));
        moodSample.managedProperty().bind(moodSample.visibleProperty());
        moodStatus.managedProperty().bind(moodStatus.visibleProperty());
        palette.getItems().addAll(PaletteBook.current().names());
        silence.getItems().addAll("Fade to black", "Dim background", "Slow waves");
        barsColor.getSelectionModel().select(CoreConfig.barsColorMode==StripRenderer.FUSION && presets.active()>=0 ?
                FIRST_PRESET+presets.active() : valid(barsColor, CoreConfig.barsColorMode));
        preview.getSelectionModel().select(CoreConfig.roomPreview ? 1 : 0);
        palette.getSelectionModel().select(valid(palette, selectedPalette()));
        silence.getSelectionModel().select(valid(silence, CoreConfig.harmonicSilence));
        radius.setValue(CoreConfig.harmonicRadius);
        showWindowCheckBox.setSelected(CoreConfig.showColorMapWindow);
        rotationLabel();
        harmonic.managedProperty().bind(harmonic.visibleProperty());
        compression.managedProperty().bind(compression.visibleProperty());
        overLimit.textProperty().bind(WindowProperty.overLimitTenths.divide(10.0).asString("%.1f%%"));
        initStyle();
        initWaves();
        initRhythm();
        bindClip(gain, gainValue);
        bindClip(threshold, thresholdValue);
        bindClip(strength, strengthValue);
        loadClip();
        direction.setOnAction(e -> apply());
        invert.setOnAction(e -> apply());
        chart.getSelectionModel().select(CoreConfig.effectChart() ? 1 : 0);
        chart.getSelectionModel().selectedIndexProperty().addListener((o, a, b) ->
                CoreConfig.setEffectChart(b.intValue() == 1));
        barsColor.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> {
            if (loadingModes || b.intValue()<0) return;
            if (b.intValue()==StripRenderer.AUTO) AutoPlayer.prepare(presets);
            if (b.intValue()>=FIRST_PRESET || presets.active()>=0) {
                presets.select(b.intValue()-FIRST_PRESET);
                showPreset();
                return;
            }
            apply();
            loadClip();
            showRhythm();
            chart.getSelectionModel().select(CoreConfig.effectChart() ? 1 : 0);
        });
        preview.setOnAction(e -> apply());
        palette.getSelectionModel().selectedIndexProperty().addListener((o, old, selected) -> {
            int index = selected.intValue();
            if (!syncing && index >= 0) {
                if (usingMood()) CoreConfig.moodFallback = index;
                else PaletteBook.select(index);
                WindowProperty.paletteIndex.set(-1);
                drawPalette();
            }
        });
        mood.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> {
            CoreConfig.moodScheme = b.intValue();
            WindowProperty.paletteIndex.set(-1);
            WindowProperty.moodColors.set(null);
            refresh(selectedPalette());
        });
        WindowProperty.moodColors.addListener(new WeakChangeListener<>(moodChanged));
        WindowProperty.paletteIndex.addListener(new WeakChangeListener<>(paletteChanged));
        palette.setOnHidden(e -> javafx.application.Platform.runLater(() -> display(WindowProperty.paletteIndex.get())));
        display(WindowProperty.paletteIndex.get());
        silence.setOnAction(e -> apply());
        showWindowCheckBox.setOnAction(e -> apply());
        radius.valueProperty().addListener((o, a, b) -> apply());
        apply();
    }

    private int valid(ComboBox<?> box, int index) {
        return index >= 0 && index < box.getItems().size() ? index : 0;
    }

    private void rotationLabel() {
        var settings = RotationSettings.current();
        rotation.setDisable(usingMood());
        paletteLabel.setText(usingMood() ? "Fallback palette" : "Palette");
        rotation.setText(usingMood() ? "Auto · Paused" : settings.enabled ? "Auto · " + settings.interval + " s" : "Auto · Off");
    }

    public void configureRotation() {
        RotationDialog.show(palette.getScene().getWindow());
        rotationLabel();
    }

    private void refresh(int index) {
        rotationLabel();
        syncing = true;
        palette.getItems().setAll(PaletteBook.current().names());
        palette.getSelectionModel().select(valid(palette, index));
        syncing = false;
        apply();
    }

    private FileChooser chooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("LED JSON (*.json)", "*.json"));
        return chooser;
    }

    private void fileError(String message) {
        var alert = new Alert(Alert.AlertType.ERROR, message);
        alert.initOwner(palette.getScene().getWindow());
        alert.showAndWait();
    }

    public void importFile() {
        var owner = palette.getScene().getWindow();
        var source = chooser("Import palette").showOpenDialog(owner);
        if (source == null) return;
        PaletteFile file;
        try (var input = Files.newInputStream(source.toPath())) {
            file = PaletteFile.read(input);
        } catch (PaletteFile.UnsupportedVersion e) {
            fileError("Unsupported palette version. Choose a version 1 file.");
            return;
        } catch (IOException | SecurityException e) {
            fileError("Cannot read this palette. Choose a valid LED palette JSON file up to 16 KiB.");
            return;
        }
        new PaletteEditor(owner, -1, file).show();
        refresh(selectedPalette());
    }

    public void exportFile() {
        var file = PaletteFile.selected(palette.getSelectionModel().getSelectedIndex());
        var dialog = chooser("Export palette");
        dialog.setInitialFileName(file.fileName());
        var target = dialog.showSaveDialog(palette.getScene().getWindow());
        if (target == null) return;
        try {
            Files.write(target.toPath(), file.encode());
        } catch (IOException | SecurityException e) {
            fileError("Cannot save the palette. Check the destination and file permissions.");
        }
    }

    public void create() { open(false, true); }
    public void copy() { open(false, false); }
    public void edit() { open(true, false); }

    private void open(boolean editing, boolean blank) {
        var editor = new PaletteEditor(palette.getScene().getWindow(), palette.getSelectionModel().getSelectedIndex(), editing, blank);
        editor.show();
        refresh(selectedPalette());
    }

    public void delete() {
        int index = palette.getSelectionModel().getSelectedIndex();
        var alert = new Alert(Alert.AlertType.CONFIRMATION, "Delete “" + palette.getValue() + "”?");
        alert.initOwner(palette.getScene().getWindow());
        if (alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK)
            refresh(PaletteBook.current().delete(index));
    }

    private void apply() {
        CoreConfig.harmonicRadius = (int) Math.round(radius.getValue());
        CoreConfig.harmonicSilence = silence.getSelectionModel().getSelectedIndex();
        CoreConfig.roomPreview = preview.getSelectionModel().getSelectedIndex() == 1;
        CoreConfig.showColorMapWindow = showWindowCheckBox.isSelected();
        int selectedMode=barsColor.getSelectionModel().getSelectedIndex();
        CoreConfig.barsColorMode=selectedMode>=FIRST_PRESET ? StripRenderer.FUSION : selectedMode;
        autoTools.setVisible(selectedMode==StripRenderer.AUTO);
        CoreConfig.gradientDirection = direction.getSelectionModel().getSelectedIndex();
        CoreConfig.gradientInverted = invert.isSelected();
        boolean frequency = CoreConfig.barsColorMode == StripRenderer.FREQUENCY;
        gradient.setVisible(frequency);
        harmonic.setVisible(StripRenderer.rgbMode(CoreConfig.barsColorMode) && !autoTools.isVisible());
        boolean mixing = CoreConfig.barsColorMode == StripRenderer.FUSION;
        fusion.setVisible(mixing);
        updatePreset.setDisable(!presets.editable());
        renamePreset.setDisable(!presets.editable());
        deletePreset.setDisable(!presets.editable());
        presetMenu.setText(!mixing || presets.active()<0 ? "Presets" :
                presets.editable() ? "Save / manage" : "Save a copy / import");
        radius.setVisible(!mixing);
        radiusText.setVisible(!mixing);
        radiusLabel.setVisible(!mixing);
        if (mixing && (CoreConfig.fusionLayers==null || !CoreConfig.fusionLayers.startsWith(FusionSettings.VERSION)))
            FusionSettings.current().save();
        radiusText.setText(CoreConfig.harmonicRadius + " LEDs");
        drawPalette();
    }

    private void drawPalette() {
        int index = palette.getSelectionModel().getSelectedIndex();
        editPalette.setDisable(index < PaletteBook.BUILT_INS);
        deletePalette.setDisable(index < PaletteBook.BUILT_INS);
        var colors = PaletteBook.current().get(index);
        paint(swatch, colors);
        drawFixed();
        moodStatus.setVisible(usingMood());
        moodSample.setVisible(usingMood());
        if (usingMood()) {
            var generated = WindowProperty.moodColors.get();
            moodStatus.setText(generated == null ? "Using fallback" : "Python palette");
            paint(moodSample, generated == null ? colors : generated);
        }
    }

    private void paint(Canvas swatch, ColorGradient colors) {
        boolean frequency = CoreConfig.barsColorMode == StripRenderer.FREQUENCY;
        var gc = swatch.getGraphicsContext2D();
        for (int x = 0; x < swatch.getWidth(); x++) {
            double position = frequency ? StripRenderer.gradientPosition(x, (int) swatch.getWidth(),
                    CoreConfig.gradientDirection, CoreConfig.gradientInverted) : x / (swatch.getWidth() - 1);
            int rgb = colors.color(position, 1);
            gc.setFill(Color.rgb(rgb >> 16, rgb >> 8 & 255, rgb & 255));
            gc.fillRect(x, 0, 1, swatch.getHeight());
        }
    }
}
