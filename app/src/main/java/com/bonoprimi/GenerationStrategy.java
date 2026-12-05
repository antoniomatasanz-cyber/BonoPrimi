package com.bonoprimi;

public enum GenerationStrategy {
    BALANCED("Equilibrado"),
    HOT("Calientes"),
    COLD("Fríos"),
    RANDOM("Aleatorio");

    public final String label;

    GenerationStrategy(String label) {
        this.label = label;
    }
}
