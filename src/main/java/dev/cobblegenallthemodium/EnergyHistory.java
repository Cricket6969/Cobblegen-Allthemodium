package dev.cobblegenallthemodium;

/** Completed server ticks only. Never serialized into the chunk. */
public final class EnergyHistory {
    public static final int SECONDS = 300, COLUMNS = 50;
    private final int[] ticks = new int[SECONDS * 20];
    private int next, size;

    public void record(int delivered) {
        ticks[next] = delivered;
        next = (next + 1) % ticks.length;
        if (size < ticks.length) size++;
    }

    public void reset() { size = next = 0; }

    public record Summary(int count, int mean, int low, int high, int[] bars) {}

    public Summary summarize(int seconds) {
        int window = Math.clamp(seconds, 1, SECONDS) * 20;
        int count = Math.min(window, size);
        int low = count == 0 ? 0 : Integer.MAX_VALUE, high = 0;
        long total = 0;
        int[] bars = new int[COLUMNS];
        // Right-align partial windows without treating missing history as idle.
        for (int col = 0; col < COLUMNS; col++) {
            int start = Math.max(-count, col * window / COLUMNS - window);
            int end = (col + 1) * window / COLUMNS - window;
            long sum = 0;
            for (int i = start; i < end; i++) {
                int n = ticks[(next + ticks.length + i) % ticks.length];
                sum += n;
                low = Math.min(low, n);
                high = Math.max(high, n);
            }
            total += sum;
            if (end > start) bars[col] = (int) Math.round((double) sum / (end - start));
            else if (col > 0) bars[col] = bars[col - 1];
        }
        return new Summary(count, (int) Math.round((double) total / Math.max(1, count)), low, high, bars);
    }
}
