package com.bonoprimi;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LotteryApi {
    private static final String ENDPOINT =
            "https://www.loteriasyapuestas.es/servicios/buscadorSorteos";
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    public List<Draw> fetchHistoricalDraws(LotteryGame game) throws IOException, JSONException {
        return fetchHistoricalDraws(game, game.firstDrawDate);
    }

    public List<Draw> fetchHistoricalDraws(LotteryGame game, String startDateYyyyMmDd)
            throws IOException, JSONException {
        String startDate = (startDateYyyyMmDd == null || startDateYyyyMmDd.isEmpty())
                ? game.firstDrawDate
                : startDateYyyyMmDd;
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        if (startDate.compareTo(today) > 0) {
            startDate = today;
        }
        String address = ENDPOINT + "?game_id=" + game.apiId +
                "&celebrados=true&fechaInicioInclusiva=" + startDate +
                "&fechaFinInclusiva=" + today;
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("User-Agent", "BonoPrimi/1.0 (Android)");

        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("SELAE respondió HTTP " + status);
            }

            String body = readBody(connection.getInputStream());
            Object payload = new JSONTokener(body).nextValue();
            JSONArray records;
            if (payload instanceof JSONArray) {
                records = (JSONArray) payload;
            } else if (payload instanceof JSONObject) {
                JSONObject wrapper = (JSONObject) payload;
                records = wrapper.optJSONArray("resultados");
                if (records == null) {
                    records = wrapper.optJSONArray("sorteos");
                }
                if (records == null) {
                    throw new JSONException("La respuesta de SELAE no contiene una lista de resultados");
                }
            } else {
                throw new JSONException("Formato de respuesta de SELAE no reconocido");
            }

            List<Draw> draws = new ArrayList<>();
            for (int i = 0; i < records.length(); i++) {
                JSONObject record = records.optJSONObject(i);
                if (record == null) {
                    throw new JSONException("Resultado " + (i + 1) + " con formato no válido");
                }
                draws.add(parseDraw(record, game));
            }
            return draws;
        } finally {
            connection.disconnect();
        }
    }

    public List<Draw> fetchRecentDraws(LotteryGame game) throws IOException, JSONException {
        String address = "https://www.combinacionganadora.com/" + game.webSlug + "/resultados/";
        return parseRecentDraws(fetchHtml(address), game);
    }

    public Draw fetchDrawByDate(LotteryGame game, String isoDate)
            throws IOException, JSONException {
        String address = "https://www.combinacionganadora.com/" +
                game.webSlug + "/resultados/" + isoDate + "/";
        List<Draw> parsed = parseRecentDraws(fetchHtml(address), game);
        for (Draw draw : parsed) {
            if (isoDate.equals(draw.date)) {
                return draw;
            }
        }
        return null;
    }

    /**
     * Fetches missing draws strictly between afterIsoDate and beforeIsoDate to close gaps
     * larger than the 20-draw recent page when the app hasn't been opened for weeks.
     */
    public List<Draw> fetchMissingDraws(
            LotteryGame game, String afterIsoDate, String beforeIsoDate, int maxRequests) {
        List<Draw> missing = new ArrayList<>();
        if (afterIsoDate == null || beforeIsoDate == null ||
                afterIsoDate.compareTo(beforeIsoDate) >= 0 || maxRequests <= 0) {
            return missing;
        }
        SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        isoFormat.setLenient(false);
        Calendar cursor = Calendar.getInstance(Locale.US);
        Date start;
        Date end;
        try {
            start = isoFormat.parse(afterIsoDate);
            end = isoFormat.parse(beforeIsoDate);
        } catch (ParseException exception) {
            return missing;
        }
        if (start == null || end == null) {
            return missing;
        }
        cursor.setTime(end);
        cursor.add(Calendar.DAY_OF_MONTH, -1);
        int requests = 0;
        while (cursor.getTime().after(start) && requests < maxRequests) {
            if (isScheduledDrawDay(game, cursor)) {
                requests++;
                String isoDate = isoFormat.format(cursor.getTime());
                try {
                    Draw draw = fetchDrawByDate(game, isoDate);
                    if (draw != null) {
                        missing.add(draw);
                    }
                } catch (IOException | JSONException ignored) {
                }
            }
            cursor.add(Calendar.DAY_OF_MONTH, -1);
        }
        return missing;
    }

    static boolean isScheduledDrawDay(LotteryGame game, Calendar day) {
        if (game == LotteryGame.BONOLOTO) {
            return true;
        }
        int dow = day.get(Calendar.DAY_OF_WEEK);
        return dow == Calendar.MONDAY ||
                dow == Calendar.THURSDAY ||
                dow == Calendar.SATURDAY;
    }

    public RecentLotteryStatistics fetchRecentStatistics(LotteryGame game)
            throws IOException, JSONException {
        String address = "https://www.combinacionganadora.com/" +
                game.webSlug + "/estadisticas/";
        return parseRecentStatistics(fetchHtml(address), game);
    }

    static List<Draw> parseRecentDraws(String html, LotteryGame game) throws JSONException {
        Document document = Jsoup.parse(html);
        List<Draw> draws = new ArrayList<>();
        String gameClass = Character.toUpperCase(game.webSlug.charAt(0)) +
                game.webSlug.substring(1);
        JSONException lastError = null;
        for (Element card : document.select("div[data-gamecontent]")) {
            Element numbersList = card.selectFirst(
                    "ul[data-gametype='" + game.webSlug + "']");
            if (numbersList == null) {
                continue;
            }
            try {
                Element dateElement = card.selectFirst("span.fd" + gameClass);
                if (dateElement == null) {
                    throw new JSONException("La fuente alternativa no incluye la fecha del sorteo");
                }
                String date = normalizeDate(dateElement.text());
                Elements mainElements = numbersList.select("li:not([data-extra])");
                Elements extraElements = numbersList.select("li[data-extra]");
                if (mainElements.size() != 6 || extraElements.size() != 2) {
                    throw new JSONException("La combinación recibida para " + date +
                            " no tiene seis números, complementario y reintegro");
                }

                int[] numbers = new int[6];
                for (int i = 0; i < numbers.length; i++) {
                    numbers[i] = parseFirstNumber(mainElements.get(i).text(), date);
                    if (numbers[i] < 1 || numbers[i] > 49) {
                        throw new JSONException("Número fuera de rango en el sorteo " + date);
                    }
                }
                java.util.Arrays.sort(numbers);
                for (int i = 1; i < numbers.length; i++) {
                    if (numbers[i] == numbers[i - 1]) {
                        throw new JSONException("Número repetido en el sorteo " + date);
                    }
                }

                int complementary = -1;
                int reintegro = -1;
                for (Element extra : extraElements) {
                    Element label = extra.selectFirst("span[title]");
                    if (label == null) {
                        throw new JSONException("La fuente alternativa no identifica los números extra");
                    }
                    int value = parseFirstNumber(extra.text(), date);
                    String title = label.attr("title");
                    if ("Complementario".equals(title)) {
                        complementary = value;
                    } else if ("Reintegro".equals(title)) {
                        reintegro = value;
                    }
                }
                if (complementary < 1 || complementary > 49 ||
                        java.util.Arrays.binarySearch(numbers, complementary) >= 0 ||
                        reintegro < 0 || reintegro > 9) {
                    throw new JSONException("Complementario o reintegro no válido en el sorteo " + date);
                }
                draws.add(new Draw(game, date, numbers, complementary, reintegro));
            } catch (JSONException exception) {
                lastError = exception;
            }
        }
        if (draws.isEmpty()) {
            if (lastError != null) {
                throw lastError;
            }
            throw new JSONException("La fuente alternativa no contiene resultados reconocibles");
        }
        return draws;
    }

    static RecentLotteryStatistics parseRecentStatistics(String html, LotteryGame game)
            throws JSONException {
        Document document = Jsoup.parse(html);
        if (!document.title().toLowerCase(Locale.ROOT)
                .contains(game.displayName.toLowerCase(Locale.ROOT))) {
            throw new JSONException("La fuente alternativa no corresponde a " + game.displayName);
        }
        int[] frequencies = new int[50];
        boolean[] found = new boolean[50];
        int foundCount = 0;
        for (Element table : document.select("table.table100")) {
            Element header = table.selectFirst("thead");
            String headerText = header == null
                    ? ""
                    : header.text().toLowerCase(Locale.ROOT);
            if (!headerText.contains("apariciones") || headerText.contains("ausencias")) {
                continue;
            }
            for (Element row : table.select("tbody tr")) {
                Elements cells = row.select("td");
                if (cells.size() < 2) {
                    continue;
                }
                int number = parseTableInteger(cells.get(0).text());
                if (number < 1 || number > 49 || found[number]) {
                    continue;
                }
                int count = parseTableInteger(cells.get(1).text());
                if (count < 0 || count > 50) {
                    throw new JSONException("Frecuencia fuera de rango en la estadística alternativa");
                }
                frequencies[number] = count;
                found[number] = true;
                foundCount++;
            }
            if (foundCount == 49) {
                int totalAppearances = 0;
                for (int number = 1; number < frequencies.length; number++) {
                    totalAppearances += frequencies[number];
                }
                if (totalAppearances != 300) {
                    throw new JSONException(
                            "La fuente alternativa no muestra estadísticas de 50 sorteos");
                }
                return new RecentLotteryStatistics(50, frequencies);
            }
        }
        throw new JSONException("No se encontraron frecuencias completas para los 49 números");
    }

    private static Draw parseDraw(JSONObject record, LotteryGame game) throws JSONException {
        String rawDate = firstString(record, "fecha_sorteo", "fecha");
        String date = normalizeDate(rawDate);
        String combination = record.isNull("combinacion") ? "" : record.optString("combinacion", "");
        Matcher matcher = DIGITS.matcher(combination);
        List<Integer> values = new ArrayList<>();
        while (matcher.find()) {
            values.add(Integer.parseInt(matcher.group()));
        }
        if (values.size() < 6) {
            throw new JSONException("La combinación recibida para " + date + " no tiene seis números");
        }

        int[] numbers = new int[6];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = values.get(i);
        }
        java.util.Arrays.sort(numbers);

        int complementary = values.size() > 6
                ? values.get(6)
                : extraNumber(record, "complementario", "complementario", true);
        int reintegro = values.size() > 7
                ? values.get(7)
                : extraNumber(record, "reintegro", "reintegro", false);
        return new Draw(game, date, numbers, complementary, reintegro);
    }

    private static String firstString(JSONObject object, String first, String second) throws JSONException {
        String value = object.isNull(first) ? "" : object.optString(first, "");
        if (value.isEmpty()) {
            value = object.isNull(second) ? "" : object.optString(second, "");
        }
        if (value.isEmpty()) {
            throw new JSONException("El resultado no incluye una fecha");
        }
        return value;
    }

    private static int extraNumber(
            JSONObject object, String field, String label, boolean required) throws JSONException {
        String value = object.isNull(field) ? "" : object.optString(field, "");
        Matcher matcher = DIGITS.matcher(value);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group());
        }
        if (value.isEmpty()) {
            if (!required) {
                return -1;
            }
            throw new JSONException("El resultado no incluye " + label);
        }
        throw new JSONException("El valor de " + label + " no es válido");
    }

    private static String normalizeDate(String value) throws JSONException {
        String trimmed = value.trim();
        String withoutWeekday = trimmed.contains(",")
                ? trimmed.substring(trimmed.indexOf(',') + 1).trim()
                : trimmed;
        String[] patterns = {"yyyyMMdd", "yyyy-MM-dd", "dd/MM/yyyy", "dd MMMM yyyy"};
        for (String pattern : patterns) {
            Locale locale = "dd MMMM yyyy".equals(pattern)
                    ? new Locale("es", "ES")
                    : Locale.US;
            SimpleDateFormat parser = new SimpleDateFormat(pattern, locale);
            parser.setLenient(false);
            try {
                Date date = parser.parse(
                        "dd MMMM yyyy".equals(pattern) ? withoutWeekday : trimmed);
                if (date != null) {
                    return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date);
                }
            } catch (ParseException ignored) {
            }
        }
        throw new JSONException("Formato de fecha no reconocido: " + value);
    }

    private static String fetchHtml(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("Accept", "text/html");
        connection.setRequestProperty("User-Agent", "BonoPrimi/1.0 (Android)");
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("La fuente alternativa respondió HTTP " + status);
            }
            return readBody(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    private static int parseFirstNumber(String text, String date) throws JSONException {
        Matcher matcher = DIGITS.matcher(text);
        if (!matcher.find()) {
            throw new JSONException("Número no válido en el sorteo " + date);
        }
        return Integer.parseInt(matcher.group());
    }

    private static int parseTableInteger(String text) throws JSONException {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException exception) {
            throw new JSONException("La tabla de estadísticas contiene un valor no numérico");
        }
    }

    private static String readBody(InputStream input) throws IOException {
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                body.append(line);
            }
        }
        return body.toString();
    }
}
