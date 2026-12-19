package com.dsh.finance;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;

/** Экран добавления операции. */
public class AddActivity extends Activity {

    private Db db;
    private boolean income = false;
    private String category = null;
    private long date = System.currentTimeMillis();

    private EditText amount;
    private EditText note;
    private TextView tabExpense;
    private TextView tabIncome;
    private TextView dateValue;
    private GridLayout grid;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeX.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        ThemeX.apply(this);
        super.onCreate(b);
        setContentView(R.layout.activity_add);
        db = new Db(this);

        amount = findViewById(R.id.amount);
        note = findViewById(R.id.note);
        tabExpense = findViewById(R.id.tab_expense);
        tabIncome = findViewById(R.id.tab_income);
        dateValue = findViewById(R.id.date_value);
        grid = findViewById(R.id.categories);

        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.date_row).setOnClickListener(v -> pickDate());
        tabExpense.setOnClickListener(v -> setType(false));
        tabIncome.setOnClickListener(v -> setType(true));
        findViewById(R.id.save).setOnClickListener(v -> submit());

        setType(false);
        renderDate();
        amount.requestFocus();
    }

    private void setType(boolean incomeType) {
        income = incomeType;
        tabIncome.setSelected(incomeType);
        tabExpense.setSelected(!incomeType);
        tabIncome.setTextColor(getColor(incomeType ? R.color.income : R.color.text_secondary));
        tabExpense.setTextColor(getColor(incomeType ? R.color.text_secondary : R.color.expense));
        buildCategories();
    }

    private void buildCategories() {
        grid.removeAllViews();
        category = null;
        float d = getResources().getDisplayMetrics().density;
        int cols = 3;
        int gap = (int) (6 * d);
        int cellW = (int) ((getResources().getDisplayMetrics().widthPixels - 36 * d - gap * (cols - 1)) / cols);

        for (Categories.Cat c : Categories.forType(income)) {
            TextView chip = new TextView(this);
            chip.setText(c.emoji + "  " + c.name);
            chip.setTextSize(13f);
            chip.setGravity(Gravity.CENTER);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setTag(c.name);
            chip.setBackgroundResource(income ? R.drawable.bg_chip_income : R.drawable.bg_chip_expense);
            chip.setTextColor(getColor(R.color.text_primary));
            chip.setSelected(false);

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cellW;
            lp.height = (int) (46 * d);
            lp.setMargins(0, 0, gap, gap);
            chip.setLayoutParams(lp);

            chip.setOnClickListener(v -> selectCategory(c.name));
            grid.addView(chip);
        }
    }

    private void selectCategory(String name) {
        category = name;
        for (int i = 0; i < grid.getChildCount(); i++) {
            TextView chip = (TextView) grid.getChildAt(i);
            boolean on = name.equals(chip.getTag());
            chip.setSelected(on);
            chip.setTextColor(getColor(on ? R.color.on_accent : R.color.text_primary));
        }
    }

    private void renderDate() {
        dateValue.setText(Money.dayFull(date));
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(date);
        new DatePickerDialog(this, (view, y, m, d) -> {
            Calendar n = Calendar.getInstance();
            n.set(y, m, d, 12, 0, 0);
            date = n.getTimeInMillis();
            renderDate();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void submit() {
        long cents = Money.parseCents(amount.getText().toString());
        if (cents <= 0) {
            Toast.makeText(this, R.string.err_amount, Toast.LENGTH_SHORT).show();
            amount.requestFocus();
            return;
        }
        if (category == null) {
            Toast.makeText(this, R.string.err_category, Toast.LENGTH_SHORT).show();
            return;
        }
        Operation o = new Operation();
        o.amount = cents;
        o.income = income;
        o.category = category;
        o.note = note.getText().toString().trim();
        o.date = date;
        db.insert(o);
        finish();
    }
}
