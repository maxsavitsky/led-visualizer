import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.*;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.*;

class AutoCheck {
    public static void main(String[] args) {
        CoreConfig.useStripSpectrum();
        CoreConfig.barsColorMode = StripRenderer.AUTO;
        for (int type : new int[]{0,WaveType.RIPPLE}) {
            CoreConfig.waveType=type;
            CoreConfig.waveLifeMs=3200;
            CoreConfig.rippleCount=8;
            var settings = new FusionSettings();
            if (type==WaveType.RIPPLE) {
                while (settings.layers.length>1) settings.remove(0);
                settings.add(StripRenderer.BEAT_WAVES);
                settings.remove(0);
                while (settings.layers.length<12) settings.duplicate(0);
            } else {
                for (int i=0;i<6;i++) settings.duplicate(i*2);
            }
            for (var layer : settings.layers) {
                layer.enabled=true;
                layer.intensity=25;
                layer.palette=layer.id;
                layer.options.set(LayerOptions.Key.DIRECTION,layer.id%4);
            }
            settings.save();
            var book=new PresetBook();
            String first="First "+type;
            String second="Second "+type;
            book.saveAs(first);
            settings.move(0,11);
            settings.save();
            book.saveAs(second);
            var auto=new AutoSettings();
            auto.seconds=4;
            auto.fade=4;
            auto.selected.add(first);
            auto.selected.add(second);
            auto.save();
            AutoPlayer.prepare(book);
            var detector=new BeatDetector();
            var renderer=new StripRenderer();
            long[] times=new long[900];
            long check=0;
            for (int i=0;i<1200;i++) {
                int t=i*1000/30;
                var bars=new ArrayList<FrequencyBar>(284);
                for (int j=0;j<284;j++)
                    bars.add(new FrequencyBar(40*Math.pow(500,j/284.),120+100*Math.sin(.11*j+.07*i)));
                detector.frame(new double[]{80},new double[]{i%12==0?-5:-75},t,50);
                long start=System.nanoTime();
                var frame=renderer.render(bars,detector.latest(),t);
                long elapsed=System.nanoTime()-start;
                if(i>=300) times[i-300]=elapsed;
                check+=frame.color(i%284);
            }
            Arrays.sort(times);
            System.out.printf(Locale.ROOT,"wave=%d median=%.3f ms p95=%.3f ms max=%.3f ms over33ms=%d checksum=%d%n",
                type,times[449]/1e6,times[854]/1e6,times[899]/1e6,
                Arrays.stream(times).filter(n->n>1_000_000_000/30).count(),check);
        }
    }
}
