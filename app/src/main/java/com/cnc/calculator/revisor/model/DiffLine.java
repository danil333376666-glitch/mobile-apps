package com.cnc.calculator.revisor.model;

public class DiffLine {

    public enum Type {
        SAME,
        ADDED,
        REMOVED
    }

    public final Type type;
    public final int lineA;
    public final int lineB;
    public final String text;

    public DiffLine(Type type, int lineA, int lineB, String text) {
        this.type = type;
        this.lineA = lineA;
        this.lineB = lineB;
        this.text = text;
    }
}
