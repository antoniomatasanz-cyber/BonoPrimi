package com.bonoprimi;

public enum LotteryGame {
    BONOLOTO("Bonoloto", "BONO", "19880101"),
    PRIMITIVA("La Primitiva", "LAPR", "19850101");

    public final String displayName;
    public final String apiId;
    public final String firstDrawDate;

    LotteryGame(String displayName, String apiId, String firstDrawDate) {
        this.displayName = displayName;
        this.apiId = apiId;
        this.firstDrawDate = firstDrawDate;
    }
}
