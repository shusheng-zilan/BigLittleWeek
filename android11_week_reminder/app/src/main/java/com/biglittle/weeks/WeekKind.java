package com.biglittle.weeks;

public enum WeekKind {
    BIG(1, "大周"),
    LITTLE(2, "小周");

    private final int code;
    private final String label;

    WeekKind(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public WeekKind opposite() {
        return this == BIG ? LITTLE : BIG;
    }

    public static WeekKind fromCode(int code) {
        return code == LITTLE.code ? LITTLE : BIG;
    }
}
