package com.bonoprimi;

public final class Draw {
    public final LotteryGame game;
    public final String date;
    public final int[] numbers;
    public final int complementary;
    public final int reintegro;

    public Draw(LotteryGame game, String date, int[] numbers, int complementary, int reintegro) {
        this.game = game;
        this.date = date;
        this.numbers = numbers.clone();
        this.complementary = complementary;
        this.reintegro = reintegro;
    }
}
