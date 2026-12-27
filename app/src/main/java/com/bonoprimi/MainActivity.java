package com.bonoprimi;

import static androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE;
import static androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED;
import static androidx.biometric.BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED;
import static androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG;
import static androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS;

import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.fragment.app.FragmentActivity;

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
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.IOException;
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

public final class MainActivity extends FragmentActivity {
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
    private static final String LEGACY_PIN_PREFERENCES = "access_pin";
    private final Random random = new SecureRandom();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Object dbLock = new Object();
    private final SimpleDateFormat isoDateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat displayDateFormat =
            new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
    private final List<Button> tabButtons = new ArrayList<>();
    private final List<View> tabIndicators = new ArrayList<>();
    private final int[] tabScrollPositions = new int[5];
    private int historyScrollIndex;
    private int historyScrollTop;
    private final List<SavedCombination> currentCombinations = new ArrayList<>();
    private final List<Integer> ticketNumbers = new ArrayList<>();
    private int focusedTicketNumber;
    private DatabaseHelper database;
    private LotteryApi lotteryApi;
    private final BiometricKeyManager biometricKeyManager = new BiometricKeyManager();
    private LinearLayout root;
    private FrameLayout content;
    private LotteryGame selectedGame = LotteryGame.PRIMITIVA;
    private GenerationStrategy selectedStrategy = GenerationStrategy.BALANCED;
    private int selectedMonths = 3;
    private int selectedBetCount = 2;
    private int activeTab;
    private String syncStatus = "Histórico pendiente de sincronizar.";
    private boolean isSyncing;
    private volatile boolean syncWorkerActive;
    private volatile boolean activityDestroyed;
    private TextView syncStatusView;
    private Button syncActionButton;
    private LinearLayout generatorCombinationsView;
    private ListView historyListView;
    private HistoryDrawAdapter historyAdapter;
    private LinearLayout historyGameRow;
    private LinearLayout historyPeriodRow;
    private TextView historyTitleView;
    private TextView historySourceNoteView;
    private TextView historySummaryView;
    private TextView historyEmptyView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        database = new DatabaseHelper(this);
        lotteryApi = new LotteryApi();
        getSharedPreferences(LEGACY_PIN_PREFERENCES, MODE_PRIVATE).edit().clear().apply();
        showBiometricScreen();
    }

    @Override
    protected void onDestroy() {
        activityDestroyed = true;
        executor.shutdownNow();
        synchronized (dbLock) {
            if (!syncWorkerActive && database != null) {
                database.close();
            }
        }
        super.onDestroy();
    }

    private void showBiometricScreen() {
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setGravity(Gravity.CENTER_HORIZONTAL);
        screen.setPadding(dp(24), dp(28), dp(24), dp(24));
        screen.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(4, 22, 17), Color.rgb(10, 48, 32)}));

        LinearLayout balls = new LinearLayout(this);
        balls.setGravity(Gravity.CENTER);
        balls.addView(numberBubble("6", MAIN_BALL));
        balls.addView(numberBubble("23", BLUE_BALL));
        balls.addView(numberBubble("49", ORANGE_BALL));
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

        LinearLayout accessCard = new LinearLayout(this);
        accessCard.setOrientation(LinearLayout.VERTICAL);
        accessCard.setPadding(dp(16), dp(18), dp(16), dp(18));
        accessCard.setBackground(rounded(PANEL, BAR_BACKGROUND, dp(18)));
        accessCard.setElevation(dp(3));
        accessCard.addView(text("Acceso con huella digital", 19, TEXT, true));
        accessCard.addView(text(
                "Verifica tu huella para abrir tus sorteos y combinaciones.",
                13, MUTED, false), topMargin(matchWrap(), 5));

        TextView message = text("", 14, ERROR, false);
        message.setGravity(Gravity.CENTER);
        accessCard.addView(message, topMargin(matchWrap(), 8));

        Button enterButton = button("Usar huella digital", true);
        enterButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        enterButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams enterParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        enterParams.topMargin = dp(14);
        accessCard.addView(enterButton, enterParams);
        screen.addView(accessCard, topMargin(matchWrap(), 24));

        TextView footer = text(
                "Acceso protegido para tus datos de juego",
                11, MUTED, false);
        footer.setGravity(Gravity.CENTER);
        screen.addView(footer, topMargin(matchWrap(), 16));

        enterButton.setOnClickListener(view -> authenticateBiometric(message));
        enterAnimation(balls);
        enterAnimation(accessCard, 90);
        enterAnimation(footer, 180);
        setContentView(screen);
    }

    private void authenticateBiometric(TextView message) {
        int status = BiometricManager.from(this).canAuthenticate(BIOMETRIC_STRONG);
        if (status != BIOMETRIC_SUCCESS) {
            message.setText(biometricUnavailableMessage(status));
            return;
        }

        final BiometricPrompt.CryptoObject cryptoObject;
        try {
            cryptoObject = biometricKeyManager.createCryptoObject();
        } catch (Exception exception) {
            message.setText("No se pudo preparar Keystore: " + errorMessage(exception));
            return;
        }

        BiometricPrompt prompt = new BiometricPrompt(
                this,
                command -> runOnUiThread(command),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(
                            BiometricPrompt.AuthenticationResult result) {
                        try {
                            biometricKeyManager.verifyCryptoObject(result.getCryptoObject());
                            showWelcomeThenMain();
                        } catch (Exception exception) {
                            message.setText("Keystore no pudo validar la autenticación: "
                                    + errorMessage(exception));
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        message.setText(errString == null
                                ? "No se pudo verificar la huella."
                                : errString);
                    }

                    @Override
                    public void onAuthenticationFailed() {
                        message.setText("Huella no reconocida. Inténtalo de nuevo.");
                    }
                });
        BiometricPrompt.PromptInfo promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Desbloquear PrimiSimple Pro")
                .setSubtitle("Usa tu huella digital")
                .setNegativeButtonText("Cancelar")
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build();
        prompt.authenticate(promptInfo, cryptoObject);
    }

    private String biometricUnavailableMessage(int status) {
        if (status == BIOMETRIC_ERROR_NONE_ENROLLED) {
            return "Configura una huella digital en los ajustes del teléfono.";
        }
        if (status == BIOMETRIC_ERROR_NO_HARDWARE) {
            return "Este dispositivo no tiene sensor de huellas.";
        }
        if (status == BIOMETRIC_ERROR_UNSUPPORTED) {
            return "La huella digital no es compatible con este dispositivo.";
        }
        return "La huella digital no está disponible. Inténtalo de nuevo.";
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
        tabIndicators.clear();
        String[] labels = {"Generador", "Boleto", "Histórico", "Guardadas", "Verificar"};
        for (int i = 0; i < labels.length; i++) {
            final int tab = i;
            Button tabButton = button(labels[i], false);
            tabButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tabButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            tabButton.setGravity(Gravity.CENTER);
            tabButton.setSingleLine(true);
            tabButton.setMinWidth(0);
            tabButton.setMinimumWidth(0);
            tabButton.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(40), 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            tabs.addView(tabButton, params);
            tabButtons.add(tabButton);
            tabButton.setOnClickListener(view -> showTab(tab));
        }
        root.addView(tabs, matchWrap());

        LinearLayout indicatorRow = new LinearLayout(this);
        indicatorRow.setOrientation(LinearLayout.HORIZONTAL);
        indicatorRow.setPadding(dp(8), 0, dp(8), dp(4));
        for (int i = 0; i < labels.length; i++) {
            View indicator = new View(this);
            LinearLayout.LayoutParams indicatorParams = new LinearLayout.LayoutParams(0, dp(3), 1);
            indicatorParams.setMargins(dp(2), 0, dp(2), 0);
            indicator.setBackgroundColor(Color.TRANSPARENT);
            indicatorRow.addView(indicator, indicatorParams);
            tabIndicators.add(indicator);
        }
        root.addView(indicatorRow, matchWrap());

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
        View featureTicket = welcomeFeature("02", "Boleto",
                "Rellena tu combinación y consulta las apariciones de cada número.");
        content.addView(featureTicket, topMargin(matchWrap(), 10));
        View featureCombinations = welcomeFeature("03", "Guardadas y verificación",
                "Genera, guarda y comprueba tus apuestas contra los sorteos.");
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
        enterAnimation(featureTicket, 190);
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
            } else if (currentPage instanceof ListView && activeTab == 2) {
                ListView listView = (ListView) currentPage;
                historyScrollIndex = listView.getFirstVisiblePosition();
                View firstChild = listView.getChildAt(0);
                historyScrollTop = firstChild == null ? 0 : firstChild.getTop() - listView.getPaddingTop();
            }
        }
        boolean tabChanged = tab != activeTab || content == null || content.getChildCount() == 0;
        activeTab = tab;
        if (content == null) {
            return;
        }
        for (int i = 0; i < tabButtons.size(); i++) {
            tabButtons.get(i).setBackground(rippled(rounded(PANEL, PANEL, dp(9))));
            tabButtons.get(i).setTextColor(TEXT);
            if (i < tabIndicators.size()) {
                tabIndicators.get(i).setBackgroundColor(i == tab ? GREEN : Color.TRANSPARENT);
            }
        }
        syncStatusView = null;
        syncActionButton = null;
        generatorCombinationsView = null;
        historyListView = null;
        historyAdapter = null;
        historyGameRow = null;
        historyPeriodRow = null;
        historyTitleView = null;
        historySourceNoteView = null;
        historySummaryView = null;
        historyEmptyView = null;
        content.removeAllViews();
        if (tab == 0) {
            content.addView(renderGenerator());
        } else if (tab == 1) {
            content.addView(renderTicketTab());
        } else if (tab == 2) {
            content.addView(renderHistory());
        } else if (tab == 3) {
            content.addView(renderSaved());
        } else {
            content.addView(renderVerify());
        }
        if (tabChanged && content.getChildCount() > 0) {
            enterAnimation(content.getChildAt(0));
        }
        if (tab == 2 && historyListView != null && (historyScrollIndex > 0 || historyScrollTop != 0)) {
            historyListView.setSelectionFromTop(historyScrollIndex, historyScrollTop);
        } else {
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

        Button fillTicket = button("Rellenar boleto", false);
        fillTicket.setOnClickListener(view -> showTab(1));
        page.addView(fillTicket, topMargin(matchWrap(), 10));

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
        updateHistory.setEnabled(!isSyncing);
        updateHistory.setAlpha(isSyncing ? 0.6f : 1f);
        syncActionButton = updateHistory;
        page.addView(updateHistory, topMargin(matchWrap(), 8));
        TextView status = text(syncStatus, 12, syncStatusColor(), false);
        syncStatusView = status;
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

        TextView generationStatus = text("", 12, MUTED, false);
        generationStatus.setVisibility(View.GONE);
        page.addView(generationStatus, topMargin(matchWrap(), 6));

        LinearLayout combinations = new LinearLayout(this);
        combinations.setOrientation(LinearLayout.VERTICAL);
        generatorCombinationsView = combinations;
        page.addView(combinations, topMargin(matchWrap(), 8));
        populateCombinations(combinations);
        generate.setOnClickListener(view -> generateCombinations(combinations, generationStatus));
        copy.setOnClickListener(view -> copyCombinations());
        return scroll(page);
    }

    private View renderTicketTab() {
        LinearLayout page = page();
        addGameSelector(page, 1);
        page.addView(sectionLabel("Periodo para las apariciones:"));
        page.addView(choiceRow(
                new String[]{"3 Meses", "6 Meses"},
                selectedMonths == 3 ? 0 : 1,
                index -> {
                    selectedMonths = index == 0 ? 3 : 6;
                    showTab(1);
                }));
        page.addView(sectionLabel("Rellena tu boleto · elige 6 números"),
                topMargin(matchWrap(), 10));
        page.addView(renderTicketPicker());
        return page;
    }

    private View renderTicketPicker() {
        LinearLayout ticket = panel();
        int[] ticketFrequencies = loadFrequenciesForPeriod(selectedGame, selectedMonths);
        ticket.addView(text(ticketNumbers.size() + " de 6 números seleccionados", 12, TEXT, true));
        ticket.addView(text("Colores: caliente · frío · neutral · sin datos", 10, MUTED, false),
                topMargin(matchWrap(), 3));
        LinearLayout picked = new LinearLayout(this);
        picked.setGravity(Gravity.CENTER);
        for (int i = 0; i < 6; i++) {
            int selected = i < ticketNumbers.size() ? ticketNumbers.get(i) : 0;
            int color = selected == 0 ? PANEL : ticketNumberColor(selected, ticketFrequencies);
            View slot = selected == 0
                    ? numberBubble("·", PANEL)
                    : frequencyNumberItem(selected, color, ticketFrequencies[selected]);
            picked.addView(slot);
        }
        LinearLayout.LayoutParams pickedParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        ticket.addView(picked, topMargin(pickedParams, 4));

        for (int row = 0; row < 7; row++) {
            LinearLayout numberRow = new LinearLayout(this);
            numberRow.setGravity(Gravity.CENTER);
            for (int col = 1; col <= 7; col++) {
                int number = row * 7 + col;
                int ballColor = ticketNumberColor(number, ticketFrequencies);
                boolean isSelected = ticketNumbers.contains(number);
                View ball = ticketNumberButton(number, ballColor, ticketFrequencies[number],
                        isSelected, view -> {
                            focusedTicketNumber = number;
                            if (ticketNumbers.contains(number)) {
                                ticketNumbers.remove(Integer.valueOf(number));
                            } else if (ticketNumbers.size() < 6) {
                                ticketNumbers.add(number);
                            }
                            showTab(1);
                        });
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                params.setMargins(dp(2), dp(1), dp(2), dp(1));
                numberRow.addView(ball, params);
            }
            ticket.addView(numberRow);
        }

        LinearLayout ticketActions = new LinearLayout(this);
        ticketActions.setOrientation(LinearLayout.HORIZONTAL);
        Button saveTicket = button("Guardar boleto", ticketNumbers.size() == 6);
        saveTicket.setSingleLine(true);
        saveTicket.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        saveTicket.setGravity(Gravity.CENTER);
        Button randomFill = button("Rellenar", false);
        Button clearTicket = button("Limpiar", false);
        ticketActions.addView(saveTicket, new LinearLayout.LayoutParams(0, dp(44), 1.2f));
        LinearLayout.LayoutParams randomParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
        randomParams.leftMargin = dp(5);
        ticketActions.addView(randomFill, randomParams);
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
        clearParams.leftMargin = dp(5);
        ticketActions.addView(clearTicket, clearParams);
        ticket.addView(ticketActions, topMargin(matchWrap(), 8));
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
            showTab(1);
        });
        clearTicket.setEnabled(!ticketNumbers.isEmpty() || focusedTicketNumber > 0);
        clearTicket.setOnClickListener(view -> {
            ticketNumbers.clear();
            focusedTicketNumber = 0;
            showTab(1);
        });
        return ticket;
    }

    private View ticketNumberButton(
            int number, int color, int frequency, boolean selected, View.OnClickListener listener) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setMinimumHeight(dp(50));
        item.setOnClickListener(listener);

        Button bubble = button(String.format(Locale.US, "%02d", number), false);
        bubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        bubble.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        bubble.setGravity(Gravity.CENTER);
        bubble.setPadding(0, 0, 0, 0);
        bubble.setMinWidth(0);
        bubble.setMinimumWidth(0);
        bubble.setTextColor(Color.WHITE);
        int strokeColor = selected ? Color.WHITE : color;
        int strokeWidth = selected ? 3 : 1;
        bubble.setBackground(rippled(rounded(color, strokeColor, dp(18), strokeWidth)));
        bubble.setOnClickListener(listener);
        item.addView(bubble, new LinearLayout.LayoutParams(dp(36), dp(36)));

        TextView frequencyView = text(frequency + "x", 8, selected ? Color.WHITE : MUTED, false);
        frequencyView.setGravity(Gravity.CENTER);
        item.addView(frequencyView, topMargin(wrapWrap(), 1));
        return item;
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
        focusedTicketNumber = 0;
        showTab(1);
    }

    private View renderHistory() {
        ListView listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setSelector(android.R.color.transparent);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setClipToPadding(false);
        listView.setPadding(dp(10), dp(6), dp(10), dp(14));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setLayoutParams(new AbsListView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        header.addView(sectionLabel("Juego"));
        historyGameRow = choiceRow(
                new String[]{"La Primitiva", "Bonoloto"},
                selectedGame == LotteryGame.PRIMITIVA ? 0 : 1,
                index -> {
                    LotteryGame game = index == 0
                            ? LotteryGame.PRIMITIVA
                            : LotteryGame.BONOLOTO;
                    if (selectedGame != game) {
                        selectedGame = game;
                        currentCombinations.clear();
                        updateChoiceRowSelection(
                                historyGameRow,
                                selectedGame == LotteryGame.PRIMITIVA ? 0 : 1);
                        historyScrollIndex = 0;
                        historyScrollTop = 0;
                        refreshHistoryData();
                    }
                });
        header.addView(historyGameRow);

        header.addView(sectionLabel("Periodo:"));
        historyPeriodRow = choiceRow(
                new String[]{"3 Meses", "6 Meses"},
                selectedMonths == 3 ? 0 : 1,
                index -> {
                    int months = index == 0 ? 3 : 6;
                    if (selectedMonths != months) {
                        selectedMonths = months;
                        updateChoiceRowSelection(
                                historyPeriodRow,
                                selectedMonths == 3 ? 0 : 1);
                        historyScrollIndex = 0;
                        historyScrollTop = 0;
                        refreshHistoryData();
                    }
                });
        header.addView(historyPeriodRow);

        historyTitleView = sectionLabel("Histórico de " + selectedGame.displayName);
        header.addView(historyTitleView, topMargin(matchWrap(), 10));

        Button updateHistory = button("Actualizar histórico", true);
        updateHistory.setEnabled(!isSyncing);
        updateHistory.setAlpha(isSyncing ? 0.6f : 1f);
        syncActionButton = updateHistory;
        header.addView(updateHistory, topMargin(matchWrap(), 8));
        TextView status = text(syncStatus, 12, syncStatusColor(), false);
        syncStatusView = status;
        header.addView(status, topMargin(matchWrap(), 4));

        TextView officialLink = text("Loterías y Apuestas del Estado ↗", 13, GREEN, true);
        officialLink.setPaintFlags(officialLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        officialLink.setClickable(true);
        officialLink.setOnClickListener(view -> startActivity(new Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.loteriasyapuestas.es/"))));
        header.addView(officialLink, topMargin(matchWrap(), 6));

        historySourceNoteView = text("", 11, MUTED, false);
        header.addView(historySourceNoteView, topMargin(matchWrap(), 4));

        historySummaryView = text("", 12, MUTED, false);
        header.addView(historySummaryView, topMargin(matchWrap(), 8));

        historyEmptyView = (TextView) emptyState(
                "Todavía no hay resultados guardados para este periodo. Actualiza el histórico para descargarlos.");
        header.addView(historyEmptyView);

        updateHistory.setOnClickListener(view -> syncHistory());

        listView.addHeaderView(header, null, false);
        historyAdapter = new HistoryDrawAdapter();
        listView.setAdapter(historyAdapter);
        historyListView = listView;

        refreshHistoryData();
        return listView;
    }

    private void refreshHistoryData() {
        if (historyAdapter == null) {
            return;
        }
        String periodStart = dateMonthsAgo(selectedMonths);
        List<Draw> draws = database.getDrawsSince(selectedGame, periodStart);
        if (historyTitleView != null) {
            historyTitleView.setText("Histórico de " + selectedGame.displayName);
        }
        updateHistorySourceNoteView(draws.size());
        if (draws.isEmpty()) {
            if (historySummaryView != null) {
                historySummaryView.setVisibility(View.GONE);
            }
            if (historyEmptyView != null) {
                historyEmptyView.setVisibility(View.VISIBLE);
            }
            historyAdapter.update(draws, null, null);
        } else {
            if (historyEmptyView != null) {
                historyEmptyView.setVisibility(View.GONE);
            }
            int[] frequencies = LotteryStatistics.countFrequencies(draws);
            int[] numberColors = buildFrequencyColors(frequencies);
            if (historySummaryView != null) {
                historySummaryView.setText(
                        "Mostrando " + draws.size() + " sorteos de los últimos " +
                                selectedMonths + " meses (" + selectedGame.displayName + ").");
                historySummaryView.setVisibility(View.VISIBLE);
            }
            historyAdapter.update(draws, frequencies, numberColors);
        }
    }

    private void updateHistorySourceNoteView(int periodCount) {
        if (historySourceNoteView == null) {
            return;
        }
        HistorySourceInfo sourceInfo = database.getHistorySourceInfo(selectedGame);
        String message = null;
        if (sourceInfo == null) {
            if (periodCount > 0) {
                message = "Base local precargada con " + periodCount + " sorteos en este periodo.";
            }
        } else if ("Combinación Ganadora".equals(sourceInfo.source)) {
            message = "Respaldo: Combinación Ganadora (" + sourceInfo.recentDrawCount +
                    " recientes; " + periodCount + " en este periodo).";
            if (sourceInfo.recentStatistics != null) {
                message += " Estadísticas disponibles de los últimos " +
                        sourceInfo.recentStatistics.drawCount + " sorteos.";
            }
        } else {
            message = "Última fuente: SELAE (" + sourceInfo.recentDrawCount +
                    " sorteos recibidos; " + periodCount + " en este periodo).";
        }
        if (message == null) {
            historySourceNoteView.setVisibility(View.GONE);
        } else {
            historySourceNoteView.setText(message);
            historySourceNoteView.setVisibility(View.VISIBLE);
        }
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

    private View renderVerify() {
        LinearLayout page = page();
        addGameSelector(page, 4);
        page.addView(sectionLabel("Verificar apuestas guardadas · " + selectedGame.displayName));
        page.addView(text(
                "Compara cada apuesta con los sorteos guardados desde su fecha de guardado.",
                11, MUTED, false), topMargin(matchWrap(), 5));

        List<SavedCombination> combinations =
                database.getSavedCombinations(selectedGame, 100);
        if (combinations.isEmpty()) {
            page.addView(emptyState(
                    "Guarda una combinación en la pestaña Guardadas para poder verificarla."));
            return scroll(page);
        }
        List<Draw> draws = database.getDraws(selectedGame, 0);
        if (draws.isEmpty()) {
            page.addView(emptyState(
                    "Actualiza el histórico para poder comprobar las apuestas guardadas."));
            return scroll(page);
        }

        SimpleDateFormat savedFormatter = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
        SimpleDateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        for (int i = 0; i < combinations.size(); i++) {
            SavedCombination combination = combinations.get(i);
            String savedDate = dateFormatter.format(new Date(combination.createdAt));
            BetVerifier.Result result = BetVerifier.verify(combination, draws, savedDate);
            LinearLayout card = combinationCard(
                    i + 1,
                    combination,
                    savedFormatter.format(new Date(combination.createdAt)));
            card.addView(text("Sorteos comprobados: " + result.drawsChecked,
                    12, TEXT, true), topMargin(matchWrap(), 8));
            if (result.drawsChecked == 0) {
                card.addView(text("Todavía no hay sorteos desde que guardaste esta apuesta.",
                        11, MUTED, false), topMargin(matchWrap(), 4));
            } else {
                String best = "Mejor coincidencia: " + result.bestMainMatches + " números";
                if (result.bestDrawDate != null) {
                    best += " · " + formatDate(result.bestDrawDate);
                }
                card.addView(text(best, 12,
                        result.bestMainMatches >= 4 ? GREEN : TEXT, true),
                        topMargin(matchWrap(), 4));
                card.addView(text(
                        "3 números: " + result.getMatchCount(3) +
                                " · 4 números: " + result.getMatchCount(4) +
                                " · 5 números: " + result.getMatchCount(5) +
                                " · 6 números: " + result.getMatchCount(6),
                        11, MUTED, false), topMargin(matchWrap(), 4));
                if (combination.complementary >= 0 || combination.reintegro >= 0) {
                    String extras = "Complementario: " + result.complementaryHits +
                            " coincidencias";
                    if (combination.reintegro >= 0) {
                        extras += " · Reintegro: " + result.reintegroHits;
                    }
                    card.addView(text(extras, 11, MUTED, false),
                            topMargin(matchWrap(), 4));
                }
            }
            page.addView(card);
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
        int[] frequencies = loadFrequenciesForPeriod(selectedGame, selectedMonths);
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
        int[] frequencies = loadFrequenciesForPeriod(selectedGame, selectedMonths);
        boolean hasFrequencyData = false;
        for (int number = 1; number <= 49; number++) {
            if (frequencies[number] > 0) {
                hasFrequencyData = true;
                break;
            }
        }
        if ((selectedStrategy == GenerationStrategy.HOT ||
                selectedStrategy == GenerationStrategy.COLD) && !hasFrequencyData) {
            status.setText("Sin histórico para esta estrategia. Actualiza los resultados primero.");
            status.setTextColor(ERROR);
            status.setVisibility(View.VISIBLE);
            return;
        }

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
        status.setTextColor(MUTED);
        status.setVisibility(View.VISIBLE);
        populateCombinations(container);
    }

    private int[] loadFrequenciesForPeriod(LotteryGame game, int months) {
        List<Draw> draws = database.getDrawsSince(game, dateMonthsAgo(months));
        if (draws.isEmpty()) {
            HistorySourceInfo sourceInfo = database.getHistorySourceInfo(game);
            if (sourceInfo != null && sourceInfo.recentStatistics != null) {
                return sourceInfo.recentStatistics.numberFrequencies;
            }
        }
        return LotteryStatistics.countFrequencies(draws);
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
        if (isSyncing || activityDestroyed) {
            return;
        }
        isSyncing = true;
        syncStatus = "Actualizando sorteos celebrados de Bonoloto y La Primitiva...";
        if (syncActionButton != null) {
            syncActionButton.setEnabled(false);
            syncActionButton.setAlpha(0.6f);
        }
        if (syncStatusView != null) {
            syncStatusView.setText(syncStatus);
            syncStatusView.setTextColor(MUTED);
        }
        final int syncMonths = selectedMonths;
        final String selectorStart = dateMonthsAgo(syncMonths);
        final String retentionCutoff = dateMonthsAgo(6);
        executor.execute(() -> {
            synchronized (dbLock) {
                if (activityDestroyed) {
                    return;
                }
                syncWorkerActive = true;
            }
            List<String> results = new ArrayList<>();
            int updatedGames = 0;
            int fallbackGames = 0;
            int failedGames = 0;
            try {
                for (LotteryGame game : LotteryGame.values()) {
                    if (activityDestroyed || Thread.currentThread().isInterrupted()) {
                        return;
                    }
                    String latestDate;
                    synchronized (dbLock) {
                        if (activityDestroyed) {
                            return;
                        }
                        latestDate = database.getLatestDrawDate(game);
                    }
                    String effectiveStart = (latestDate != null && latestDate.compareTo(selectorStart) > 0)
                            ? latestDate
                            : selectorStart;
                    String selaeStartDate = effectiveStart.replace("-", "");

                    List<Draw> officialDraws = null;
                    String officialFailure;
                    try {
                        officialDraws = lotteryApi.fetchHistoricalDraws(game, selaeStartDate);
                        if (officialDraws.isEmpty() && latestDate == null) {
                            throw new IOException("SELAE devolvió el histórico vacío");
                        }
                        officialFailure = null;
                    } catch (IOException | JSONException exception) {
                        officialFailure = errorMessage(exception);
                    }

                    if (officialDraws != null) {
                        List<Draw> filteredOfficial = filterDrawsFrom(officialDraws, retentionCutoff);
                        try {
                            int periodCount;
                            synchronized (dbLock) {
                                if (activityDestroyed) {
                                    return;
                                }
                                if (!filteredOfficial.isEmpty()) {
                                    database.saveDraws(filteredOfficial);
                                }
                                database.deleteDrawsBefore(game, retentionCutoff);
                                database.saveHistorySourceInfo(game, new HistorySourceInfo(
                                        "SELAE", filteredOfficial.size(), null));
                                periodCount = database.getDrawsSince(game, selectorStart).size();
                            }
                            results.add(game.displayName + ": " + filteredOfficial.size() +
                                    " de SELAE (" + periodCount + " en " + syncMonths + "m)");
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

                    List<Draw> filteredRecent = recentDraws == null
                            ? new ArrayList<>()
                            : filterDrawsFrom(recentDraws, retentionCutoff);
                    List<Draw> gapDraws = new ArrayList<>();
                    if (!filteredRecent.isEmpty()) {
                        String earliestRecent = earliestDrawDate(filteredRecent);
                        if (earliestRecent != null && effectiveStart.compareTo(earliestRecent) < 0) {
                            gapDraws = filterDrawsFrom(lotteryApi.fetchMissingDraws(
                                    game, effectiveStart, earliestRecent, syncMonths * 32), retentionCutoff);
                        }
                    }

                    int recentDrawCount = filteredRecent.size();
                    try {
                        int periodCount;
                        String updatedLatestDate;
                        synchronized (dbLock) {
                            if (activityDestroyed) {
                                return;
                            }
                            if (!filteredRecent.isEmpty()) {
                                database.saveRecentDraws(filteredRecent);
                            }
                            if (!gapDraws.isEmpty()) {
                                database.saveRecentDraws(gapDraws);
                            }
                            database.deleteDrawsBefore(game, retentionCutoff);
                            database.saveHistorySourceInfo(game, new HistorySourceInfo(
                                    "Combinación Ganadora", recentDrawCount, recentStatistics));
                            periodCount = database.getDrawsSince(game, selectorStart).size();
                            updatedLatestDate = database.getLatestDrawDate(game);
                        }
                        String details = updatedLatestDate != null
                                ? "hasta " + formatDate(updatedLatestDate) + " (" +
                                        periodCount + " en " + syncMonths + "m)"
                                : recentDrawCount + " resultados recientes";
                        results.add(game.displayName + ": " + details);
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
                    resultStatus = "Histórico actualizado (respaldo Combinación Ganadora). " +
                            resultDetails;
                } else if (updatedGames == 0) {
                    resultStatus = "No se pudo actualizar el histórico. " + resultDetails;
                } else {
                    resultStatus = "Actualización parcial; se conservan los resultados guardados. " +
                            resultDetails;
                }
                runOnUiThread(() -> {
                    if (activityDestroyed || isFinishing()) {
                        return;
                    }
                    isSyncing = false;
                    syncStatus = resultStatus;
                    if (syncActionButton != null) {
                        syncActionButton.setEnabled(true);
                        syncActionButton.setAlpha(1f);
                    }
                    if (syncStatusView != null) {
                        syncStatusView.setText(syncStatus);
                        syncStatusView.setTextColor(syncStatusColor());
                    }
                    if (activeTab == 2) {
                        refreshHistoryData();
                    } else if (activeTab == 0 && generatorCombinationsView != null) {
                        populateCombinations(generatorCombinationsView);
                    }
                });
            } finally {
                synchronized (dbLock) {
                    syncWorkerActive = false;
                    if (activityDestroyed && database != null) {
                        database.close();
                    }
                }
            }
        });
    }

    private static String earliestDrawDate(List<Draw> draws) {
        String earliest = null;
        for (Draw draw : draws) {
            if (earliest == null || draw.date.compareTo(earliest) < 0) {
                earliest = draw.date;
            }
        }
        return earliest;
    }

    private static List<Draw> filterDrawsFrom(List<Draw> draws, String minIsoDate) {
        List<Draw> filtered = new ArrayList<>();
        for (Draw draw : draws) {
            if (draw.date.compareTo(minIsoDate) >= 0) {
                filtered.add(draw);
            }
        }
        return filtered;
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

    private void updateChoiceRowSelection(LinearLayout row, int selected) {
        if (row == null) {
            return;
        }
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            if (child instanceof Button) {
                boolean active = i == selected;
                Button choice = (Button) child;
                choice.setTextColor(active ? BACKGROUND : TEXT);
                choice.setBackground(rippled(rounded(
                        active ? GREEN : PANEL,
                        active ? GREEN : PANEL,
                        dp(9))));
            }
        }
    }

    private LinearLayout combinationCard(int index, SavedCombination combination, String timestamp) {
        int[] frequencies = loadFrequenciesForPeriod(selectedGame, selectedMonths);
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

    private int[] buildFrequencyColors(int[] frequencies) {
        int[] colors = new int[50];
        if (frequencies == null) {
            Arrays.fill(colors, MAIN_BALL);
            return colors;
        }
        for (int number = 1; number <= 49; number++) {
            colors[number] = frequencyColor(
                    LotteryStatistics.classifyNumber(number, frequencies));
        }
        return colors;
    }

    private final class HistoryDrawAdapter extends BaseAdapter {
        private List<Draw> items = new ArrayList<>();
        private int[] frequencies;
        private int[] numberColors;

        void update(List<Draw> draws, int[] frequencies, int[] numberColors) {
            this.items = draws == null ? new ArrayList<>() : draws;
            this.frequencies = frequencies;
            this.numberColors = numberColors;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Draw getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            DrawViewHolder holder;
            if (convertView == null) {
                holder = createDrawViewHolder();
                convertView = holder.root;
                convertView.setTag(holder);
            } else {
                holder = (DrawViewHolder) convertView.getTag();
            }
            bindDrawViewHolder(holder, items.get(position));
            return convertView;
        }

        private DrawViewHolder createDrawViewHolder() {
            FrameLayout wrapper = new FrameLayout(MainActivity.this);
            wrapper.setPadding(0, dp(8), 0, 0);
            wrapper.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout card = panel();
            TextView dateView = text("", 12, TEXT, true);
            card.addView(dateView);

            LinearLayout balls = new LinearLayout(MainActivity.this);
            balls.setGravity(Gravity.CENTER_VERTICAL);
            TextView[] bubbles = new TextView[6];
            TextView[] freqViews = new TextView[6];
            for (int i = 0; i < 6; i++) {
                LinearLayout item = new LinearLayout(MainActivity.this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setGravity(Gravity.CENTER);

                TextView bubble = text("", 10, Color.WHITE, true);
                bubble.setGravity(Gravity.CENTER);
                bubble.setBackground(rounded(MAIN_BALL, MAIN_BALL, dp(24)));
                bubble.setLayoutParams(new LinearLayout.LayoutParams(dp(31), dp(31)));
                item.addView(bubble);

                TextView freqView = text("", 9, MUTED, false);
                freqView.setGravity(Gravity.CENTER);
                item.addView(freqView, topMargin(wrapWrap(), 1));

                LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                itemParams.setMargins(dp(2), 0, dp(2), 0);
                balls.addView(item, itemParams);
                bubbles[i] = bubble;
                freqViews[i] = freqView;
            }

            TextView complementaryBubble = numberBubble("", BLUE_BALL);
            balls.addView(complementaryBubble);
            TextView reintegroBubble = numberBubble("", ORANGE_BALL);
            balls.addView(reintegroBubble);

            card.addView(balls, topMargin(matchWrap(), 8));
            wrapper.addView(card, matchWrap());
            return new DrawViewHolder(wrapper, dateView, bubbles, freqViews,
                    complementaryBubble, reintegroBubble);
        }

        private void bindDrawViewHolder(DrawViewHolder holder, Draw draw) {
            holder.dateView.setText(formatDate(draw.date));
            for (int i = 0; i < 6; i++) {
                int number = i < draw.numbers.length ? draw.numbers[i] : 0;
                int color = (numberColors == null || number <= 0 || number >= numberColors.length)
                        ? MAIN_BALL
                        : numberColors[number];
                int freq = (frequencies == null || number < 0 || number >= frequencies.length)
                        ? 0
                        : frequencies[number];
                holder.bubbles[i].setText(String.format(Locale.US, "%02d", number));
                ((GradientDrawable) holder.bubbles[i].getBackground()).setColor(color);
                holder.freqViews[i].setText(freq + "x");
            }
            if (draw.complementary >= 0) {
                holder.complementaryBubble.setText("C" + draw.complementary);
                holder.complementaryBubble.setVisibility(View.VISIBLE);
            } else {
                holder.complementaryBubble.setVisibility(View.GONE);
            }
            if (draw.reintegro >= 0) {
                holder.reintegroBubble.setText("R" + draw.reintegro);
                holder.reintegroBubble.setVisibility(View.VISIBLE);
            } else {
                holder.reintegroBubble.setVisibility(View.GONE);
            }
        }
    }

    private static final class DrawViewHolder {
        final View root;
        final TextView dateView;
        final TextView[] bubbles;
        final TextView[] freqViews;
        final TextView complementaryBubble;
        final TextView reintegroBubble;

        DrawViewHolder(
                View root,
                TextView dateView,
                TextView[] bubbles,
                TextView[] freqViews,
                TextView complementaryBubble,
                TextView reintegroBubble) {
            this.root = root;
            this.dateView = dateView;
            this.bubbles = bubbles;
            this.freqViews = freqViews;
            this.complementaryBubble = complementaryBubble;
            this.reintegroBubble = reintegroBubble;
        }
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

    private String dateMonthsAgo(int months) {
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MONTH, -months);
        synchronized (isoDateFormat) {
            return isoDateFormat.format(calendar.getTime());
        }
    }

    private String formatDate(String date) {
        try {
            Date parsed;
            synchronized (isoDateFormat) {
                parsed = isoDateFormat.parse(date);
            }
            if (parsed == null) {
                return date;
            }
            synchronized (displayDateFormat) {
                return displayDateFormat.format(parsed);
            }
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
