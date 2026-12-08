package com.bonoprimi;

public enum LotteryGame {
    BONOLOTO("Bonoloto", "BONO", "19880101", "bonoloto"),
    PRIMITIVA("La Primitiva", "LAPR", "19850101", "primitiva");

    public final String displayName;
    public final String apiId;
    public final String firstDrawDate;
    public final String webSlug;

    LotteryGame(String displayName, String apiId, String firstDrawDate, String webSlug) {
        this.displayName = displayName;
        this.apiId = apiId;
        this.firstDrawDate = firstDrawDate;
        this.webSlug = webSlug;
    }
}
