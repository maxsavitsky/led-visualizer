import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.*;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.io.*;
import java.util.*;

class Compatibility {
    public static void main(String[] args) throws Exception {
        CoreConfig.useStripSpectrum();
        try (var out=new BufferedOutputStream(new FileOutputStream(args[0]))) {
            for (int mode=0;mode<=StripRenderer.FUSION;mode++) {
                CoreConfig.barsColorMode=mode;
                var detector=new BeatDetector();
                var renderer=new StripRenderer();
                for(int i=0;i<240;i++) {
                    int t=i*1000/30;
                    var bars=new ArrayList<FrequencyBar>();
                    for (int j=0;j<284;j++)
                        bars.add(new FrequencyBar(40*Math.pow(500,j/284.),i>=180 ? 0 : 150+90*Math.sin(.11*j+.07*i)));
                    detector.frame(new double[]{80},new double[]{i%12==0 && i<180 ? -5 : -75},t,50);
                    var frame=renderer.render(bars,detector.latest(),t);
                    out.write(frame.rgb());
                    if (mode<2) out.write(frame.spectrumPacket());
                }
            }
        }
    }
}
