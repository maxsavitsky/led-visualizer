package com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.settings;

import com.lazydash.audio.visualizer.spectrum.core.strip.*;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import java.util.function.IntConsumer;
import static com.lazydash.audio.visualizer.spectrum.core.strip.AutoSettings.*;

final class AutoDialog {
    static final String[] STATES={"Calm","Build-up","Peak"};
    private final AutoSettings s;
    private final String[] names;
    private final VBox body=new VBox(9);
    private final Label error=new Label();
    final Dialog<ButtonType> dialog=new Dialog<>();

    static void show(Window owner,PresetBook book) {
        var editor=new AutoDialog(book);
        editor.dialog.initOwner(owner);
        if (editor.dialog.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK) {
            editor.s.save();
            AutoPlayer.prepare(book);
        }
    }

    AutoDialog(PresetBook book) {
        s=AutoSettings.current(book);
        names=book.names();
        dialog.setTitle("Auto DJ");
        var pane=dialog.getDialogPane();
        pane.getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        var trigger=new ComboBox<String>();
        trigger.getItems().addAll("Timer","Strong beat","Measures (4/4)","Pause","Adaptive");
        trigger.getSelectionModel().select(s.trigger);
        trigger.setOnAction(e -> {
            s.trigger=trigger.getSelectionModel().getSelectedIndex();
            rebuild();
        });
        var scroll=new ScrollPane(body);
        body.setPadding(new Insets(8));
        scroll.setFitToWidth(true);
        scroll.setPrefViewportWidth(440);
        scroll.setPrefViewportHeight(420);
        pane.setContent(new VBox(10,new HBox(14,new Label("Switch on"),trigger),scroll,error));
        rebuild();
    }

    private void validate() {
        boolean invalid=s.trigger!=ADAPTIVE && s.selected.size()<2;
        error.setText(invalid ? "Select at least two presets." : "");
        error.setManaged(invalid);
        dialog.getDialogPane().lookupButton(ButtonType.OK).setDisable(invalid);
    }

    private void rebuild() {
        body.getChildren().clear();
        switch (s.trigger) {
            case TIMER -> number("Interval (s)",2,3600,s.seconds,v->s.seconds=v);
            case STRONG -> {
                number("Minimum interval (s)",2,3600,s.seconds,v->s.seconds=v);
                number("Beat strength (%)",1,100,s.strength,v->s.strength=v);
            }
            case MEASURES -> number("Measures of four beats",1,64,s.measures,v->s.measures=v);
            case PAUSE -> number("Silence (ms)",200,10000,s.pauseMs,v->s.pauseMs=v);
            case ADAPTIVE -> {
                for (int i=0;i<3;i++) {
                    int state=i;
                    choice(STATES[i],names,java.util.Arrays.asList(names).indexOf(s.states[i]),v->s.states[state]=names[v]);
                }
                number("Energy sensitivity (%)",25,300,s.sensitivity,v->s.sensitivity=v);
                number("Layer modulation (%)",0,100,s.dynamics,v->s.dynamics=v);
                number("Minimum hold (s)",1,60,s.hold,v->s.hold=v);
            }
        }
        body.getChildren().add(new Separator());
        choice("Transition duration",new String[]{"Seconds","1 beat","2 beats","4 beats","8 beats"},s.sync,v->s.sync=v);
        number("Seconds / BPM fallback",0,30,s.fade,v->s.fade=v);
        if (s.trigger!=ADAPTIVE) {
            var shuffle=new CheckBox("Random order without immediate repeats");
            shuffle.setSelected(s.shuffle);
            shuffle.setOnAction(e -> s.shuffle=shuffle.isSelected());
            body.getChildren().addAll(shuffle,new Separator(),new Label("Presets in playback order"));
            var all=new Button("Select all");
            var none=new Button("Clear");
            all.setOnAction(e -> { s.selected.addAll(java.util.Arrays.asList(names)); rebuild(); });
            none.setOnAction(e -> { s.selected.clear(); rebuild(); });
            body.getChildren().add(new HBox(8,all,none));
            for (String name:names) {
                var box=new CheckBox(name);
                box.setSelected(s.selected.contains(name));
                box.setOnAction(e -> {
                    if (box.isSelected()) s.selected.add(name);
                    else s.selected.remove(name);
                    validate();
                });
                body.getChildren().add(box);
            }
        }
        validate();
    }

    private void choice(String title,String[] choices,int current,IntConsumer change) {
        var box=new ComboBox<String>();
        box.getItems().addAll(choices);
        box.getSelectionModel().select(current);
        box.setPrefWidth(200);
        box.setOnAction(e -> change.accept(box.getSelectionModel().getSelectedIndex()));
        var label=new Label(title);
        label.setPrefWidth(190);
        body.getChildren().add(new HBox(8,label,box));
    }

    private void number(String title,int min,int max,int value,IntConsumer change) {
        var input=new TextField(Integer.toString(value));
        input.setPrefWidth(90);
        input.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("[0-9]{0,5}") ? c : null));
        input.textProperty().addListener((o,a,b) -> {
            int v=b.isEmpty() ? 0 : Integer.parseInt(b);
            change.accept(Math.max(min,Math.min(max,v)));
        });
        input.focusedProperty().addListener((o,a,b) -> {
            if (!b) input.setText(Integer.toString(Math.max(min,Math.min(max,
                    input.getText().isEmpty() ? 0 : Integer.parseInt(input.getText())))));
        });
        var label=new Label(title);
        label.setPrefWidth(190);
        label.setLabelFor(input);
        body.getChildren().add(new HBox(8,label,input,new Label(min+"–"+max)));
    }
}
