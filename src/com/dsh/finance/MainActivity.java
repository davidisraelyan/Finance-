package com.dsh.finance;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Главный экран: нижняя панель вкладок + список операций. */
public class MainActivity extends Activity {

    private static final int REQ_ADD = 100;
    private static final String[] TAB_KEYS = {"ops", "stats", "settings"};

    private Db db;
    private LinearLayout nav;
    private FrameLayout content;
    private View opsView;
    private View statsView;
    private View settingsView;
    private StatsScreen stats;
    private SettingsScreen settings;

    private String tab = "ops";

    private TextView monthView;
    private TextView balanceView;
    private TextView incomeView;
    private TextView expenseView;
    private TextView opsCount;
    private TextView listEmpty;
    private LinearLayout list;

    private View fab;
    private View searchBar;
    private EditText searchInput;
    private String query = "";

    private final List<Operation> ops = new ArrayList<>();

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeX.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        ThemeX.apply(this);
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        db = new Db(this);
        content = findViewById(R.id.content);
        nav = findViewById(R.id.nav);

        LayoutInflater inflater = LayoutInflater.from(this);
        opsView = inflater.inflate(R.layout.screen_ops, content, false);
        statsView = inflater.inflate(R.layout.screen_stats, content, false);
        settingsView = inflater.inflate(R.layout.screen_settings, content, false);
        content.addView(opsView);
        content.addView(statsView);
        content.addView(settingsView);

        bindOpsScreen();
        stats = new StatsScreen(this, statsView, db);
        settings = new SettingsScreen(this, settingsView, db);
        settings.onChanged = () -> {
            reloadOps();
            stats.reload();
        };

        buildNav();
        showTab("ops");
        autoSyncIfNeeded();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if ("ops".equals(tab)) {
            reloadOps();
        } else if ("stats".equals(tab)) {
            stats.reload();
        } else {
            reloadOps();
            settings.refresh();
        }
    }

    @Override
    public void onBackPressed() {
        if (!"ops".equals(tab)) {
            showTab("ops");
            return;
        }
        super.onBackPressed();
    }

    // ---------- нижняя панель ----------

    private void buildNav() {
        int[] icons = {
                R.drawable.ic_nav_ops,
                R.drawable.ic_nav_stats,
                R.drawable.ic_nav_settings
        };
        int[] labels = {
                R.string.tab_ops,
                R.string.tab_stats,
                R.string.tab_settings
        };
        LayoutInflater inflater = LayoutInflater.from(this);
        nav.removeAllViews();
        for (int i = 0; i < TAB_KEYS.length; i++) {
            final String key = TAB_KEYS[i];
            View item = inflater.inflate(R.layout.item_nav, nav, false);
            item.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            item.setTag(key);

            ImageView icon = item.findViewById(R.id.nav_icon);
            TextView label = item.findViewById(R.id.nav_label);
            icon.setImageResource(icons[i]);
            label.setText(labels[i]);
            item.setOnClickListener(v -> showTab(key));
            nav.addView(item);
        }
    }

    private void showTab(String key) {
        tab = key;
        for (int i = 0; i < nav.getChildCount(); i++) {
            View item = nav.getChildAt(i);
            boolean on = key.equals(item.getTag());
            item.setSelected(on);
            int color = ThemeX.color(this,
                    on ? R.attr.m3_primary : R.attr.m3_on_surface_variant, 0xFF4C6FFF);
            ImageView icon = item.findViewById(R.id.nav_icon);
            TextView label = item.findViewById(R.id.nav_label);
            icon.setColorFilter(color, PorterDuff.Mode.SRC_IN);
            label.setTextColor(color);
            // индикатор под иконкой: растёт из центра, как в BottomNavigationView
            View pill = item.findViewById(R.id.nav_indicator);
            pill.setBackgroundColor(ThemeX.color(this, R.attr.m3_primary, 0xFF4C6FFF));
            pill.animate().cancel();
            if (on) {
                pill.setAlpha(1f);
                pill.animate().scaleX(1f).setDuration(180).start();
            } else {
                pill.setAlpha(0f);
                pill.setScaleX(0.2f);
            }
        }
        opsView.setVisibility("ops".equals(key) ? View.VISIBLE : View.GONE);
        statsView.setVisibility("stats".equals(key) ? View.VISIBLE : View.GONE);
        settingsView.setVisibility("settings".equals(key) ? View.VISIBLE : View.GONE);

        if ("ops".equals(key)) reloadOps();
        else if ("stats".equals(key)) stats.reload();
        else settings.refresh();
    }

    // ---------- вкладка «Операции» ----------

    private void bindOpsScreen() {
        monthView = opsView.findViewById(R.id.month);
        balanceView = opsView.findViewById(R.id.balance);
        incomeView = opsView.findViewById(R.id.income_sum);
        expenseView = opsView.findViewById(R.id.expense_sum);
        opsCount = opsView.findViewById(R.id.ops_count);
        listEmpty = opsView.findViewById(R.id.list_empty);
        list = opsView.findViewById(R.id.list);
        fab = opsView.findViewById(R.id.fab);
        searchBar = opsView.findViewById(R.id.search_bar);
        searchInput = opsView.findViewById(R.id.search_input);
        bindSearch();
        fab.setOnClickListener(v ->
                startActivityForResult(new Intent(this, AddActivity.class), REQ_ADD));
    }

    private void bindSearch() {
        opsView.findViewById(R.id.search_button).setOnClickListener(v -> toggleSearch(true));
        opsView.findViewById(R.id.search_close).setOnClickListener(v -> toggleSearch(false));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                reloadOps();
            }
        });
    }

    private void toggleSearch(boolean open) {
        searchBar.setVisibility(open ? View.VISIBLE : View.GONE);
        opsView.findViewById(R.id.search_button)
                .setVisibility(open ? View.GONE : View.VISIBLE);
        if (open) {
            searchInput.requestFocus();
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            InputMethodManager imm =
                    (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
        } else {
            searchInput.setText("");
            searchInput.clearFocus();
            InputMethodManager imm =
                    (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        }
    }

    /** Операция проходит фильтр поиска по категории и заметке. */
    private boolean matches(Operation o) {
        if (query.isEmpty()) return true;
        String q = query.toLowerCase();
        if (o.category != null && o.category.toLowerCase().contains(q)) return true;
        return o.note != null && o.note.toLowerCase().contains(q);
    }

    private void reloadOps() {
        ops.clear();
        ops.addAll(db.all());
        monthView.setText(Money.month(System.currentTimeMillis()));

        // Суммы всегда считаются по всем операциям месяца, а поиск фильтрует только список
        long income = 0, expense = 0;
        for (Operation o : ops) {
            if (o.income) income += o.amount;
            else expense += o.amount;
        }
        balanceView.setText(Money.rub(income - expense));
        incomeView.setText("+" + Money.rub(income));
        expenseView.setText("\u2212" + Money.rub(expense));

        List<Operation> shown = new ArrayList<>();
        for (Operation o : ops) {
            if (matches(o)) shown.add(o);
        }
        opsCount.setText(getString(R.string.ops_count, shown.size()));

        list.removeAllViews();
        if (shown.isEmpty()) {
            listEmpty.setText(query.isEmpty() ? R.string.no_ops : R.string.search_empty);
            listEmpty.setVisibility(View.VISIBLE);
        } else {
            listEmpty.setVisibility(View.GONE);
        }

        String lastDay = null;
        for (Operation o : shown) {
            String day = Money.dayLabel(o.date);
            if (!day.equals(lastDay)) {
                list.addView(dayHeader(day, dayNet(day)));
                lastDay = day;
            }
            list.addView(operationRow(o));
        }
    }

    private long dayNet(String day) {
        long sum = 0;
        for (Operation o : ops) {
            if (!Money.dayLabel(o.date).equals(day)) continue;
            sum += o.income ? o.amount : -o.amount;
        }
        return sum;
    }

    private View dayHeader(String day, long sum) {
        float d = getResources().getDisplayMetrics().density;
        View v = LayoutInflater.from(this).inflate(R.layout.item_day_header, list, false);
        TextView dayView = v.findViewById(R.id.day);
        TextView sumView = v.findViewById(R.id.day_sum);
        dayView.setText(day);
        sumView.setText((sum >= 0 ? "+" : "\u2212") + Money.rub(Math.abs(sum)));
        return v;
    }

    private View operationRow(Operation o) {
        View v = LayoutInflater.from(this).inflate(R.layout.item_operation, list, false);
        TextView emoji = v.findViewById(R.id.emoji);
        TextView cat = v.findViewById(R.id.cat);
        TextView sub = v.findViewById(R.id.sub);
        TextView sum = v.findViewById(R.id.sum);

        Categories.Cat c = o.cat();
        emoji.setText(c.emoji);
        cat.setText(o.category);
        sub.setText(o.note == null || o.note.isEmpty()
                ? getString(R.string.no_comment) : o.note);
        sum.setText(Money.signed(o.amount, o.income));
        sum.setTextColor(ThemeX.color(this, o.income ? R.attr.fin_income : R.attr.fin_expense,
                o.income ? 0xFF17B26A : 0xFFF04438));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = (int) (6 * getResources().getDisplayMetrics().density);
        v.setLayoutParams(lp);
        v.setOnClickListener(x -> confirmDelete(o));
        return v;
    }

    private void confirmDelete(Operation o) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_title)
                .setMessage(o.category + " · " + Money.signed(o.amount, o.income)
                        + "\n" + Money.dayFull(o.date))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    db.delete(o.id);
                    reloadOps();
                    stats.reload();
                })
                .show();
    }

    // ---------- синхронизация при запуске ----------

    private void autoSyncIfNeeded() {
        if (!Prefs.autoSync(this)) return;
        final WebDav.Cfg cfg = Prefs.webdavCfg(this);
        if (!cfg.ready()) return;
        new Thread(() -> {
            try {
                WebDav.put(cfg, Backup.toJson(new Db(this).all()).getBytes("UTF-8"));
                Prefs.lastSync(this, System.currentTimeMillis());
            } catch (Exception ignored) {
                // автосинхронизация не должна мешать работе приложения
            }
        }).start();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_ADD) {
            reloadOps();
            stats.reload();
            return;
        }
        if (settings != null) settings.handleActivityResult(req, res, data);
    }
}
