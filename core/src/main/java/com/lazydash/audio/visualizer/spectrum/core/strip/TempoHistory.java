package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;

/** Correlate recent bass flux at one, two and three beat intervals in audio time. */
final class TempoHistory {
    private final double[] samples = new double[256];
    private final double[] correlations = new double[256];
    private int size;
    private double previous;
    double period, confidence;

    void reset() { size = 0; previous = 0; confidence = period = 0; }

    void push(double flux) {
        int capacity = Math.min(samples.length,6000/Math.max(1,CoreConfig.audioWindowSize));
        size = Math.min(capacity,size+1);
        System.arraycopy(samples,0,samples,1,size-1);
        // Spread narrow onsets across adjacent hops to avoid favoring whole-hop multiples.
        double clipped = Math.min(7,flux);
        samples[0] = (previous+clipped)*.5;
        previous = clipped;
    }

    private double at(double lag) {
        int i = (int)lag;
        if (i+1 >= size) return 0;
        return correlations[i]+(lag-i)*(correlations[i+1]-correlations[i]);
    }

    void estimate() {
        confidence = 0;
        int hop = Math.max(1,CoreConfig.audioWindowSize);
        if (size*hop < 3000) return;
        double mean = 0, energy = 0;
        for (int i=0; i<size; i++) mean += samples[i]/size;
        for (int i=0; i<size; i++) energy += (samples[i]-mean)*(samples[i]-mean);
        if (energy < .1*size) return;
        for (int lag=300/hop; lag<size && lag<=3600/hop+1; lag++) {
            double sum = 0;
            for (int i=lag;i<size;i++) sum += (samples[i]-mean)*(samples[i-lag]-mean);
            correlations[lag] = sum/energy;
        }
        double best = 0;
        for (int ms=300;ms<=1200 && ms*3<=size*hop;ms+=2) {
            double lag = ms/(double)hop;
            double score = .5*at(lag)+.3*at(2*lag)+.2*at(3*lag);
            // Prefer the faster pulse when its integer multiple is only slightly stronger.
            if (score > best * (ms > 1.8*period ? 1.15 : 1)) {
                best = score;
                period = ms;
            }
        }
        confidence = Math.min(1,best*2);
    }
}
