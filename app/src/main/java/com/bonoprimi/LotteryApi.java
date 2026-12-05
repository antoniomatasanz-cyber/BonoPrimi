package com.bonoprimi;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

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
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        String address = ENDPOINT + "?game_id=" + game.apiId +
                "&celebrados=true&fechaInicioInclusiva=" + game.firstDrawDate +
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

    private static Draw parseDraw(JSONObject record, LotteryGame game) throws JSONException {
        String rawDate = firstString(record, "fecha_sorteo", "fecha");
        String date = normalizeDate(rawDate);
        String combination = record.optString("combinacion", "");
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
                : extraNumber(record, "complementario", "complementario");
        int reintegro = values.size() > 7
                ? values.get(7)
                : extraNumber(record, "reintegro", "reintegro");
        return new Draw(game, date, numbers, complementary, reintegro);
    }

    private static String firstString(JSONObject object, String first, String second) throws JSONException {
        String value = object.optString(first, "");
        if (value.isEmpty()) {
            value = object.optString(second, "");
        }
        if (value.isEmpty()) {
            throw new JSONException("El resultado no incluye una fecha");
        }
        return value;
    }

    private static int extraNumber(JSONObject object, String field, String label) throws JSONException {
        String value = object.optString(field, "");
        Matcher matcher = DIGITS.matcher(value);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group());
        }
        if (value.isEmpty()) {
            throw new JSONException("El resultado no incluye " + label);
        }
        throw new JSONException("El valor de " + label + " no es válido");
    }

    private static String normalizeDate(String value) throws JSONException {
        String trimmed = value.trim();
        String[] patterns = {"yyyyMMdd", "yyyy-MM-dd", "dd/MM/yyyy"};
        for (String pattern : patterns) {
            SimpleDateFormat parser = new SimpleDateFormat(pattern, Locale.US);
            parser.setLenient(false);
            try {
                Date date = parser.parse(trimmed);
                if (date != null) {
                    return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date);
                }
            } catch (ParseException ignored) {
            }
        }
        throw new JSONException("Formato de fecha no reconocido: " + value);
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
