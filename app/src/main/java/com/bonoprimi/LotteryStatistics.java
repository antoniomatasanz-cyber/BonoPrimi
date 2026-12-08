package com.bonoprimi;

import java.util.List;
import java.util.Arrays;
import java.util.ArrayList;

public final class LotteryStatistics {
    public static final int HOT_NUMBER_LIMIT = 20;
    public static final int COLD_NUMBER_LIMIT = 20;

    public enum FrequencyCategory {
        HOT,
        COLD,
        NORMAL,
        NO_DATA
    }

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

    public static int[] countCurrentAbsences(List<Draw> draws) {
        List<Draw> newestFirst = new ArrayList<>(draws);
        newestFirst.sort((left, right) -> right.date.compareTo(left.date));

        int[] lastAppearance = new int[50];
        Arrays.fill(lastAppearance, -1);
        for (int drawIndex = 0; drawIndex < newestFirst.size(); drawIndex++) {
            for (int number : newestFirst.get(drawIndex).numbers) {
                if (number >= 1 && number <= 49 && lastAppearance[number] < 0) {
                    lastAppearance[number] = drawIndex;
                }
            }
        }

        int[] absences = new int[50];
        for (int number = 1; number <= 49; number++) {
            absences[number] = lastAppearance[number] < 0
                    ? newestFirst.size()
                    : lastAppearance[number];
        }
        return absences;
    }

    public static FrequencyCategory classifyNumber(int number, int[] frequencies) {
        if (number < 1 || number > 49) {
            throw new IllegalArgumentException("Number must be between 1 and 49");
        }
        if (frequencies == null || frequencies.length <= 49) {
            throw new IllegalArgumentException("Frequencies must include numbers 1 to 49");
        }

        boolean hasDraws = false;
        int frequency = frequencies[number];
        int hotRank = 1;
        int coldRank = 1;
        for (int candidate = 1; candidate <= 49; candidate++) {
            int candidateFrequency = frequencies[candidate];
            hasDraws |= candidateFrequency > 0;
            if (candidateFrequency > frequency ||
                    (candidateFrequency == frequency && candidate < number)) {
                hotRank++;
            }
            if (candidateFrequency < frequency ||
                    (candidateFrequency == frequency && candidate < number)) {
                coldRank++;
            }
        }
        if (!hasDraws) {
            return FrequencyCategory.NO_DATA;
        }
        if (hotRank <= HOT_NUMBER_LIMIT) {
            return FrequencyCategory.HOT;
        }
        if (coldRank <= COLD_NUMBER_LIMIT) {
            return FrequencyCategory.COLD;
        }
        return FrequencyCategory.NORMAL;
    }
}
