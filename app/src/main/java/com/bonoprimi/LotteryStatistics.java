package com.bonoprimi;

import java.util.List;

public final class LotteryStatistics {
    private LotteryStatistics() {
    }

    public static int[] countFrequencies(List<Draw> draws) {
        int[] counts = new int[50];
        for (Draw draw : draws) {
            for (int number : draw.numbers) {
                if (number >= 1 && number <= 49) {
                    counts[number]++;
                }
            }
        }
        return counts;
    }

    public static int[] countReintegros(List<Draw> draws) {
        int[] counts = new int[10];
        for (Draw draw : draws) {
            if (draw.reintegro >= 0 && draw.reintegro < counts.length) {
                counts[draw.reintegro]++;
            }
        }
        return counts;
    }

    public static int countMisses(int totalDraws, int appearances) {
        if (totalDraws < 0 || appearances < 0 || appearances > totalDraws) {
            throw new IllegalArgumentException("Invalid draw and appearance counts");
        }
        return totalDraws - appearances;
    }
}
