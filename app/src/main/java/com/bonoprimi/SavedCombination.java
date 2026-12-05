package com.bonoprimi;

public final class SavedCombination {
    public final long id;
    public final LotteryGame game;
    public final long createdAt;
    public final int[] numbers;
    public final int complementary;
    public final int reintegro;

    public SavedCombination(
            long id,
            LotteryGame game,
            long createdAt,
            int[] numbers,
            int complementary,
            int reintegro) {
        this.id = id;
        this.game = game;
        this.createdAt = createdAt;
        this.numbers = numbers.clone();
        this.complementary = complementary;
        this.reintegro = reintegro;
    }
}
