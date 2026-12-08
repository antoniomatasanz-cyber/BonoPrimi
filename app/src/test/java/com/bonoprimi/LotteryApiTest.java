package com.bonoprimi;

import org.json.JSONException;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class LotteryApiTest {
    @Test
    public void parsesRecentBonolotoAndPrimitivaDraws() throws Exception {
        String bonolotoHtml = drawCard(
                "bonoloto", "Bonoloto", "Viernes, 04 diciembre 2026",
                new int[]{8, 16, 24, 25, 30, 35}, 27, 8);
        String primitivaHtml = drawCard(
                "primitiva", "Primitiva", "Jueves, 03 diciembre 2026",
                new int[]{7, 20, 28, 32, 41, 42}, 22, 1);

        List<Draw> bonoloto = LotteryApi.parseRecentDraws(
                bonolotoHtml, LotteryGame.BONOLOTO);
        List<Draw> primitiva = LotteryApi.parseRecentDraws(
                primitivaHtml, LotteryGame.PRIMITIVA);

        assertEquals(1, bonoloto.size());
        assertEquals("2026-12-04", bonoloto.get(0).date);
        assertArrayEquals(new int[]{8, 16, 24, 25, 30, 35}, bonoloto.get(0).numbers);
        assertEquals(27, bonoloto.get(0).complementary);
        assertEquals(8, bonoloto.get(0).reintegro);
        assertEquals(1, primitiva.size());
        assertEquals("2026-12-03", primitiva.get(0).date);
        assertEquals(22, primitiva.get(0).complementary);
        assertEquals(1, primitiva.get(0).reintegro);
    }

    @Test
    public void parsesStatisticsForTheMostRecentFiftyDraws() throws Exception {
        int[] frequencies = new int[50];
        for (int number = 1; number <= 49; number++) {
            frequencies[number] = 6;
        }
        frequencies[49] = 12;

        RecentLotteryStatistics statistics =
                LotteryApi.parseRecentStatistics(
                        statisticsTables(frequencies), LotteryGame.BONOLOTO);

        assertEquals(50, statistics.drawCount);
        assertEquals(6, statistics.numberFrequencies[1]);
        assertEquals(12, statistics.numberFrequencies[49]);
    }

    @Test(expected = JSONException.class)
    public void rejectsStatisticsThatDoNotCoverFiftyDraws() throws Exception {
        int[] frequencies = new int[50];
        for (int number = 1; number <= 49; number++) {
            frequencies[number] = 4;
        }

        LotteryApi.parseRecentStatistics(
                statisticsTables(frequencies), LotteryGame.BONOLOTO);
    }

    private static String drawCard(
            String slug, String className, String date, int[] numbers,
            int complementary, int reintegro) {
        StringBuilder html = new StringBuilder();
        html.append("<div data-gamecontent class='brdc")
                .append(className)
                .append("'><span class='fd")
                .append(className)
                .append("'>")
                .append(date)
                .append("</span><ul data-gametype='")
                .append(slug)
                .append("'>");
        for (int number : numbers) {
            html.append("<li>").append(number).append("</li>");
        }
        html.append("<li data-extra><span title='Complementario'>C</span>")
                .append(complementary)
                .append("</li><li data-extra><span title='Reintegro'>R</span>")
                .append(reintegro)
                .append("</li></ul></div>");
        return html.toString();
    }

    private static String statisticsTables(int[] frequencies) {
        StringBuilder html = new StringBuilder("<title>Estadísticas de Bonoloto</title>");
        for (int tableIndex = 0; tableIndex < 2; tableIndex++) {
            int first = tableIndex == 0 ? 1 : 26;
            int last = tableIndex == 0 ? 25 : 49;
            html.append("<table class='table100'><thead><tr>")
                    .append("<td>Número</td><td>Apariciones</td><td>Promedio</td>")
                    .append("</tr></thead><tbody>");
            for (int number = first; number <= last; number++) {
                html.append("<tr><td>").append(number).append("</td><td>")
                        .append(frequencies[number]).append("</td><td>2.00%</td></tr>");
            }
            html.append("</tbody></table>");
        }
        return html.toString();
    }
}
