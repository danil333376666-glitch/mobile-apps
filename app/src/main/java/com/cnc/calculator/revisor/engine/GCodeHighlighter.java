package com.cnc.calculator.revisor.engine;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.cnc.calculator.R;

public final class GCodeHighlighter {

    private static final Pattern PAT_PROG = Pattern.compile("^\\s*O\\d+\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PAT_COMMENT = Pattern.compile("\\([^)]*\\)");
    private static final Pattern PAT_G = Pattern.compile("\\bG\\d+(?:\\.\\d+)?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PAT_M = Pattern.compile("\\bM\\d+\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PAT_T = Pattern.compile("\\bT\\d+\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PAT_COORD = Pattern.compile("\\b[XZUWKIRDFSQP]-?\\d+(?:\\.\\d*)?\\b", Pattern.CASE_INSENSITIVE);

    private GCodeHighlighter() {}

    public static CharSequence highlight(Context ctx, String rawCode) {
        int colProg = ctx.getColor(R.color.rev_syn_prog);
        int colG = ctx.getColor(R.color.rev_syn_g);
        int colM = ctx.getColor(R.color.rev_syn_m);
        int colT = ctx.getColor(R.color.rev_syn_t);
        int colCoord = ctx.getColor(R.color.rev_syn_coord);
        int colComment = ctx.getColor(R.color.rev_syn_comment);
        int colDead = ctx.getColor(R.color.rev_syn_dead);

        SpannableStringBuilder ssb = new SpannableStringBuilder();
        String[] lines = rawCode.split("\n", -1);
        boolean afterM30 = false;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int lineStart = ssb.length();
            String prefix = String.format(Locale.US, "%4d | ", i + 1);
            ssb.append(prefix).append(line);
            if (i < lines.length - 1) ssb.append("\n");

            ssb.setSpan(new ForegroundColorSpan(colComment), lineStart, lineStart + prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

            int codeStart = lineStart + prefix.length();
            int codeEnd = codeStart + line.length();

            if (afterM30) {
                ssb.setSpan(new ForegroundColorSpan(colDead), codeStart, codeEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                applyPattern(ssb, line, codeStart, PAT_PROG, colProg);
                applyPattern(ssb, line, codeStart, PAT_G, colG);
                applyPattern(ssb, line, codeStart, PAT_M, colM);
                applyPattern(ssb, line, codeStart, PAT_T, colT);
                applyPattern(ssb, line, codeStart, PAT_COORD, colCoord);
                applyPattern(ssb, line, codeStart, PAT_COMMENT, colComment);
            }

            String stripped = PAT_COMMENT.matcher(line).replaceAll("").toUpperCase(Locale.US);
            if (stripped.matches(".*\\bM(30|02)\\b.*")) {
                afterM30 = true;
            }
        }
        return ssb;
    }

    private static void applyPattern(SpannableStringBuilder ssb, String line, int offset, Pattern pat, int color) {
        Matcher m = pat.matcher(line);
        while (m.find()) {
            ssb.setSpan(new ForegroundColorSpan(color),
                    offset + m.start(),
                    offset + m.end(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
}
