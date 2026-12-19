package com.dsh.finance;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.MotionEvent;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Вкладка «Аналитика»: круговой график, итоги и разбивка по категориям. */
public final class StatsScreen {

    private final Activity a;
    private final Db db;

    private final DonutChart chart;
    private final View content;
    private final View periodSegment;
    private final TextView chartEmpty;
    private final LinearLayout legend;
    private final LinearLayout breakdown;
    private final TextView breakdownEmpty;
    private final TextView periodMonth;
    private final TextView periodAll;
    private final TextView totalIncome;
    private final TextView totalExpense;
    private final TextView totalBalance;
    private final TextView avgDay;

    private boolean monthOnly = true;

    public StatsScreen(Activity a, View root, Db db) {
        this.a = a;
        this.db = db;
        chart = root.findViewById(R.id.chart);
        content = root.findViewById(R.id.stats_content);
        periodSegment = root.findViewById(R.id.period_segment);
        chartEmpty = root.findViewById(R.id.chart_empty);
        legend = root.findViewById(R.id.legend);
        breakdown = root.findViewById(R.id.breakdown);
        breakdownEmpty = root.findViewById(R.id.breakdown_empty);
        periodMonth = root.findViewById(R.id.period_month);
        periodAll = root.findViewById(R.id.period_all);
        totalIncome = root.findViewById(R.id.total_income);
        totalExpense = root.findViewById(R.id.total_expense);
        totalBalance = root.findViewById(R.id.total_balance);
        avgDay = root.findViewById(R.id.avg_day);

        ((SwipeScrollView) root.findViewById(R.id.stats_scroll)).setSwipeListener(left -> {
            // Свайп влево — следующий период («Всё время»), вправо — предыдущий.
            setPeriod(!left, left ? 1 : -1);
        });

        periodMonth.setOnClickListener(v -> setPeriod(true, -1));
        periodAll.setOnClickListener(v -> setPeriod(false, 1));
        reload();
    }

    private long startOfMonth() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public void reload() {
        List<Operation> all = db.all();
        long from = startOfMonth();
        List<Operation> shown = new ArrayList<>();
        long minDate = Long.MAX_VALUE;
        for (Operation o : all) {
            if (o.date < minDate) minDate = o.date;
            if (!monthOnly || o.date >= from) shown.add(o);
        }

        long income = 0, expense = 0;
        Map<String, Long> sums = new LinkedHashMap<>();
        Map<String, Integer> colors = new LinkedHashMap<>();
        for (Operation o : shown) {
            if (o.income) {
                income += o.amount;
            } else {
                expense += o.amount;
                Long prev = sums.get(o.category);
                sums.put(o.category, (prev == null ? 0 : prev) + o.amount);
                colors.put(o.category, o.cat().color);
            }
        }

        totalIncome.setText("+" + Money.rub(income));
        totalExpense.setText("\u2212" + Money.rub(expense));
        totalBalance.setText(Money.rub(income - expense));

        int days = 1;
        if (monthOnly) {
            days = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
        } else if (minDate != Long.MAX_VALUE) {
            days = (int) Math.max(1, (System.currentTimeMillis() - minDate) / 86400000L + 1);
        }
        avgDay.setText("Средний расход в день: " + Money.rub(expense / Math.max(1, days)));

        List<DonutChart.Slice> slices = new ArrayList<>();
        for (Map.Entry<String, Long> e : sums.entrySet()) {
            slices.add(new DonutChart.Slice(e.getKey(), e.getValue(), colors.get(e.getKey())));
        }
        slices.sort((x, y) -> Long.compare(y.value, x.value));

        chart.setData(slices, a.getString(R.string.chart_center_label), Money.plain(expense));
        chart.setVisibility(slices.isEmpty() ? View.GONE : View.VISIBLE);
        legend.setVisibility(slices.isEmpty() ? View.GONE : View.VISIBLE);
        chartEmpty.setVisibility(slices.isEmpty() ? View.VISIBLE : View.GONE);

        legend.removeAllViews();
        int shownLegend = 0;
        for (DonutChart.Slice s : slices) {
            if (shownLegend++ >= 5) break;
            legend.addView(legendRow(s, expense));
        }

        breakdown.removeAllViews();
        breakdownEmpty.setVisibility(slices.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(a);
        for (DonutChart.Slice s : slices) {
            View row = inflater.inflate(R.layout.item_stat, breakdown, false);
            TextView emoji = row.findViewById(R.id.stat_emoji);
            TextView name = row.findViewById(R.id.stat_name);
            TextView sum = row.findViewById(R.id.stat_sum);
            TextView pct = row.findViewById(R.id.stat_pct);
            emoji.setText(Categories.find(s.label).emoji);
            name.setText(s.label);
            sum.setText(Money.rub(s.value));
            sum.setTextColor(ThemeX.color(a, R.attr.m3_on_surface, 0xFF14161C));
            pct.setText(share(s.value, expense) + "%");
            breakdown.addView(row);
        }

        stylePeriod();
    }

    /**
     * Сменить период. {@code direction} = 1 — следующий период (контент въезжает справа),
     * -1 — предыдущий (слева). Если период уже выбран, показываем короткий отклик.
     */
    private void setPeriod(boolean month, int direction) {
        if (month == monthOnly) {
            nudge(direction);
            return;
        }
        monthOnly = month;
        reload();
        float d = a.getResources().getDisplayMetrics().density;
        content.animate().cancel();
        content.setTranslationX(direction * 44 * d);
        content.setAlpha(0.25f);
        content.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(180)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
    }

    /** Жест/тап в уже выбранную сторону: контент чуть подаётся и возвращается. */
    private void nudge(int direction) {
        float d = a.getResources().getDisplayMetrics().density;
        content.animate().cancel();
        content.setTranslationX(0f);
        content.animate()
                .translationX(-direction * 12 * d)
                .setDuration(90)
                .withEndAction(() -> content.animate().translationX(0f).setDuration(110).start())
                .start();
    }

    private void stylePeriod() {
        periodMonth.setSelected(monthOnly);
        periodAll.setSelected(!monthOnly);
        periodMonth.setTextColor(ThemeX.color(a, monthOnly ? R.attr.m3_primary : R.attr.m3_on_surface_variant, 0xFF4C6FFF));
        periodAll.setTextColor(ThemeX.color(a, monthOnly ? R.attr.m3_on_surface_variant : R.attr.m3_primary, 0xFF4C6FFF));
    }

    private int share(long value, long total) {
        return total <= 0 ? 0 : (int) Math.round(value * 100.0 / total);
    }

    private View legendRow(DonutChart.Slice s, long total) {
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = (int) (9 * d);
        row.setLayoutParams(lp);

        View dot = new View(a);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        bg.setColor(s.color);
        dot.setBackground(bg);
        row.addView(dot, new LinearLayout.LayoutParams((int) (9 * d), (int) (9 * d)));

        TextView name = new TextView(a);
        name.setText(s.label);
        name.setTextColor(ThemeX.color(a, R.attr.m3_on_surface, 0xFF14161C));
        name.setTextSize(12.5f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = (int) (8 * d);
        row.addView(name, nlp);

        TextView pct = new TextView(a);
        pct.setText(share(s.value, total) + "%");
        pct.setTextColor(ThemeX.color(a, R.attr.m3_on_surface_variant, 0xFF7C8394));
        pct.setTextSize(12f);
        pct.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        row.addView(pct);
        return row;
    }
}
