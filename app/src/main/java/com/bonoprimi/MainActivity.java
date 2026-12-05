package com.bonoprimi;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.database.sqlite.SQLiteException;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int BACKGROUND = Color.rgb(5, 23, 17);
    private static final int PANEL = Color.rgb(13, 43, 30);
    private static final int GREEN = Color.rgb(0, 205, 103);
    private static final int MAIN_BALL = Color.rgb(12, 171, 83);
    private static final int BLUE_BALL = Color.rgb(48, 101, 207);
    private static final int ORANGE_BALL = Color.rgb(229, 150, 21);
    private static final int TEXT = Color.rgb(241, 245, 242);
    private static final int MUTED = Color.rgb(168, 186, 177);
    private static final int ERROR = Color.rgb(255, 115, 115);
    private static final int BAR_BACKGROUND = Color.rgb(29, 59, 43);
    private final Random random = new SecureRandom();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Button> tabButtons = new ArrayList<>();
    private final List<SavedCombination> currentCombinations = new ArrayList<>();
    private DatabaseHelper database;
    private PinManager pinManager;
    private LotteryApi lotteryApi;
    private LinearLayout root;
    private FrameLayout content;
    private LotteryGame selectedGame = LotteryGame.PRIMITIVA;
    private GenerationStrategy selectedStrategy = GenerationStrategy.BALANCED;
    private int selectedMonths = 6;
    private int selectedStatisticsPeriod = 2;
    private int selectedBetCount = 4;
    private int activeTab;
    private String syncStatus = "Histórico pendiente de sincronizar.";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        database = new DatabaseHelper(this);
        pinManager = new PinManager(this);
        lotteryApi = new LotteryApi();
        showPinScreen(!pinManager.hasPin());
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        database.close();
        super.onDestroy();
    }

    private void showPinScreen(boolean createPin) {
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setGravity(Gravity.CENTER_HORIZONTAL);
        screen.setPadding(dp(28), dp(40), dp(28), dp(24));
        screen.setBackgroundColor(BACKGROUND);

        TextView logo = text("PrimiSimple Pro", 30, TEXT, true);
        logo.setGravity(Gravity.CENTER);
        screen.addView(logo, matchWrap());
        TextView subtitle = text(
                createPin ? "Crea un PIN para proteger la entrada" : "Introduce tu PIN",
                16, MUTED, false);
        subtitle.setGravity(Gravity.CENTER);
        screen.addView(subtitle, topMargin(matchWrap(), 12));

        EditText pinInput = pinField("PIN de 4 a 6 dígitos");
        screen.addView(pinInput, topMargin(matchWrap(), 28));

        EditText confirmationInput = null;
        if (createPin) {
            confirmationInput = pinField("Repite el PIN");
            screen.addView(confirmationInput, topMargin(matchWrap(), 12));
        }

        TextView message = text("", 14, Color.rgb(255, 115, 115), false);
        screen.addView(message, topMargin(matchWrap(), 12));

        EditText finalConfirmationInput = confirmationInput;
        Button enterButton = button(createPin ? "Crear PIN" : "Entrar", true);
        screen.addView(enterButton, topMargin(matchWrap(), 18));
        enterButton.setOnClickListener(view -> {
            String pin = pinInput.getText().toString();
            if (!pin.matches("\\d{4,6}")) {
                message.setText("El PIN debe tener entre 4 y 6 dígitos.");
                return;
            }
            try {
                if (createPin) {
                    if (!pin.equals(finalConfirmationInput.getText().toString())) {
                        message.setText("Los PIN no coinciden.");
                        return;
                    }
                    pinManager.setPin(pin);
                    showMainScreen();
                } else if (pinManager.verify(pin)) {
                    showMainScreen();
                } else {
                    message.setText("PIN incorrecto.");
                }
            } catch (GeneralSecurityException exception) {
                message.setText("No se pudo comprobar el PIN: " + exception.getMessage());
            }
        });
        setContentView(screen);
    }

    private EditText pinField(String hint) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setHint(hint);
        field.setHintTextColor(MUTED);
        field.setTextColor(TEXT);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        field.setPadding(dp(14), dp(10), dp(14), dp(10));
        field.setBackground(rounded(PANEL, BAR_BACKGROUND, dp(10)));
        return field;
    }

    private void showMainScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(8), dp(8), dp(2));
        TextView title = text("PrimiSimple Pro", 19, TEXT, true);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(44), 1));
        header.addView(gameSelector(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
        root.addView(header, matchWrap());

        TextView subtitle = text("6/49 + Complementario + Reintegro", 12, MUTED, false);
        root.addView(subtitle, horizontalPadding(topMargin(matchWrap(), 0), 14));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(8), dp(8), dp(8), dp(4));
        tabButtons.clear();
        String[] labels = {"Generador", "Histórico", "Estadísticas", "Guardadas"};
        for (int i = 0; i < labels.length; i++) {
            final int tab = i;
            Button tabButton = button(labels[i], i == activeTab);
            tabButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(40), 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            tabs.addView(tabButton, params);
            tabButtons.add(tabButton);
            tabButton.setOnClickListener(view -> showTab(tab));
        }
        root.addView(tabs, matchWrap());

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        showTab(activeTab);
    }

    private void showTab(int tab) {
        activeTab = tab;
        if (content == null) {
            return;
        }
        for (int i = 0; i < tabButtons.size(); i++) {
            tabButtons.get(i).setBackground(rounded(
                    i == tab ? GREEN : PANEL,
                    i == tab ? GREEN : PANEL,
                    dp(9)));
            tabButtons.get(i).setTextColor(i == tab ? BACKGROUND : TEXT);
        }
        content.removeAllViews();
        if (tab == 0) {
            content.addView(renderGenerator());
        } else if (tab == 1) {
            content.addView(renderHistory());
        } else if (tab == 2) {
            content.addView(renderStatistics());
        } else {
            content.addView(renderSaved());
        }
    }

    private View renderGenerator() {
        LinearLayout page = page();
        page.addView(sectionLabel("Histórico:"));
        page.addView(choiceRow(
                new String[]{"3 Meses", "6 Meses"},
                selectedMonths == 3 ? 0 : 1,
                index -> {
                    selectedMonths = index == 0 ? 3 : 6;
                    showTab(0);
                }));

        page.addView(sectionLabel("Estrategia"));
        String[] strategies = new String[GenerationStrategy.values().length];
        for (int i = 0; i < strategies.length; i++) {
            strategies[i] = GenerationStrategy.values()[i].label;
        }
        page.addView(choiceRow(strategies, selectedStrategy.ordinal(), index -> {
            selectedStrategy = GenerationStrategy.values()[index];
            showTab(0);
        }));

        page.addView(sectionLabel("Apuestas: " + selectedBetCount));
        page.addView(choiceRow(
                new String[]{"2", "4", "6", "8"},
                selectedBetCount / 2 - 1,
                index -> {
                    selectedBetCount = (index + 1) * 2;
                    showTab(0);
                }));

        Button updateHistory = button("Actualizar histórico", false);
        page.addView(updateHistory, topMargin(matchWrap(), 8));
        TextView status = text(syncStatus, 12, syncStatusColor(), false);
        page.addView(status, topMargin(matchWrap(), 4));
        updateHistory.setOnClickListener(view -> syncHistory());

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button generate = button("Generar", true);
        Button copy = button("Copiar", false);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0, dp(44), 1);
        actionParams.setMargins(0, dp(10), dp(6), 0);
        actions.addView(generate, actionParams);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(0, dp(44), 1);
        copyParams.setMargins(dp(6), dp(10), 0, 0);
        actions.addView(copy, copyParams);
        page.addView(actions);
        page.addView(text(
                "Caliente = top " + LotteryStatistics.HOT_NUMBER_LIMIT +
                        "; frío = los " + LotteryStatistics.COLD_NUMBER_LIMIT +
                        " menos frecuentes. Cada apuesta muestra apariciones y ausencias.",
                10, MUTED, false), topMargin(matchWrap(), 6));

        LinearLayout combinations = new LinearLayout(this);
        combinations.setOrientation(LinearLayout.VERTICAL);
        page.addView(combinations, topMargin(matchWrap(), 8));
        populateCombinations(combinations);
        generate.setOnClickListener(view -> generateCombinations(combinations, status));
        copy.setOnClickListener(view -> copyCombinations());
        return scroll(page);
    }

    private View renderHistory() {
        LinearLayout page = page();
        page.addView(sectionLabel("Resultados oficiales de " + selectedGame.displayName));
        Button updateHistory = button("Actualizar histórico", true);
        page.addView(updateHistory, topMargin(matchWrap(), 8));
        page.addView(text(syncStatus, 12, syncStatusColor(), false),
                topMargin(matchWrap(), 4));
        updateHistory.setOnClickListener(view -> syncHistory());

        List<Draw> draws = database.getDraws(selectedGame, 50);
        if (draws.isEmpty()) {
            page.addView(emptyState(
                    "Todavía no hay resultados guardados. Actualiza el histórico para descargarlos."));
        } else {
            page.addView(text("Últimos " + draws.size() + " sorteos", 12, MUTED, false),
                    topMargin(matchWrap(), 8));
            for (Draw draw : draws) {
                page.addView(drawCard(draw));
            }
        }
        return scroll(page);
    }

    private View renderStatistics() {
        LinearLayout page = page();
        page.addView(sectionLabel("Periodo (criterio oficial):"));
        Calendar calendar = Calendar.getInstance();
        int currentYear = calendar.get(Calendar.YEAR);
        page.addView(choiceRow(
                new String[]{"Total", Integer.toString(currentYear - 1),
                        Integer.toString(currentYear)},
                selectedStatisticsPeriod,
                index -> {
                    selectedStatisticsPeriod = index;
                    showTab(2);
                }));

        Button updateHistory = button("Actualizar histórico", false);
        page.addView(updateHistory, topMargin(matchWrap(), 8));
        TextView status = text(syncStatus, 12, syncStatusColor(), false);
        page.addView(status, topMargin(matchWrap(), 4));
        updateHistory.setOnClickListener(view -> syncHistory());

        List<Draw> draws = getStatisticsDraws();
        if (draws.isEmpty()) {
            page.addView(emptyState(
                    "No hay resultados guardados en este periodo. Actualiza el histórico para ver las estadísticas."));
            return scroll(page);
        }

        int[] frequencies = LotteryStatistics.countFrequencies(draws);
        int[] currentAbsences = LotteryStatistics.countCurrentAbsences(
                database.getDraws(selectedGame, 0));
        Integer[] numbers = orderedNumbers();
        Integer[] hottest = numbers.clone();
        Integer[] coldest = numbers.clone();
        Arrays.sort(hottest, Comparator
                .<Integer>comparingInt(number -> frequencies[number]).reversed()
                .thenComparingInt(number -> number));
        Arrays.sort(coldest, Comparator
                .<Integer>comparingInt(number -> frequencies[number])
                .thenComparingInt(number -> number));

        page.addView(text("Basado en " + draws.size() + " sorteos: " +
                        statisticsPeriodDescription(currentYear) + ".",
                11, MUTED, false), topMargin(matchWrap(), 6));
        LinearLayout hotPanel = panel();
        hotPanel.addView(text("Top 12 números más frecuentes (" +
                selectedGame.displayName + " - " +
                statisticsPeriodDescription(currentYear) + ")", 12, TEXT, true));
        int maxFrequency = Math.max(1, frequencies[hottest[0]]);
        for (int i = 0; i < LotteryStatistics.HOT_NUMBER_LIMIT; i++) {
            int number = hottest[i];
            hotPanel.addView(statisticBar(
                    number, frequencies[number], maxFrequency, draws.size(),
                    currentAbsences[number]));
        }
        page.addView(hotPanel, topMargin(matchWrap(), 10));

        int[] reintegroCounts = LotteryStatistics.countReintegros(draws);
        Integer[] reintegros = new Integer[10];
        for (int i = 0; i < reintegros.length; i++) {
            reintegros[i] = i;
        }
        Arrays.sort(reintegros, Comparator
                .<Integer>comparingInt(number -> reintegroCounts[number]).reversed()
                .thenComparingInt(number -> number));
        LinearLayout reintegroPanel = panel();
        reintegroPanel.addView(text("Reintegros más repetidos", 12, TEXT, true));
        LinearLayout reintegroRow = new LinearLayout(this);
        reintegroRow.setGravity(Gravity.CENTER);
        for (int i = 0; i < 5; i++) {
            int number = reintegros[i];
            reintegroRow.addView(frequencyBubble(
                    "R" + number, reintegroCounts[number], ORANGE_BALL));
        }
        reintegroPanel.addView(reintegroRow, topMargin(matchWrap(), 8));
        page.addView(reintegroPanel, topMargin(matchWrap(), 10));

        LinearLayout coldPanel = panel();
        coldPanel.addView(text("Números más fríos (menos salidos)", 12, TEXT, true));
        for (int i = 0; i < LotteryStatistics.COLD_NUMBER_LIMIT; i++) {
            int number = coldest[i];
            coldPanel.addView(statisticBar(
                    number, frequencies[number], maxFrequency, draws.size(),
                    currentAbsences[number]));
        }
        page.addView(coldPanel, topMargin(matchWrap(), 10));
        page.addView(text("La ausencia actual cuenta sorteos consecutivos desde la última aparición. " +
                        "Las frecuencias describen el pasado y no predicen resultados futuros.",
                12, MUTED, false), topMargin(matchWrap(), 12));
        return scroll(page);
    }

    private List<Draw> getStatisticsDraws() {
        if (selectedStatisticsPeriod == 0) {
            return database.getDraws(selectedGame, 0);
        }
        int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        int year = selectedStatisticsPeriod == 1 ? currentYear - 1 : currentYear;
        String firstDate = String.format(Locale.US, "%04d-01-01", year);
        String lastDate = selectedStatisticsPeriod == 1
                ? String.format(Locale.US, "%04d-12-31", year)
                : new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        return database.getDrawsBetween(selectedGame, firstDate, lastDate);
    }

    private String statisticsPeriodDescription(int currentYear) {
        if (selectedStatisticsPeriod == 0) {
            return "total histórico";
        }
        if (selectedStatisticsPeriod == 1) {
            return "año anterior (" + (currentYear - 1) + ")";
        }
        return "año en curso (" + currentYear + ")";
    }

    private View renderSaved() {
        LinearLayout page = page();
        page.addView(sectionLabel("Combinaciones guardadas"));
        List<SavedCombination> combinations =
                database.getSavedCombinations(selectedGame, 100);
        if (combinations.isEmpty()) {
            page.addView(emptyState("Las apuestas que generes se guardarán aquí."));
        } else {
            SimpleDateFormat formatter = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
            for (int i = 0; i < combinations.size(); i++) {
                SavedCombination combination = combinations.get(i);
                LinearLayout card = combinationCard(
                        i + 1,
                        combination,
                        formatter.format(new Date(combination.createdAt)));
                Button deleteButton = button("Borrar", false);
                card.addView(deleteButton, topMargin(matchWrap(), 8));
                deleteButton.setOnClickListener(view -> confirmDelete(combination));
                page.addView(card);
            }
        }
        return scroll(page);
    }

    private void populateCombinations(LinearLayout container) {
        container.removeAllViews();
        List<SavedCombination> combinations = new ArrayList<>(currentCombinations);
        if (combinations.isEmpty()) {
            container.addView(emptyState("Tus combinaciones generadas se guardarán aquí."));
            return;
        }
        List<Draw> draws = database.getDrawsSince(selectedGame, dateMonthsAgo(selectedMonths));
        int[] frequencies = LotteryStatistics.countFrequencies(draws);
        int[] currentAbsences = LotteryStatistics.countCurrentAbsences(
                database.getDraws(selectedGame, 0));
        SimpleDateFormat formatter = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
        for (int i = 0; i < combinations.size(); i++) {
            SavedCombination combination = combinations.get(i);
            container.addView(combinationCard(
                    i + 1,
                    combination,
                    formatter.format(new Date(combination.createdAt)),
                    frequencies,
                    draws.size(),
                    currentAbsences));
        }
    }

    private void generateCombinations(LinearLayout container, TextView status) {
        List<Draw> draws = database.getDrawsSince(selectedGame, dateMonthsAgo(selectedMonths));
        if ((selectedStrategy == GenerationStrategy.HOT ||
                selectedStrategy == GenerationStrategy.COLD) && draws.isEmpty()) {
            status.setText("Sin histórico para esta estrategia. Actualiza los resultados primero.");
            return;
        }

        int[] frequencies = LotteryStatistics.countFrequencies(draws);
        currentCombinations.clear();
        for (int i = 0; i < selectedBetCount; i++) {
            int[] numbers = CombinationGenerator.generateMainNumbers(
                    random, frequencies, selectedStrategy);
            int complementary = CombinationGenerator.generateComplementary(random, numbers);
            int reintegro = CombinationGenerator.generateReintegro(random);
            long id = database.saveCombination(selectedGame, numbers, complementary, reintegro);
            currentCombinations.add(new SavedCombination(
                    id, selectedGame, System.currentTimeMillis(), numbers, complementary, reintegro));
        }
        status.setText("Combinaciones guardadas en este dispositivo.");
        populateCombinations(container);
    }

    private void copyCombinations() {
        List<SavedCombination> combinations = currentCombinations.isEmpty()
                ? database.getSavedCombinations(selectedGame, selectedBetCount)
                : new ArrayList<>(currentCombinations);
        if (combinations.isEmpty()) {
            Toast.makeText(this, "No hay combinaciones para copiar.", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder text = new StringBuilder(selectedGame.displayName).append('\n');
        for (SavedCombination combination : combinations) {
            for (int i = 0; i < combination.numbers.length; i++) {
                if (i > 0) {
                    text.append(" - ");
                }
                text.append(String.format(Locale.US, "%02d", combination.numbers[i]));
            }
            text.append(" C").append(combination.complementary)
                    .append(" R").append(combination.reintegro).append('\n');
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Combinaciones", text.toString()));
        Toast.makeText(this, "Combinaciones copiadas.", Toast.LENGTH_SHORT).show();
    }

    private void confirmDelete(SavedCombination combination) {
        new AlertDialog.Builder(this)
                .setTitle("Borrar combinación")
                .setMessage("¿Quieres borrar esta combinación guardada? No se puede deshacer.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Borrar", (dialog, which) -> {
                    int deleted;
                    try {
                        deleted = database.deleteCombination(combination.id);
                    } catch (SQLiteException exception) {
                        Toast.makeText(this, "No se pudo borrar: " + exception.getMessage(),
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (deleted == 0) {
                        Toast.makeText(this, "No se encontró la combinación.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    for (int i = currentCombinations.size() - 1; i >= 0; i--) {
                        if (currentCombinations.get(i).id == combination.id) {
                            currentCombinations.remove(i);
                        }
                    }
                    Toast.makeText(this, "Combinación borrada.", Toast.LENGTH_SHORT).show();
                    showTab(3);
                })
                .show();
    }

    private void syncHistory() {
        syncStatus = "Actualizando sorteos celebrados de Bonoloto y La Primitiva...";
        showTab(activeTab);
        executor.execute(() -> {
            List<String> results = new ArrayList<>();
            int updatedGames = 0;
            for (LotteryGame game : LotteryGame.values()) {
                try {
                    List<Draw> draws = lotteryApi.fetchHistoricalDraws(game);
                    database.saveDraws(draws);
                    results.add(game.displayName + ": " + draws.size() + " sorteos");
                    updatedGames++;
                } catch (IOException | JSONException | SQLiteException exception) {
                    String message = exception.getMessage();
                    if (message == null || message.isEmpty()) {
                        message = exception.getClass().getSimpleName();
                    }
                    results.add(game.displayName + ": no se pudo actualizar (" + message + ")");
                }
            }
            String resultDetails = joinResults(results);
            String resultStatus;
            if (updatedGames == LotteryGame.values().length) {
                resultStatus = "Histórico actualizado. " + resultDetails;
            } else if (updatedGames == 0) {
                resultStatus = "No se pudo actualizar el histórico. " + resultDetails;
            } else {
                resultStatus = "Actualización parcial; se conservan los resultados guardados. " +
                        resultDetails;
            }
            runOnUiThread(() -> {
                if (!isFinishing()) {
                    syncStatus = resultStatus;
                    showTab(activeTab);
                }
            });
        });
    }

    private String joinResults(List<String> results) {
        StringBuilder joined = new StringBuilder();
        for (String result : results) {
            if (joined.length() > 0) {
                joined.append("; ");
            }
            joined.append(result);
        }
        return joined.toString();
    }

    private int syncStatusColor() {
        return syncStatus.startsWith("No se pudo") ||
                syncStatus.startsWith("Actualización parcial") ? ERROR : MUTED;
    }

    private LinearLayout gameSelector() {
        LinearLayout selector = new LinearLayout(this);
        selector.setGravity(Gravity.CENTER_VERTICAL);
        for (LotteryGame game : new LotteryGame[]{
                LotteryGame.PRIMITIVA, LotteryGame.BONOLOTO}) {
            Button gameButton = button(
                    game == LotteryGame.PRIMITIVA ? "Primitiva" : "Bonoloto",
                    game == selectedGame);
            gameButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            params.setMargins(dp(3), 0, 0, 0);
            selector.addView(gameButton, params);
            gameButton.setOnClickListener(view -> {
                if (selectedGame != game) {
                    selectedGame = game;
                    currentCombinations.clear();
                    showMainScreen();
                }
            });
        }
        return selector;
    }

    private LinearLayout choiceRow(String[] labels, int selected, SelectionListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            Button choice = button(labels[i], i == selected);
            choice.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(34), 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            row.addView(choice, params);
            choice.setOnClickListener(view -> listener.onSelected(index));
        }
        return row;
    }

    private LinearLayout combinationCard(int index, SavedCombination combination, String timestamp) {
        return combinationCard(index, combination, timestamp, null, 0, null);
    }

    private LinearLayout combinationCard(
            int index,
            SavedCombination combination,
            String timestamp,
            int[] frequencies,
            int totalDraws,
            int[] currentAbsences) {
        LinearLayout card = panel();
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text("Combinación #" + index, 12, MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        heading.addView(text(timestamp, 10, MUTED, false), wrapWrap());
        card.addView(heading);

        LinearLayout balls = new LinearLayout(this);
        balls.setGravity(Gravity.CENTER_VERTICAL);
        for (int number : combination.numbers) {
            int color = frequencies == null
                    ? MAIN_BALL
                    : frequencyColor(LotteryStatistics.classifyNumber(number, frequencies));
            balls.addView(numberBubble(String.format(Locale.US, "%02d", number), color));
        }
        balls.addView(numberBubble("C" + combination.complementary, BLUE_BALL));
        balls.addView(numberBubble("R" + combination.reintegro, ORANGE_BALL));
        card.addView(balls, topMargin(matchWrap(), 8));
        if (frequencies != null) {
            addFrequencyDetails(
                    card, combination.numbers, frequencies, totalDraws, currentAbsences);
        }
        card.setLayoutParams(topMargin(matchWrap(), 8));
        return card;
    }

    private void addFrequencyDetails(
            LinearLayout card,
            int[] numbers,
            int[] frequencies,
            int totalDraws,
            int[] currentAbsences) {
        card.addView(text(
                "Frecuencia de " + selectedMonths + " meses (" + totalDraws + " sorteos):",
                10, MUTED, true), topMargin(matchWrap(), 8));
        for (int number : numbers) {
            LotteryStatistics.FrequencyCategory category =
                    LotteryStatistics.classifyNumber(number, frequencies);
            String detail;
            if (category == LotteryStatistics.FrequencyCategory.NO_DATA) {
                detail = String.format(Locale.US, "%02d · Sin histórico disponible", number);
            } else {
                int appearances = frequencies[number];
                int misses = LotteryStatistics.countMisses(totalDraws, appearances);
                detail = String.format(
                        Locale.getDefault(),
                        "%02d · %s: salió %d veces; no salió en %d/%d sorteos; " +
                                "ausencia actual: %d",
                        number,
                        frequencyCategoryLabel(category),
                        appearances,
                        misses,
                        totalDraws,
                        currentAbsences[number]);
            }
            card.addView(text(detail, 10, frequencyColor(category), false),
                    topMargin(matchWrap(), 2));
        }
    }

    private String frequencyCategoryLabel(LotteryStatistics.FrequencyCategory category) {
        if (category == LotteryStatistics.FrequencyCategory.HOT) {
            return "Caliente";
        }
        if (category == LotteryStatistics.FrequencyCategory.COLD) {
            return "Frío";
        }
        if (category == LotteryStatistics.FrequencyCategory.NO_DATA) {
            return "Sin datos";
        }
        return "Intermedio";
    }

    private int frequencyColor(LotteryStatistics.FrequencyCategory category) {
        if (category == LotteryStatistics.FrequencyCategory.COLD) {
            return Color.rgb(107, 151, 185);
        }
        if (category == LotteryStatistics.FrequencyCategory.HOT) {
            return GREEN;
        }
        return category == LotteryStatistics.FrequencyCategory.NO_DATA ? MUTED : MAIN_BALL;
    }

    private View drawCard(Draw draw) {
        LinearLayout card = panel();
        card.addView(text(formatDate(draw.date), 12, TEXT, true));
        LinearLayout balls = new LinearLayout(this);
        balls.setGravity(Gravity.CENTER_VERTICAL);
        for (int number : draw.numbers) {
            balls.addView(numberBubble(String.format(Locale.US, "%02d", number), MAIN_BALL));
        }
        if (draw.complementary >= 0) {
            balls.addView(numberBubble("C" + draw.complementary, BLUE_BALL));
        }
        if (draw.reintegro >= 0) {
            balls.addView(numberBubble("R" + draw.reintegro, ORANGE_BALL));
        }
        card.addView(balls, topMargin(matchWrap(), 8));
        return topMargin(card, 8);
    }

    private View statisticBar(
            int number, int frequency, int maxFrequency, int totalDraws, int currentAbsence) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView numberView = text(String.format(Locale.US, "%02d", number), 11, TEXT, true);
        row.addView(numberView, new LinearLayout.LayoutParams(dp(26), dp(20)));

        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(maxFrequency);
        bar.setProgress(frequency);
        bar.setProgressTintList(ColorStateList.valueOf(GREEN));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(BAR_BACKGROUND));
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(0, dp(8), 1);
        barParams.setMargins(dp(4), 0, dp(6), 0);
        row.addView(bar, barParams);
        row.addView(text(frequency + "x", 10, MUTED, false),
                new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT));
        item.addView(row);
        int misses = LotteryStatistics.countMisses(totalDraws, frequency);
        item.addView(text(
                frequency + " apariciones; no salió en " + misses + " de " + totalDraws + " sorteos",
                9, MUTED, false), topMargin(matchWrap(), 1));
        item.addView(text(
                "Ausencia actual: " + currentAbsence + " sorteos consecutivos",
                9, MUTED, false), topMargin(matchWrap(), 1));
        return topMargin(item, 3);
    }

    private View frequencyBubble(String label, int count, int color) {
        LinearLayout item = new LinearLayout(this);
        item.setGravity(Gravity.CENTER);
        item.setOrientation(LinearLayout.VERTICAL);
        item.addView(numberBubble(label, color));
        item.addView(text(count + "x", 10, MUTED, false), topMargin(wrapWrap(), 2));
        return wrapFrequency(item);
    }

    private View wrapFrequency(View view) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        return wrapWithParams(view, params);
    }

    private View wrapWithParams(View view, LinearLayout.LayoutParams params) {
        view.setLayoutParams(params);
        return view;
    }

    private TextView numberBubble(String label, int color) {
        TextView bubble = text(label, 10, Color.WHITE, true);
        bubble.setGravity(Gravity.CENTER);
        bubble.setBackground(rounded(color, color, dp(24)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(31), dp(31));
        params.setMargins(dp(2), 0, dp(2), 0);
        bubble.setLayoutParams(params);
        return bubble;
    }

    private LinearLayout panel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(10), dp(9), dp(10), dp(9));
        panel.setBackground(rounded(PANEL, PANEL, dp(12)));
        return panel;
    }

    private View emptyState(String message) {
        TextView empty = text(message, 13, MUTED, false);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(14), dp(18), dp(14), dp(18));
        empty.setBackground(rounded(PANEL, PANEL, dp(12)));
        return topMargin(empty, 10);
    }

    private TextView sectionLabel(String value) {
        return text(value, 12, MUTED, true);
    }

    private LinearLayout page() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(10), dp(6), dp(10), dp(14));
        return page;
    }

    private ScrollView scroll(View contentView) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(contentView);
        return scroll;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        text.setTextColor(color);
        if (bold) {
            text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return text;
    }

    private Button button(String value, boolean primary) {
        Button button = new Button(this);
        button.setText(value);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setAllCaps(false);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setPadding(dp(6), 0, dp(6), 0);
        button.setTextColor(primary ? BACKGROUND : TEXT);
        button.setBackground(rounded(
                primary ? GREEN : PANEL,
                primary ? GREEN : PANEL,
                dp(9)));
        return button;
    }

    private GradientDrawable rounded(int fillColor, int strokeColor, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fillColor);
        drawable.setCornerRadius(radius);
        if (strokeColor != fillColor) {
            drawable.setStroke(dp(1), strokeColor);
        }
        return drawable;
    }

    private Integer[] orderedNumbers() {
        Integer[] numbers = new Integer[49];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = i + 1;
        }
        return numbers;
    }

    private String dateMonthsAgo(int months) {
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MONTH, -months);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.getTime());
    }

    private String formatDate(String date) {
        try {
            Date parsed = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date);
            return parsed == null ? date
                    : new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(parsed);
        } catch (java.text.ParseException exception) {
            return date;
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams topMargin(LinearLayout.LayoutParams params, int margin) {
        params.topMargin = dp(margin);
        return params;
    }

    private View topMargin(View view, int margin) {
        view.setLayoutParams(topMargin(matchWrap(), margin));
        return view;
    }

    private LinearLayout.LayoutParams horizontalPadding(
            LinearLayout.LayoutParams params, int padding) {
        params.leftMargin = dp(padding);
        params.rightMargin = dp(padding);
        return params;
    }

    private interface SelectionListener {
        void onSelected(int index);
    }
}
