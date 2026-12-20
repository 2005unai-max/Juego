package cryptclimber.core;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SoundFX {

    private static final float SAMPLE_RATE = 22050f;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "sfx-thread");
        t.setDaemon(true);
        return t;
    });

    public static void play(String type, boolean muted) {
        if (muted) return;
        POOL.execute(() -> {
            switch (type) {
                case "jump":     tone(260, 560, 0.09, 0.22, 0); break;
                case "double":   tone(420, 820, 0.10, 0.20, 0); break;
                case "dash":     tone(520, 140, 0.12, 0.20, 2); break;
                case "sword":    tone(320, 120, 0.09, 0.20, 2); break;
                case "shoot":    tone(660, 260, 0.09, 0.18, 0); break;
                case "hit":      tone(190, 95,  0.06, 0.22, 0); break;
                case "crit":     tone(580, 920, 0.10, 0.24, 0); break;
                case "coin":     tone(880, 1320, 0.07, 0.18, 1); break;
                case "potion":   tone(520, 1040, 0.16, 0.22, 1); break;
                case "chest":    tone(440, 880, 0.18, 0.24, 0); break;
                case "hurt":     tone(170, 65,  0.16, 0.30, 2); break;
                case "portal":   tone(340, 760, 0.24, 0.22, 1); break;
                case "boss":     tone(140, 60,  0.34, 0.30, 0); break;
                case "select":   tone(520, 660, 0.06, 0.18, 1); break;
                case "upgrade":  tone(500, 980, 0.14, 0.22, 0); break;
                case "forge":
                    tone(380, 620, 0.07, 0.24, 0);
                    tone(680, 1240, 0.15, 0.24, 1);
                    break;
                case "gameover": tone(320, 90,  0.36, 0.26, 0); break;
            }
        });
    }

    // waveType: 0 = cuadrada, 1 = senoidal, 2 = ruido/barrido
    private static void tone(double fStart, double fEnd, double durationSec, double vol, int waveType) {
        int samples = Math.max(1, (int) (SAMPLE_RATE * durationSec));
        byte[] buf = new byte[samples];
        double phase = 0;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) samples;
            double freq = fStart + (fEnd - fStart) * t;
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double wave;
            if (waveType == 0) wave = Math.sin(phase) >= 0 ? 1.0 : -1.0;
            else if (waveType == 1) wave = Math.sin(phase);
            else wave = (Math.random() * 2.0 - 1.0) * 0.65 + Math.sin(phase) * 0.35;
            double env = Math.max(0.0, 1.0 - t);
            int val = (int) Math.max(-127, Math.min(127, wave * vol * env * 127));
            buf[i] = (byte) val;
        }
        try {
            AudioFormat fmt = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, fmt);
            if (!AudioSystem.isLineSupported(info)) return;
            try (SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info)) {
                line.open(fmt, buf.length);
                line.start();
                line.write(buf, 0, buf.length);
                line.drain();
            }
        } catch (Exception ignored) {
        }
    }

    private SoundFX() {}
}