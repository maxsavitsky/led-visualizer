package com.lazydash.audio.visualizer.spectrum;

import org.junit.Test;

import static org.junit.Assert.assertNotNull;

public class MainTest {
    @Test
    public void settingsResourcesAreOnTheClasspath() {
        assertNotNull(Main.class.getResource("/ui/fxml/spectrum/spectrum.fxml"));
        assertNotNull(Main.class.getResource("/ui/fxml/spectrum/style.css"));
    }
}
