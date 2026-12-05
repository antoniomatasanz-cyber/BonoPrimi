package com.bonoprimi;

import java.util.Arrays;
import java.util.Random;

public final class CombinationGenerator {
    private CombinationGenerator() {
    }

    public static int[] generateMainNumbers(Random random) {
        return generateMainNumbers(random, new int[50], GenerationStrategy.RANDOM);
    }

    public static int[] generateMainNumbers(
            Random random, int[] frequencies, GenerationStrategy strategy) {
        if (strategy == GenerationStrategy.HOT || strategy == GenerationStrategy.COLD) {
            return generateWeightedNumbers(random, frequencies, strategy);
        }
        if (strategy == GenerationStrategy.BALANCED) {
            return generateBalancedNumbers(random);
        }
        return generateUniformNumbers(random);
    }

    public static int generateComplementary(Random random, int[] mainNumbers) {
        int candidate;
        do {
            candidate = 1 + random.nextInt(49);
        } while (contains(mainNumbers, candidate));
        return candidate;
    }

    public static int generateReintegro(Random random) {
        return random.nextInt(10);
    }

    private static int[] generateUniformNumbers(Random random) {
        int[] pool = new int[49];
        for (int i = 0; i < pool.length; i++) {
            pool[i] = i + 1;
        }

        for (int i = 0; i < 6; i++) {
            int selected = i + random.nextInt(pool.length - i);
            int value = pool[i];
            pool[i] = pool[selected];
            pool[selected] = value;
        }

        int[] result = Arrays.copyOf(pool, 6);
        Arrays.sort(result);
        return result;
    }

    private static int[] generateBalancedNumbers(Random random) {
        int[] candidate = generateUniformNumbers(random);
        for (int attempt = 0; attempt < 200; attempt++) {
            int odd = 0;
            int low = 0;
            int consecutivePairs = 0;
            for (int i = 0; i < candidate.length; i++) {
                if (candidate[i] % 2 != 0) {
                    odd++;
                }
                if (candidate[i] <= 24) {
                    low++;
                }
                if (i > 0 && candidate[i] == candidate[i - 1] + 1) {
                    consecutivePairs++;
                }
            }
            if (odd >= 2 && odd <= 4 && low >= 2 && low <= 4 && consecutivePairs <= 2) {
                return candidate;
            }
            candidate = generateUniformNumbers(random);
        }
        return candidate;
    }

    private static int[] generateWeightedNumbers(
            Random random, int[] frequencies, GenerationStrategy strategy) {
        int[] pool = new int[49];
        double[] weights = new double[49];
        int maxFrequency = 0;
        for (int number = 1; number <= 49; number++) {
            if (number < frequencies.length) {
                maxFrequency = Math.max(maxFrequency, frequencies[number]);
            }
        }
        for (int i = 0; i < pool.length; i++) {
            int number = i + 1;
            pool[i] = number;
            int frequency = number < frequencies.length ? frequencies[number] : 0;
            weights[i] = strategy == GenerationStrategy.HOT
                    ? frequency + 1.0
                    : maxFrequency - frequency + 1.0;
        }

        int[] result = new int[6];
        for (int i = 0; i < result.length; i++) {
            double totalWeight = 0;
            for (int j = i; j < weights.length; j++) {
                totalWeight += weights[j];
            }
            double selection = random.nextDouble() * totalWeight;
            int selected = i;
            for (int j = i; j < weights.length; j++) {
                selection -= weights[j];
                if (selection < 0) {
                    selected = j;
                    break;
                }
            }
            result[i] = pool[selected];
            pool[selected] = pool[i];
            pool[i] = result[i];
            double weight = weights[selected];
            weights[selected] = weights[i];
            weights[i] = weight;
        }
        Arrays.sort(result);
        return result;
    }

    private static boolean contains(int[] numbers, int candidate) {
        for (int number : numbers) {
            if (number == candidate) {
                return true;
            }
        }
        return false;
    }
}
