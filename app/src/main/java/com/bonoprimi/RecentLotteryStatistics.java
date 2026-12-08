package com.bonoprimi;

public final class RecentLotteryStatistics {
    public final int drawCount;
    public final int[] numberFrequencies;

    public RecentLotteryStatistics(int drawCount, int[] numberFrequencies) {
        if (drawCount <= 0 || numberFrequencies.length != 50) {
            throw new IllegalArgumentException("Estadísticas recientes no válidas");
        }
        this.drawCount = drawCount;
        this.numberFrequencies = numberFrequencies.clone();
    }
}
