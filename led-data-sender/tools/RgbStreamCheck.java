import com.lazydash.audio.visualizer.spectrum.core.service.FrequencyBarsFFTService;
import com.maxsavitsky.visualizer.datasender.LedDataSenderService;

import java.net.InetSocketAddress;
import java.util.Locale;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Explicit host, stream port and frame count. Run only on an idle strip. */
public class RgbStreamCheck {
    public static void main(String[] args) throws Exception {
        var address = new InetSocketAddress(args[0], Integer.parseInt(args[1]));
        int count = Integer.parseInt(args[2]);
        if (count < 2 || count > 65536) throw new IllegalArgumentException("Expected 2..65536 frames");
        var produced = new AtomicInteger();
        var failed = new AtomicBoolean();
        var reports = new LinkedBlockingQueue<Integer>();
        long[] times = new long[count];
        var sender = new LedDataSenderService(new FrequencyBarsFFTService(), 30, address, ok -> {
            if (!ok) {
                failed.set(true);
                reports.offer(-1);
            }
        });
        sender.useRgb(() -> {
            if (produced.get() >= count) return null;
            int n = produced.getAndIncrement();
            times[n] = System.nanoTime();
            byte[] data = new byte[284 * 3];
            for (int i = 0; i < 284; i++) {
                data[i * 3] = (byte) Math.round(12 + 11 * Math.sin(i * 0.045 - n * 0.1));
            }
            if ((n+1) % 300 == 0 || n+1 == count) reports.offer(n);
            return data;
        });
        sender.start();
        try {
            while (true) {
                Integer expected = reports.poll(20, TimeUnit.SECONDS);
                if (expected == null || failed.get()) throw new IllegalStateException("Stream failed");
                int processed = sender.lastProcessedRgb();
                long reply = System.nanoTime();
                if (processed < expected || processed >= produced.get())
                    throw new IllegalStateException("Unexpected sequence " + processed);
                System.out.printf(Locale.ROOT, "seq=%d elapsed=%.3fs reply=%.2fms%n",
                        processed, (times[processed] - times[0])/1e9, (reply - times[processed])/1e6);
                if (expected == count - 1) break;
            }
            double peak = 0;
            double shortest = Double.POSITIVE_INFINITY;
            int peakIndex = 0;
            for (int i = 1; i < count; i++) {
                double gap = (times[i] - times[i-1])/1e6;
                if (gap > peak) {
                    peak = gap;
                    peakIndex = i;
                }
                shortest = Math.min(shortest, gap);
            }
            System.out.printf(Locale.ROOT, "peak_at_seq=%d min_interval=%.2fms%n", peakIndex, shortest);
            System.out.printf(Locale.ROOT, "frames=%d source_fps=%.3f peak_source_interval=%.2fms%n",
                    count, (count-1)*1e9/(times[count-1]-times[0]), peak);
        } finally {
            if (!sender.stopAndReport()) System.err.println("Stop not confirmed locally");
        }
    }
}
