package com.bonoprimi;

import java.util.List;

public final class BetVerifier {
    private BetVerifier() {
    }

    public static Result verify(
            SavedCombination combination, List<Draw> draws, String firstDate) {
        int drawsChecked = 0;
        int bestMainMatches = -1;
        String bestDrawDate = null;
        int[] matchCounts = new int[7];
        int complementaryHits = 0;
        int reintegroHits = 0;

        for (Draw draw : draws) {
            if (draw.game != combination.game) {
                continue;
            }
            if (firstDate != null && draw.date.compareTo(firstDate) < 0) {
                continue;
            }
            drawsChecked++;
            int mainMatches = countMainMatches(combination.numbers, draw.numbers);
            if (mainMatches < matchCounts.length) {
                matchCounts[mainMatches]++;
            }
            if (mainMatches > bestMainMatches ||
                    (mainMatches == bestMainMatches &&
                            (bestDrawDate == null || draw.date.compareTo(bestDrawDate) > 0))) {
                bestMainMatches = mainMatches;
                bestDrawDate = draw.date;
            }
            if (combination.complementary >= 0 &&
                    combination.complementary == draw.complementary) {
                complementaryHits++;
            }
            if (combination.reintegro >= 0 && combination.reintegro == draw.reintegro) {
                reintegroHits++;
            }
        }

        return new Result(drawsChecked, bestMainMatches, bestDrawDate, matchCounts,
                complementaryHits, reintegroHits);
    }

    public static int countMainMatches(int[] combinationNumbers, int[] drawNumbers) {
        int matches = 0;
        for (int combinationNumber : combinationNumbers) {
            for (int drawNumber : drawNumbers) {
                if (combinationNumber == drawNumber) {
                    matches++;
                    break;
                }
            }
        }
        return matches;
    }

    public static final class Result {
        public final int drawsChecked;
        public final int bestMainMatches;
        public final String bestDrawDate;
        public final int complementaryHits;
        public final int reintegroHits;
        private final int[] matchCounts;

        private Result(
                int drawsChecked,
                int bestMainMatches,
                String bestDrawDate,
                int[] matchCounts,
                int complementaryHits,
                int reintegroHits) {
            this.drawsChecked = drawsChecked;
            this.bestMainMatches = bestMainMatches;
            this.bestDrawDate = bestDrawDate;
            this.matchCounts = matchCounts.clone();
            this.complementaryHits = complementaryHits;
            this.reintegroHits = reintegroHits;
        }

        public int getMatchCount(int mainMatches) {
            return mainMatches >= 0 && mainMatches < matchCounts.length
                    ? matchCounts[mainMatches]
                    : 0;
        }
    }
}
