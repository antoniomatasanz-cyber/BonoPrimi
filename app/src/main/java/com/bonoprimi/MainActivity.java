package com.bonoprimi;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.database.sqlite.SQLiteException;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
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
    private final int[] tabScrollPositions = new int[4];
    private final List<SavedCombination> currentCombinations = new ArrayList<>();
    private final List<Integer> ticketNumbers = new ArrayList<>();
    private int focusedTicketNumber;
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
        screen.setPadding(dp(24), dp(28), dp(24), dp(24));
        screen.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(4, 22, 17), Color.rgb(10, 48, 32)}));

        LinearLayout balls = new LinearLayout(this);
        balls.setGravity(Gravity.CENTER);
        balls.addView(pinNumberBall("6", MAIN_BALL));
        balls.addView(pinNumberBall("23", BLUE_BALL));
        balls.addView(pinNumberBall("49", ORANGE_BALL));
        screen.addView(balls, topMargin(matchWrap(), 8));
        TextView games = text("BONOLOTO  ·  LA PRIMITIVA", 12, GREEN, true);
        games.setGravity(Gravity.CENTER);
        games.setLetterSpacing(0.08f);
        screen.addView(games, topMargin(matchWrap(), 14));
        TextView logo = text("PrimiSimple Pro", 29, TEXT, true);
        logo.setGravity(Gravity.CENTER);
        screen.addView(logo, topMargin(matchWrap(), 3));
        TextView subtitle = text(
                "Tus sorteos y combinaciones,\nen un solo lugar.",
                15, MUTED, false);
        subtitle.setGravity(Gravity.CENTER);
        screen.addView(subtitle, topMargin(matchWrap(), 6));

        LinearLayout pinCard = new LinearLayout(this);
        pinCard.setOrientation(LinearLayout.VERTICAL);
        pinCard.setPadding(dp(16), dp(18), dp(16), dp(18));
        pinCard.setBackground(rounded(PANEL, BAR_BACKGROUND, dp(18)));
        pinCard.setElevation(dp(3));
        pinCard.addView(text(
                createPin ? "Crea tu acceso" : "Bienvenido",
                19, TEXT, true));
        pinCard.addView(text(
                createPin
                        ? "Elige un PIN de 4 a 6 dígitos para proteger la app."
                        : "Introduce tu PIN para continuar.",
                13, MUTED, false), topMargin(matchWrap(), 5));

        EditText pinInput = pinField("PIN de 4 a 6 dígitos");
        pinCard.addView(pinInput, topMargin(matchWrap(), 16));

        EditText confirmationInput = null;
        if (createPin) {
            confirmationInput = pinField("Repite el PIN");
            pinCard.addView(confirmationInput, topMargin(matchWrap(), 10));
        }

        TextView message = text("", 14, Color.rgb(255, 115, 115), false);
        message.setGravity(Gravity.CENTER);
        pinCard.addView(message, topMargin(matchWrap(), 8));

        EditText finalConfirmationInput = confirmationInput;
        Button enterButton = button(createPin ? "Crear PIN" : "Entrar", true);
        enterButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        enterButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams enterParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        enterParams.topMargin = dp(14);
        pinCard.addView(enterButton, enterParams);
        screen.addView(pinCard, topMargin(matchWrap(), 24));

        TextView footer = text(
                "Acceso protegido para tus datos de juego",
                11, MUTED, false);
        footer.setGravity(Gravity.CENTER);
        screen.addView(footer, topMargin(matchWrap(), 16));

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
                    showWelcomeThenMain();
                } else if (pinManager.verify(pin)) {
                    showWelcomeThenMain();
                } else {
                    message.setText("PIN incorrecto.");
                }
            } catch (GeneralSecurityException exception) {
                message.setText("No se pudo comprobar el PIN: " + exception.getMessage());
            }
        });
        enterAnimation(balls);
        enterAnimation(pinCard, 90);
        enterAnimation(footer, 180);
        setContentView(screen);
    }

    private EditText pinField(String hint) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setHint(hint);
        field.setHintTextColor(MUTED);
        field.setTextColor(TEXT);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        field.setGravity(Gravity.CENTER);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        field.setPadding(dp(14), dp(12), dp(14), dp(12));
        field.setBackground(rounded(PANEL, BAR_BACKGROUND, dp(10)));
        return field;
    }

    private TextView pinNumberBall(String number, int color) {
        TextView ball = text(number, 16, TEXT, true);
        ball.setGravity(Gravity.CENTER);
        ball.setBackground(rounded(color, color, dp(24)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(44), dp(44));
        params.setMargins(dp(5), 0, dp(5), 0);
        ball.setLayoutParams(params);
        return ball;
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
        root.addView(header, matchWrap());

        TextView subtitle = text(
                "Bonoloto y La Primitiva · 6/49 + Complementario + Reintegro",
                12, MUTED, false);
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
        syncHistory();
    }

    private void showWelcomeThenMain() {
        LinearLayout welcome = new LinearLayout(this);
        welcome.setOrientation(LinearLayout.VERTICAL);
        welcome.setGravity(Gravity.CENTER_HORIZONTAL);
        welcome.setPadding(dp(24), dp(28), dp(24), dp(24));
        welcome.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(4, 22, 17), Color.rgb(10, 48, 32)}));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        TextView gamesLabel = text("BONOLOTO  ·  LA PRIMITIVA", 12, GREEN, true);
        content.addView(gamesLabel);
        TextView title = text("Todo sobre\ntus sorteos", 34, TEXT, true);
        content.addView(title, topMargin(matchWrap(), 12));
        TextView intro = text("Una forma sencilla de consultar resultados y organizar tus combinaciones.",
                16, MUTED, false);
        intro.setLineSpacing(dp(4), 1f);
        content.addView(intro, topMargin(matchWrap(), 10));

        View featureHistory = welcomeFeature("01", "Histórico",
                "Revisa los últimos sorteos y abre la web oficial de SELAE.");
        content.addView(featureHistory, topMargin(matchWrap(), 28));
        View featureStatistics = welcomeFeature("02", "Estadísticas",
                "Explora frecuencias y ausencias de los números.");
        content.addView(featureStatistics, topMargin(matchWrap(), 10));
        View featureCombinations = welcomeFeature("03", "Tus combinaciones",
                "Genera, guarda y consulta tus apuestas.");
        content.addView(featureCombinations, topMargin(matchWrap(), 10));
        welcome.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        Button start = button("Entrar a la app", true);
        welcome.addView(start, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        start.setOnClickListener(view -> showMainScreen());
        enterAnimation(gamesLabel);
        enterAnimation(title, 40);
        enterAnimation(intro, 80);
        enterAnimation(featureHistory, 130);
        enterAnimation(featureStatistics, 190);
        enterAnimation(featureCombinations, 250);
        enterAnimation(start, 330);
        setContentView(welcome);
    }

    private View welcomeFeature(String number, String title, String detail) {
        LinearLayout card = panel();
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = text(number, 14, GREEN, true);
        badge.setGravity(Gravity.CENTER);
        card.addView(badge, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(10), 0, 0, 0);
        copy.addView(text(title, 15, TEXT, true));
        TextView body = text(detail, 12, MUTED, false);
        body.setLineSpacing(dp(2), 1f);
        copy.addView(body, topMargin(matchWrap(), 3));
        card.addView(copy, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return card;
    }

    private void showTab(int tab) {
        if (content != null && content.getChildCount() > 0) {
            View currentPage = content.getChildAt(0);
            if (currentPage instanceof ScrollView && activeTab >= 0 && activeTab < tabScrollPositions.length) {
                tabScrollPositions[activeTab] = currentPage.getScrollY();
            }
        }
        boolean tabChanged = tab != activeTab || content == null || content.getChildCount() == 0;
        activeTab = tab;
        if (content == null) {
            return;
        }
        for (int i = 0; i < tabButtons.size(); i++) {
            tabButtons.get(i).setBackground(rippled(rounded(
                    i == tab ? GREEN : PANEL,
                    i == tab ? GREEN : PANEL,
                    dp(9))));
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
        if (tabChanged && content.getChildCount() > 0) {
            enterAnimation(content.getChildAt(0));
        }
        final int restoreY = tabScrollPositions[tab];
        if (restoreY > 0 && content.getChildAt(0) instanceof ScrollView) {
            final ScrollView scrollView = (ScrollView) content.getChildAt(0);
            scrollView.getViewTreeObserver().addOnGlobalLayoutListener(
                    new ViewTreeObserver.OnGlobalLayoutListener() {
                        @Override
                        public void onGlobalLayout() {
                            scrollView.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                            if (scrollView.getScrollY() != restoreY) {
                                scrollView.scrollTo(0, restoreY);
                            }
                        }
                    });
        }
    }

    private String errorMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isEmpty()
                ? exception.getClass().getSimpleName()
                : message;
    }

    private View renderGenerator() {
        LinearLayout page = page();
        addGameSelector(page, 0);
        page.addView(sectionLabel("Periodo de datos para generar:"));
        page.addView(choiceRow(
                new String[]{"3 Meses", "6 Meses"},
                selectedMonths == 3 ? 0 : 1,
                index -> {
                    selectedMonths = index == 0 ? 3 : 6;
                    showTab(0);
                }));

        page.addView(sectionLabel("Tu boleto · elige 6 números"), topMargin(matchWrap(), 10));
        page.addView(renderTicketPicker());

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

    private View renderTicketPicker() {
        LinearLayout ticket = panel();
        int[] ticketFrequencies = LotteryStatistics.countFrequencies(
                database.getDrawsSince(selectedGame, dateMonthsAgo(selectedMonths)));
        ticket.addView(text(ticketNumbers.size() + " de 6 números seleccionados", 12, TEXT, true));
        ticket.addView(text("Colores según frecuencia: rojo caliente · azul frío · " +
                "verde neutral · gris sin datos", 10, MUTED, false),
                topMargin(matchWrap(), 3));
        ticket.addView(text("Estadísticas calculadas para " + statisticsPeriodDescription() + ".",
                10, MUTED, false), topMargin(matchWrap(), 2));
        LinearLayout picked = new LinearLayout(this);
        picked.setGravity(Gravity.CENTER);
        for (int i = 0; i < 6; i++) {
            int selected = i < ticketNumbers.size() ? ticketNumbers.get(i) : 0;
            int color = selected == 0 ? PANEL : ticketNumberColor(selected, ticketFrequencies);
            TextView slot = numberBubble(selected == 0 ? "·"
                    : String.format(Locale.US, "%02d", selected), color);
            picked.addView(slot);
        }
        ticket.addView(picked, topMargin(matchWrap(), 8));

        for (int row = 0; row < 7; row++) {
            LinearLayout numberRow = new LinearLayout(this);
            numberRow.setGravity(Gravity.CENTER);
            for (int col = 1; col <= 7; col++) {
                int number = row * 7 + col;
                Button ball = button(String.format(Locale.US, "%02d", number), ticketNumbers.contains(number));
                int ballColor = ticketNumberColor(number, ticketFrequencies);
                boolean isSelected = ticketNumbers.contains(number);
                int strokeColor = isSelected ? Color.WHITE : ballColor;
                int strokeWidth = isSelected ? 3 : 1;
                ball.setBackground(rounded(ballColor, strokeColor, dp(9), strokeWidth));
                ball.setTextColor(Color.WHITE);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(40), 1f);
                params.setMargins(dp(2), dp(2), dp(2), dp(2));
                numberRow.addView(ball, params);
                ball.setOnClickListener(view -> {
                    focusedTicketNumber = number;
                    if (ticketNumbers.contains(number)) ticketNumbers.remove(Integer.valueOf(number));
                    else if (ticketNumbers.size() < 6) ticketNumbers.add(number);
                    showTab(0);
                });
            }
            ticket.addView(numberRow);
        }

        LinearLayout ticketActions = new LinearLayout(this);
        ticketActions.setOrientation(LinearLayout.HORIZONTAL);
        Button saveTicket = button("Guardar combinación", ticketNumbers.size() == 6);
        Button randomFill = button("Aleatorio", false);
        Button clearTicket = button("Limpiar", false);
        ticketActions.addView(saveTicket, new LinearLayout.LayoutParams(0, dp(44), 1.2f));
        LinearLayout.LayoutParams randomParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
        randomParams.leftMargin = dp(5);
        ticketActions.addView(randomFill, randomParams);
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
        clearParams.leftMargin = dp(5);
        ticketActions.addView(clearTicket, clearParams);
        ticket.addView(ticketActions, topMargin(matchWrap(), 12));
        saveTicket.setEnabled(ticketNumbers.size() == 6);
        saveTicket.setOnClickListener(view -> saveTicketCombination());
        randomFill.setOnClickListener(view -> {
            ticketNumbers.clear();
            while (ticketNumbers.size() < 6) {
                int number = random.nextInt(49) + 1;
                if (!ticketNumbers.contains(number)) ticketNumbers.add(number);
            }
            java.util.Collections.sort(ticketNumbers);
            focusedTicketNumber = 0;
            showTab(0);
        });
        clearTicket.setEnabled(!ticketNumbers.isEmpty() || focusedTicketNumber > 0);
        clearTicket.setOnClickListener(view -> {
            ticketNumbers.clear();
            focusedTicketNumber = 0;
            showTab(0);
        });
        if (!ticketNumbers.isEmpty() || focusedTicketNumber > 0) {
            List<Draw> draws = database.getDrawsSince(selectedGame, dateMonthsAgo(selectedMonths));
            int[] frequencies = LotteryStatistics.countFrequencies(draws);
            int[] absences = LotteryStatistics.countCurrentAbsences(database.getDraws(selectedGame, 0));
            ticket.addView(sectionLabel("Estadísticas de la combinación"),
                    topMargin(matchWrap(), 8));
            List<Integer> numbersToShow = ticketNumbers.isEmpty()
                    ? java.util.Collections.singletonList(focusedTicketNumber)
                    : new ArrayList<>(ticketNumbers);
            for (int n : numbersToShow) {
                LotteryStatistics.FrequencyCategory category =
                        LotteryStatistics.classifyNumber(n, frequencies);
                String label = category == LotteryStatistics.FrequencyCategory.HOT
                        ? "Caliente" : category == LotteryStatistics.FrequencyCategory.COLD
                        ? "Frío" : category == LotteryStatistics.FrequencyCategory.NO_DATA
                        ? "Sin datos" : "Neutral";
                ticket.addView(statisticBallView(n, frequencies[n], draws.size(), absences[n],
                        frequencyColor(category), label));
            }
        }
        return ticket;
    }

    private int ticketNumberColor(int number, int[] frequencies) {
        return frequencyColor(LotteryStatistics.classifyNumber(number, frequencies));
    }

    private void saveTicketCombination() {
        if (ticketNumbers.size() != 6) return;
        int[] numbers = new int[6];
        for (int i = 0; i < numbers.length; i++) numbers[i] = ticketNumbers.get(i);
        Arrays.sort(numbers);
        long id = database.saveCombination(selectedGame, numbers, -1, -1);
        currentCombinations.add(new SavedCombination(id, selectedGame,
                System.currentTimeMillis(), numbers, -1, -1));
        Toast.makeText(this, "Combinación guardada.", Toast.LENGTH_SHORT).show();
        ticketNumbers.clear();
        showTab(0);
    }

    private View renderHistory() {
        LinearLayout page = page();
        addGameSelector(page, 1);
        page.addView(sectionLabel("Histórico de " + selectedGame.displayName));
        Button updateHistory = button("Actualizar histórico", true);
        page.addView(updateHistory, topMargin(matchWrap(), 8));
        page.addView(text(syncStatus, 12, syncStatusColor(), false),
                topMargin(matchWrap(), 4));
        TextView officialLink = text("Loterías y Apuestas del Estado ↗", 13, GREEN, true);
        officialLink.setPaintFlags(officialLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        officialLink.setClickable(true);
        officialLink.setOnClickListener(view -> startActivity(new Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.loteriasyapuestas.es/"))));
        page.addView(officialLink, topMargin(matchWrap(), 6));
        addHistorySourceNote(page);
        updateHistory.setOnClickListener(view -> syncHistory());

        List<Draw> draws = database.getDraws(selectedGame, 50);
        if (draws.isEmpty()) {
            page.addView(emptyState(
                    "Todavía no hay resultados guardados. Actualiza el histórico para descargarlos."));
        } else {
            int[] frequencies = LotteryStatistics.countFrequencies(
                    database.getDraws(selectedGame, 0));
            page.addView(text(
                    "Mostrando " + draws.size() + " resultados recientes de " +
                            selectedGame.displayName + " (máximo 50).",
                    12, MUTED, false),
                    topMargin(matchWrap(), 8));
            for (Draw draw : draws) {
                page.addView(drawCard(draw, frequencies));
            }
        }
        return scroll(page);
    }

    private View renderStatistics() {
        LinearLayout page = page();
        addGameSelector(page, 2);
        page.addView(sectionLabel("Estadísticas de " + selectedGame.displayName));
        page.addView(text("Periodo de antigüedad de sorteos:", 12, MUTED, false),
                topMargin(matchWrap(), 6));
        page.addView(choiceRow(
                new String[]{"1 Mes", "3 Meses", "6 Meses"},
                selectedStatisticsPeriod,
                index -> {
                    selectedStatisticsPeriod = index;
                    showTab(2);
                }));

        List<Draw> draws = getStatisticsDraws();
        if (draws.isEmpty()) {
            page.addView(emptyState(
                    "No hay resultados guardados en este periodo. Actualiza el histórico en la pestaña de Histórico."));
            return scroll(page);
        }

        int[] frequencies = LotteryStatistics.countFrequencies(draws);
        int[] currentAbsences = LotteryStatistics.countCurrentAbsences(
                database.getDraws(selectedGame, 0));
        Integer[] numbers = orderedNumbers();
        Integer[] hottest = numbers.clone();
        Integer[] coldest = numbers.clone();
        Arrays.sort(hottest, (a, b) -> {
            int diff = Integer.compare(frequencies[b], frequencies[a]);
            return diff != 0 ? diff : Integer.compare(a, b);
        });
        Arrays.sort(coldest, (a, b) -> {
            int diff = Integer.compare(frequencies[a], frequencies[b]);
            return diff != 0 ? diff : Integer.compare(a, b);
        });

        page.addView(text("Basado en " + draws.size() + " sorteos: " +
                        statisticsPeriodDescription() + ".",
                11, MUTED, false), topMargin(matchWrap(), 6));

        int hotLimit = Math.min(LotteryStatistics.HOT_NUMBER_LIMIT, hottest.length);
        LinearLayout hotPanel = panel();
        hotPanel.addView(text("Top " + LotteryStatistics.HOT_NUMBER_LIMIT + " números más frecuentes (" +
                statisticsPeriodDescription() + ")", 12, TEXT, true));
        addStatisticsColumns(hotPanel, hottest, hotLimit, frequencies, currentAbsences,
                Color.rgb(220, 50, 50));
        page.addView(hotPanel, topMargin(matchWrap(), 10));

        int coldLimit = Math.min(LotteryStatistics.COLD_NUMBER_LIMIT, coldest.length);
        LinearLayout coldPanel = panel();
        coldPanel.addView(text("Top " + LotteryStatistics.COLD_NUMBER_LIMIT + " números más fríos (" +
                statisticsPeriodDescription() + ")", 12, TEXT, true));
        addStatisticsColumns(coldPanel, coldest, coldLimit, frequencies, currentAbsences,
                Color.rgb(48, 101, 207));
        page.addView(coldPanel, topMargin(matchWrap(), 10));

        if (selectedGame == LotteryGame.PRIMITIVA) {
            int[] reintegroCounts = LotteryStatistics.countReintegros(draws);
            Integer[] digits = new Integer[10];
            for (int digit = 0; digit < 10; digit++) {
                digits[digit] = digit;
            }
            Arrays.sort(digits, (a, b) -> {
                int diff = Integer.compare(reintegroCounts[b], reintegroCounts[a]);
                return diff != 0 ? diff : Integer.compare(a, b);
            });
            int reintegroLimit = digits.length;
            LinearLayout reintegroPanel = panel();
            reintegroPanel.addView(text("Top reintegros (" +
                    statisticsPeriodDescription() + ")", 12, TEXT, true));
            addReintegroColumns(reintegroPanel, digits, reintegroLimit, reintegroCounts,
                    ORANGE_BALL);
            page.addView(reintegroPanel, topMargin(matchWrap(), 10));
        }
        return scroll(page);
    }

    private void addReintegroColumns(
            LinearLayout panel,
            Integer[] digits,
            int limit,
            int[] reintegroCounts,
            int color) {
        LinearLayout columns = new LinearLayout(this);
        columns.setOrientation(LinearLayout.HORIZONTAL);
        columns.setGravity(Gravity.TOP);
        int columnCount = (limit + 3) / 4;
        for (int columnIndex = 0; columnIndex < columnCount; columnIndex++) {
            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams columnParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            columns.addView(column, columnParams);
            for (int row = 0; row < 4; row++) {
                int index = columnIndex * 4 + row;
                if (index >= limit) break;
                int digit = digits[index];
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setGravity(Gravity.CENTER_HORIZONTAL);
                item.setPadding(0, dp(7), 0, dp(5));
                item.addView(numberBubble(String.format(Locale.US, "%01d", digit), color));
                TextView count = text(reintegroCounts[digit] + " veces", 9, MUTED, false);
                count.setGravity(Gravity.CENTER);
                item.addView(count, topMargin(wrapWrap(), 2));
                column.addView(item, matchWrap());
            }
        }
        panel.addView(columns, topMargin(matchWrap(), 5));
    }

    private void addStatisticsColumns(
            LinearLayout panel,
            Integer[] sortedNumbers,
            int limit,
            int[] frequencies,
            int[] currentAbsences,
            int color) {
        LinearLayout columns = new LinearLayout(this);
        columns.setOrientation(LinearLayout.HORIZONTAL);
        columns.setGravity(Gravity.TOP);
        int columnCount = (limit + 3) / 4;
        for (int columnIndex = 0; columnIndex < columnCount; columnIndex++) {
            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams columnParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            columns.addView(column, columnParams);
            for (int row = 0; row < 4; row++) {
                int index = columnIndex * 4 + row;
                if (index >= limit) break;
                int number = sortedNumbers[index];
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setGravity(Gravity.CENTER_HORIZONTAL);
                item.setPadding(0, dp(7), 0, dp(5));
                item.addView(numberBubble(String.format(Locale.US, "%02d", number), color));
                TextView frequency = text(frequencies[number] + " veces", 9, MUTED, false);
                frequency.setGravity(Gravity.CENTER);
                item.addView(frequency, topMargin(wrapWrap(), 2));
                TextView absence = text("Aus. " + currentAbsences[number], 8, MUTED, false);
                absence.setGravity(Gravity.CENTER);
                item.addView(absence, topMargin(wrapWrap(), 1));
                column.addView(item, matchWrap());
            }
        }
        panel.addView(columns, topMargin(matchWrap(), 5));
    }

    private List<Draw> getStatisticsDraws() {
        int months = selectedStatisticsPeriod == 0 ? 1 : (selectedStatisticsPeriod == 1 ? 3 : 6);
        return database.getDrawsSince(selectedGame, dateMonthsAgo(months));
    }

    private String statisticsPeriodDescription() {
        if (selectedStatisticsPeriod == 0) {
            return "último mes";
        }
        if (selectedStatisticsPeriod == 1) {
            return "últimos 3 meses";
        }
        return "últimos 6 meses";
    }

    private void addHistorySourceNote(LinearLayout page) {
        HistorySourceInfo sourceInfo = database.getHistorySourceInfo(selectedGame);
        if (sourceInfo == null) {
            return;
        }
        String message;
        if ("Combinación Ganadora".equals(sourceInfo.source)) {
            message = "Fuente alternativa: Combinación Ganadora. " +
                    sourceInfo.recentDrawCount + " resultados recientes consultados.";
            if (sourceInfo.recentStatistics == null) {
                message += " Sus estadísticas de 50 sorteos no están disponibles.";
            } else {
                message += " Estadísticas disponibles para los últimos " +
                        sourceInfo.recentStatistics.drawCount +
                        " sorteos; esto no completa el histórico ni los periodos anuales.";
            }
        } else {
            message = "Última fuente: SELAE (" + sourceInfo.recentDrawCount + " sorteos recibidos).";
        }
        page.addView(text(message, 11, MUTED, false), topMargin(matchWrap(), 4));
    }

    private View renderSaved() {
        LinearLayout page = page();
        addGameSelector(page, 3);
        page.addView(sectionLabel("Combinaciones guardadas · " + selectedGame.displayName));
        List<SavedCombination> combinations =
                database.getSavedCombinations(selectedGame, 100);
        if (combinations.isEmpty()) {
            page.addView(emptyState("Aquí aparecen las combinaciones que guardes explícitamente."));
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
            container.addView(emptyState("Genera apuestas o elige seis números en tu boleto."));
            return;
        }
        List<Draw> draws = database.getDrawsSince(selectedGame, dateMonthsAgo(selectedMonths));
        int[] frequencies = LotteryStatistics.countFrequencies(draws);
        SimpleDateFormat formatter = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
        Button removeAll = button("Quitar todas del generador", false);
        removeAll.setOnClickListener(view -> {
            currentCombinations.clear();
            populateCombinations(container);
        });
        container.addView(removeAll, topMargin(matchWrap(), 4));
        for (int i = 0; i < combinations.size(); i++) {
            SavedCombination combination = combinations.get(i);
            LinearLayout card = combinationCard(
                    i + 1,
                    combination,
                    formatter.format(new Date(combination.createdAt)),
                    frequencies);
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            final int combinationIndex = i;
            if (combination.id < 0) {
                Button save = button("Guardar", true);
                actions.addView(save, new LinearLayout.LayoutParams(0, dp(42), 1f));
                save.setOnClickListener(view -> {
                    SavedCombination pending = currentCombinations.get(combinationIndex);
                    long id = database.saveCombination(pending.game, pending.numbers,
                            pending.complementary, pending.reintegro);
                    currentCombinations.set(combinationIndex, new SavedCombination(
                            id, pending.game, System.currentTimeMillis(), pending.numbers,
                            pending.complementary, pending.reintegro));
                    Toast.makeText(this, "Combinación guardada.", Toast.LENGTH_SHORT).show();
                    populateCombinations(container);
                });
            } else {
                TextView saved = text("✓ Guardada", 12, GREEN, true);
                saved.setGravity(Gravity.CENTER);
                actions.addView(saved, new LinearLayout.LayoutParams(0, dp(42), 1f));
            }
            Button remove = button("Quitar del generador", false);
            LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(0, dp(42), 1f);
            removeParams.leftMargin = dp(8);
            actions.addView(remove, removeParams);
            remove.setOnClickListener(view -> {
                currentCombinations.remove(combinationIndex);
                populateCombinations(container);
            });
            card.addView(actions, topMargin(matchWrap(), 8));
            container.addView(card);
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
            currentCombinations.add(new SavedCombination(
                    -1, selectedGame, System.currentTimeMillis(), numbers, complementary, reintegro));
        }
        status.setText("Combinaciones generadas. Guárdalas individualmente si quieres conservarlas.");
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
            if (combination.complementary >= 0) text.append(" C").append(combination.complementary);
            if (combination.reintegro >= 0) text.append(" R").append(combination.reintegro);
            text.append('\n');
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
            int fallbackGames = 0;
            int failedGames = 0;
            for (LotteryGame game : LotteryGame.values()) {
                List<Draw> officialDraws = null;
                String officialFailure;
                try {
                    officialDraws = lotteryApi.fetchHistoricalDraws(game);
                    if (officialDraws.isEmpty()) {
                        throw new IOException("SELAE devolvió el histórico vacío");
                    }
                    officialFailure = null;
                } catch (IOException | JSONException exception) {
                    officialFailure = errorMessage(exception);
                }

                if (officialDraws != null) {
                    try {
                        database.saveDraws(officialDraws);
                        database.saveHistorySourceInfo(game, new HistorySourceInfo(
                                "SELAE", officialDraws.size(), null));
                        results.add(game.displayName + ": " + officialDraws.size() +
                                " sorteos de SELAE");
                        updatedGames++;
                    } catch (SQLiteException exception) {
                        results.add(game.displayName + ": no se pudieron guardar los datos (" +
                                errorMessage(exception) + ")");
                        failedGames++;
                    }
                    continue;
                }

                List<Draw> recentDraws = null;
                RecentLotteryStatistics recentStatistics = null;
                String drawsFailure = null;
                String statisticsFailure = null;
                try {
                    recentDraws = lotteryApi.fetchRecentDraws(game);
                } catch (IOException | JSONException exception) {
                    drawsFailure = errorMessage(exception);
                }
                try {
                    recentStatistics = lotteryApi.fetchRecentStatistics(game);
                } catch (IOException | JSONException exception) {
                    statisticsFailure = errorMessage(exception);
                }
                if (recentDraws == null && recentStatistics == null) {
                    results.add(game.displayName + ": falló SELAE (" + officialFailure +
                            ") y el respaldo (" + drawsFailure + "; " + statisticsFailure + ")");
                    failedGames++;
                    continue;
                }
                int recentDrawCount = recentDraws == null ? 0 : recentDraws.size();
                try {
                    if (recentDraws != null) {
                        database.saveRecentDraws(recentDraws);
                    }
                    database.saveHistorySourceInfo(game, new HistorySourceInfo(
                            "Combinación Ganadora", recentDrawCount, recentStatistics));
                    String details = recentDrawCount > 0
                            ? recentDrawCount + " resultados recientes"
                            : "resultados recientes no disponibles";
                    details += recentStatistics == null
                            ? "; estadísticas de 50 sorteos no disponibles"
                            : "; estadísticas de " + recentStatistics.drawCount + " sorteos";
                    results.add(game.displayName + ": respaldo de Combinación Ganadora (" +
                            details + "). SELAE: " + officialFailure);
                    updatedGames++;
                    fallbackGames++;
                } catch (SQLiteException exception) {
                    results.add(game.displayName + ": no se pudo guardar el respaldo (" +
                            errorMessage(exception) + ")");
                    failedGames++;
                }
            }
            String resultDetails = joinResults(results);
            String resultStatus;
            if (failedGames == 0 && fallbackGames == 0) {
                resultStatus = "Histórico actualizado desde SELAE. " + resultDetails;
            } else if (failedGames == 0) {
                resultStatus = "SELAE no disponible para uno o más juegos; se usó respaldo reciente. " +
                        resultDetails;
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
                syncStatus.startsWith("Actualización parcial") ||
                syncStatus.startsWith("SELAE no disponible") ? ERROR : MUTED;
    }

    private void addGameSelector(LinearLayout page, int tab) {
        page.addView(sectionLabel("Juego"));
        page.addView(choiceRow(
                new String[]{"La Primitiva", "Bonoloto"},
                selectedGame == LotteryGame.PRIMITIVA ? 0 : 1,
                index -> {
                    LotteryGame game = index == 0
                            ? LotteryGame.PRIMITIVA
                            : LotteryGame.BONOLOTO;
                    if (selectedGame != game) {
                        selectedGame = game;
                        currentCombinations.clear();
                    }
                    showTab(tab);
                }));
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
        List<Draw> draws = database.getDrawsSince(selectedGame, dateMonthsAgo(selectedMonths));
        int[] frequencies = LotteryStatistics.countFrequencies(draws);
        return combinationCard(index, combination, timestamp, frequencies);
    }

    private LinearLayout combinationCard(
            int index,
            SavedCombination combination,
            String timestamp,
            int[] frequencies) {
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
            int freq = frequencies == null || number >= frequencies.length ? 0 : frequencies[number];
            balls.addView(frequencyNumberItem(number, color, freq));
        }
        if (combination.complementary >= 0) {
            balls.addView(numberBubble("C" + combination.complementary, BLUE_BALL));
        }
        if (combination.reintegro >= 0) {
            balls.addView(numberBubble("R" + combination.reintegro, ORANGE_BALL));
        }
        card.addView(balls, topMargin(matchWrap(), 8));
        card.setLayoutParams(topMargin(matchWrap(), 8));
        return card;
    }

    private int frequencyColor(LotteryStatistics.FrequencyCategory category) {
        if (category == LotteryStatistics.FrequencyCategory.COLD) {
            return Color.rgb(48, 101, 207);
        }
        if (category == LotteryStatistics.FrequencyCategory.HOT) {
            return Color.rgb(220, 50, 50);
        }
        return category == LotteryStatistics.FrequencyCategory.NO_DATA ? MUTED : MAIN_BALL;
    }

    private View drawCard(Draw draw, int[] frequencies) {
        LinearLayout card = panel();
        card.addView(text(formatDate(draw.date), 12, TEXT, true));
        LinearLayout balls = new LinearLayout(this);
        balls.setGravity(Gravity.CENTER_VERTICAL);
        for (int number : draw.numbers) {
            int color = frequencies == null
                    ? MAIN_BALL
                    : frequencyColor(LotteryStatistics.classifyNumber(number, frequencies));
            int freq = frequencies == null || number >= frequencies.length ? 0 : frequencies[number];
            balls.addView(frequencyNumberItem(number, color, freq));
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

    private View frequencyNumberItem(int number, int color, int frequency) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);

        TextView bubble = text(String.format(Locale.US, "%02d", number), 10, Color.WHITE, true);
        bubble.setGravity(Gravity.CENTER);
        bubble.setBackground(rounded(color, color, dp(24)));
        LinearLayout.LayoutParams bubbleParams = new LinearLayout.LayoutParams(dp(31), dp(31));
        bubble.setLayoutParams(bubbleParams);
        item.addView(bubble);

        TextView freqView = text(frequency + "x", 9, MUTED, false);
        freqView.setGravity(Gravity.CENTER);
        item.addView(freqView, topMargin(wrapWrap(), 1));

        LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        itemParams.setMargins(dp(2), 0, dp(2), 0);
        item.setLayoutParams(itemParams);
        return item;
    }

    private View statisticBallView(
            int number, int frequency, int totalDraws, int currentAbsence, int ballColor, String categoryLabel) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(4), dp(4), dp(4), dp(4));

        item.addView(numberBubble(String.format(Locale.US, "%02d", number), ballColor));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(8), 0, 0, 0);

        int misses = totalDraws > 0 ? LotteryStatistics.countMisses(totalDraws, frequency) : 0;
        String freqText = categoryLabel + " · " + frequency + " veces";
        details.addView(text(freqText, 11, ballColor, true));

        if (totalDraws > 0) {
            String missText = String.format(Locale.getDefault(), "No salió en %d de %d sorteos",
                    misses, totalDraws);
            details.addView(text(missText, 10, MUTED, false), topMargin(matchWrap(), 1));
        }

        if (currentAbsence >= 0) {
            String absText = String.format(Locale.getDefault(), "Ausencia actual: %d sorteos",
                    currentAbsence);
            details.addView(text(absText, 10, MUTED, false), topMargin(matchWrap(), 1));
        }

        item.addView(details, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return topMargin(item, 4);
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
        button.setBackground(rippled(rounded(
                primary ? GREEN : PANEL,
                primary ? GREEN : PANEL,
                dp(9))));
        pressScale(button);
        return button;
    }

    private RippleDrawable rippled(GradientDrawable content) {
        return new RippleDrawable(
                ColorStateList.valueOf(Color.argb(60, 255, 255, 255)), content, content);
    }

    private void pressScale(View view) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(130).start();
                    break;
            }
            return false;
        });
    }

    private void enterAnimation(View view) {
        enterAnimation(view, 0);
    }

    private void enterAnimation(View view, long delay) {
        view.setAlpha(0f);
        view.setTranslationY(dp(12));
        view.animate().alpha(1f).translationY(0f)
                .setDuration(200)
                .setStartDelay(delay)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();
    }
    private GradientDrawable rounded(int fillColor, int strokeColor, int radius) {
        return rounded(fillColor, strokeColor, radius, 1);
    }

    private GradientDrawable rounded(int fillColor, int strokeColor, int radius, int strokeWidth) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fillColor);
        drawable.setCornerRadius(radius);
        if (strokeColor != fillColor) {
            drawable.setStroke(dp(strokeWidth), strokeColor);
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
