package com.bonoprimi;

import org.junit.Test;

import java.util.HashSet;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CombinationGeneratorTest {
    @Test
    public void generatesSixUniqueSortedNumbersInRange() {
        int[] numbers = CombinationGenerator.generateMainNumbers(new Random(1234));
        Set<Integer> unique = new HashSet<>();

        assertEquals(6, numbers.length);
        for (int number : numbers) {
            assertTrue(number >= 1 && number <= 49);
            unique.add(number);
        }
        assertEquals(6, unique.size());
        for (int i = 1; i < numbers.length; i++) {
            assertTrue(numbers[i - 1] < numbers[i]);
        }
    }

    @Test
    public void generatesReintegroInRange() {
        int reintegro = CombinationGenerator.generateReintegro(new Random(1234));

        assertTrue(reintegro >= 0 && reintegro <= 9);
    }

    @Test
    public void generatesComplementaryOutsideMainNumbers() {
        int[] numbers = CombinationGenerator.generateMainNumbers(new Random(1234));
        int complementary = CombinationGenerator.generateComplementary(new Random(5678), numbers);

        assertTrue(complementary >= 1 && complementary <= 49);
        assertTrue(Arrays.binarySearch(numbers, complementary) < 0);
    }

    @Test
    public void allStrategiesGenerateSixUniqueNumbers() {
        for (GenerationStrategy strategy : GenerationStrategy.values()) {
            int[] numbers = CombinationGenerator.generateMainNumbers(
                    new Random(strategy.ordinal() + 1), new int[50], strategy);
            Set<Integer> unique = new HashSet<>();

            for (int number : numbers) {
                assertTrue(number >= 1 && number <= 49);
                unique.add(number);
            }
            assertEquals(6, unique.size());
        }
    }

    @Test
    public void countsMainNumbersAndReintegros() {
        List<Draw> draws = new ArrayList<>();
        draws.add(new Draw(LotteryGame.PRIMITIVA, "2026-01-01",
                new int[]{1, 2, 3, 4, 5, 6}, -1, 4));
        draws.add(new Draw(LotteryGame.PRIMITIVA, "2026-01-02",
                new int[]{1, 7, 8, 9, 10, 11}, -1, 4));

        int[] numberCounts = LotteryStatistics.countFrequencies(draws);
        int[] reintegroCounts = LotteryStatistics.countReintegros(draws);

        assertEquals(2, numberCounts[1]);
        assertEquals(1, numberCounts[11]);
        assertEquals(2, reintegroCounts[4]);
        assertEquals(0, LotteryStatistics.countMisses(2, numberCounts[1]));
        assertEquals(1, LotteryStatistics.countMisses(2, numberCounts[11]));
    }

    @Test
    public void classifiesNumbersByFrequencyAndReportsWhenHistoryIsEmpty() {
        int[] frequencies = new int[50];
        for (int number = 1; number <= 49; number++) {
            frequencies[number] = number;
        }

        assertEquals(LotteryStatistics.FrequencyCategory.HOT,
                LotteryStatistics.classifyNumber(49, frequencies));
        assertEquals(LotteryStatistics.FrequencyCategory.COLD,
                LotteryStatistics.classifyNumber(1, frequencies));
        assertEquals(LotteryStatistics.FrequencyCategory.NORMAL,
                LotteryStatistics.classifyNumber(20, frequencies));
        assertEquals(LotteryStatistics.FrequencyCategory.NO_DATA,
                LotteryStatistics.classifyNumber(20, new int[50]));
    }

    @Test
    public void countsCurrentAbsencesFromLatestDraw() {
        List<Draw> draws = new ArrayList<>();
        draws.add(new Draw(LotteryGame.BONOLOTO, "2026-01-02",
                new int[]{1, 2, 3, 4, 5, 6}, -1, 0));
        draws.add(new Draw(LotteryGame.BONOLOTO, "2026-01-03",
                new int[]{2, 3, 4, 5, 6, 7}, -1, 0));
        draws.add(new Draw(LotteryGame.BONOLOTO, "2026-01-01",
                new int[]{1, 2, 3, 4, 5, 6}, -1, 0));

        int[] absences = LotteryStatistics.countCurrentAbsences(draws);

        assertEquals(1, absences[1]);
        assertEquals(0, absences[2]);
        assertEquals(3, absences[49]);
    }
}
