package com.dsh.finance;

/** Одна операция. amount — в копейках. */
public class Operation {
    public long id;
    public long amount;
    public boolean income;
    public String category;
    public String note;
    public long date;
    public long created;

    public Categories.Cat cat() {
        return Categories.find(category, income);
    }
}
