package com.cnc.calculator.revisor.engine;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.cnc.calculator.revisor.model.CncProgram;

public final class NcParser {

    private static final Pattern PROG_HEADER = Pattern.compile("^\\s*[Oo](\\d{1,5})(?:\\s|$|\\(|;).*");
    private static final Pattern COMMENT_PAT = Pattern.compile("\\(([^)]*)\\)");
    private static final Pattern TOOL_PAT = Pattern.compile("(?<![A-Z])T(\\d{1,4})(?![\\d.])");
    private static final Pattern G_CYCLE_PAT = Pattern.compile("(?<![A-Z])G(70|71|72|74|75|76|83|84|32|96|97|54|55|56|57|58|59)(?![\\d.])");
    private static final Pattern MOTION_PAT = Pattern.compile("(?<![A-Z])(G0?[0-3]|G70|G71|G72|G74|G75|G76|G83|G84|G32|T\\d{1,4}|G65|M98|M97)(?![\\d.])");
    private static final Pattern SUBCALL_PAT = Pattern.compile("(?<![A-Z])(?:G65|M98)(?![\\d.]).*?(?<![A-Z])P(\\d{1,5})(?![\\d.])");
    private static final Pattern X_VAL_PAT = Pattern.compile("(?<![A-Z])X(-?\\d+(?:\\.\\d*)?)");
    private static final Pattern Z_VAL_PAT = Pattern.compile("(?<![A-Z])Z(-?\\d+(?:\\.\\d*)?)");
    private static final Pattern F_VAL_PAT = Pattern.compile("(?<![A-Z])F(\\d+(?:\\.\\d*)?)");
    private static final Pattern PROGRAM_END = Pattern.compile("(?<![A-Z])M(?:30|0?2)(?![\\d.])");
    private static final Pattern LOOP_END = Pattern.compile("(?<![A-Z])M99(?![\\d.])");
    private static final Pattern OP_PAT = Pattern.compile(
            "(?<!\\p{L})(?:OP(?:ER(?:ATION)?)?|ОП(?:ЕРАЦИЯ)?|УСТАНОВ(?:КА)?|УСТ|SETUP)[\\s.№:_-]*0*(\\d{1,3})(?!\\d)"
                    + "|(?<!\\d)0*(\\d{1,3})[\\s._-]*(?:OP|0P|ОП|УСТ)(?!\\p{L})",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private NcParser() {}

    public static String decodeSmart(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return "";
        try {
            CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return decoder.decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1251"));
        }
    }

    public static List<CncProgram> parse(String content) {
        List<CncProgram> result = new ArrayList<>();
        if (content == null || content.isEmpty()) return result;

        String normalized = content.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = normalized.split("\n", -1);

        int currentStart = -1;
        String currentId = null;
        int currentNum = -1;
        StringBuilder currentBlock = new StringBuilder();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();

            if (trimmed.equals("%")) {
                if (currentStart >= 0 && i > currentStart) {
                    result.add(buildProgram(currentId, currentNum, currentBlock.toString()));
                    currentStart = -1;
                    currentId = null;
                    currentBlock.setLength(0);
                }
                continue;
            }

            Matcher hm = PROG_HEADER.matcher(line);
            if (hm.matches()) {
                if (currentStart >= 0) {
                    result.add(buildProgram(currentId, currentNum, currentBlock.toString()));
                }
                String digits = hm.group(1);
                currentNum = Integer.parseInt(digits);
                currentId = String.format(Locale.US, "O%05d", currentNum);
                String origToken = extractOriginalOToken(line);
                if (origToken != null) currentId = origToken;

                currentStart = i;
                currentBlock.setLength(0);
                currentBlock.append(line).append("\n");
            } else if (currentStart >= 0) {
                currentBlock.append(line).append("\n");
            }
        }

        if (currentStart >= 0 && currentBlock.length() > 0) {
            result.add(buildProgram(currentId, currentNum, currentBlock.toString()));
        }

        return result;
    }

    private static String extractOriginalOToken(String line) {
        String t = line.trim();
        int idx = 1;
        while (idx < t.length() && Character.isDigit(t.charAt(idx))) {
            idx++;
        }
        if (idx > 1) {
            return "O" + t.substring(1, idx);
        }
        return null;
    }

    private static CncProgram buildProgram(String progId, int progNum, String rawText) {
        CncProgram p = new CncProgram();
        p.programId = progId;
        p.programNumber = progNum;
        p.rawText = trimTrailingBlankLines(rawText);

        String[] lines = p.rawText.split("\n", -1);
        p.totalLines = lines.length;

        p.title = extractTitle(lines);
        parseTitleMetadata(p);
        if (p.operationTag.isEmpty()) {
            for (String line : lines) {
                Matcher comment = COMMENT_PAT.matcher(line);
                while (comment.find() && p.operationTag.isEmpty()) {
                    p.operationTag = operationIn(comment.group(1));
                }
                int semicolon = line.indexOf(';');
                if (p.operationTag.isEmpty() && semicolon >= 0) {
                    p.operationTag = operationIn(line.substring(semicolon + 1));
                }
                if (!p.operationTag.isEmpty()) break;
            }
        }

        boolean seenM30 = false;
        boolean hasAnyActionBeforeM30 = false;
        boolean hasAnyActionTotal = false;

        Set<String> toolSet = new LinkedHashSet<>();
        Set<String> cycleSet = new LinkedHashSet<>();
        Set<String> pitchSet = new LinkedHashSet<>();
        StringBuilder canonicalBuilder = new StringBuilder();

        for (int i = 0; i < lines.length; i++) {
            String rawLine = lines[i];
            String codeOnly = stripComments(rawLine).trim().toUpperCase(Locale.US);

            if (i == 0) {
                codeOnly = codeOnly.replaceFirst("^O\\d+\\s*", "").trim();
            }

            if (codeOnly.isEmpty()) continue;

            boolean isEndLine = PROGRAM_END.matcher(codeOnly).find();
            boolean isLoopEnd = LOOP_END.matcher(codeOnly).find();
            if (isLoopEnd && !seenM30) {
                p.isAutoLoop = true;
            }

            boolean isAction = MOTION_PAT.matcher(codeOnly).find();
            if (isAction) {
                hasAnyActionTotal = true;
                if (!seenM30) {
                    hasAnyActionBeforeM30 = true;
                }
            }

            if (!seenM30) {
                if (!isEndLine) {
                    p.activeCodeLines++;
                    String canonicalLine = normalizeCodeLine(codeOnly);
                    canonicalBuilder.append(canonicalLine).append('\n');
                    if (!canonicalLine.isEmpty()) p.normalizedCodeLines.add(canonicalLine.replace(" ", ""));
                }
                Matcher tm = TOOL_PAT.matcher(codeOnly);
                while (tm.find()) {
                    toolSet.add("T" + tm.group(1));
                }
                Matcher cm = G_CYCLE_PAT.matcher(codeOnly);
                while (cm.find()) {
                    String g = "G" + cm.group(1);
                    if (!g.equals("G54") && !g.equals("G97")) {
                        cycleSet.add(g);
                    }
                }
                if (codeOnly.contains("G76") || codeOnly.contains("G32")) {
                    Matcher fm = F_VAL_PAT.matcher(codeOnly);
                    if (fm.find()) {
                        String pitch = cleanNumberStr(fm.group(1));
                        pitchSet.add("F" + pitch);
                        p.geometryTokens.add("THR_" + pitch);
                    }
                }
                Matcher sm = SUBCALL_PAT.matcher(codeOnly);
                while (sm.find()) {
                    try {
                        int target = Integer.parseInt(sm.group(1));
                        if (target != p.programNumber) {
                            p.callsPrograms.add(target);
                        }
                    } catch (NumberFormatException ignored) {}
                }
                extractGeometry(codeOnly, p);
            } else {
                if (!isEndLine) {
                    p.tailCodeLines++;
                }
            }

            if (isEndLine) {
                seenM30 = true;
            }
        }

        p.tools.addAll(toolSet);
        p.cycles.addAll(cycleSet);
        p.threadPitches.addAll(pitchSet);
        p.isEmpty = !hasAnyActionTotal;
        p.isStubBeforeM30 = hasAnyActionTotal && !hasAnyActionBeforeM30;
        p.normalizedCodeHash = sha256Short(canonicalBuilder.toString());

        String upperRaw = p.rawText.toUpperCase(Locale.US);
        if (upperRaw.contains("UPOR") || upperRaw.contains("PRUTK") || upperRaw.contains("AVTOMAT") || p.isAutoLoop) {
            p.isBarFeed = true;
        }

        return p;
    }

    private static void extractGeometry(String codeOnly, CncProgram p) {
        if (codeOnly.contains("G28")) return;
        boolean isRapid = codeOnly.startsWith("G00") || codeOnly.startsWith("G0 ");

        Matcher xm = X_VAL_PAT.matcher(codeOnly);
        while (xm.find()) {
            try {
                double val = Double.parseDouble(xm.group(1));
                if (isRapid && val >= 95.0 && !codeOnly.contains("G71")) continue;
                if (Double.isNaN(p.minX) || val < p.minX) p.minX = val;
                if (Double.isNaN(p.maxX) || val > p.maxX) p.maxX = val;
                if (!isRapid) {
                    double q = Math.round(val * 5.0) / 5.0;
                    p.geometryTokens.add("X" + String.format(Locale.US, "%.1f", q));
                }
            } catch (NumberFormatException ignored) {}
        }

        Matcher zm = Z_VAL_PAT.matcher(codeOnly);
        while (zm.find()) {
            try {
                double val = Double.parseDouble(zm.group(1));
                if (isRapid && val >= 20.0) continue;
                if (Double.isNaN(p.minZ) || val < p.minZ) p.minZ = val;
                if (Double.isNaN(p.maxZ) || val > p.maxZ) p.maxZ = val;
                if (!isRapid && val <= 0.0) {
                    double q = Math.round(val * 2.0) / 2.0;
                    p.geometryTokens.add("Z" + String.format(Locale.US, "%.1f", q));
                }
            } catch (NumberFormatException ignored) {}
        }
    }

    private static String extractTitle(String[] lines) {
        if (lines.length == 0) return "";
        Matcher m0 = COMMENT_PAT.matcher(lines[0]);
        if (m0.find()) {
            String t = m0.group(1).trim();
            if (!t.isEmpty()) return t;
        }
        int checked = 0;
        for (int i = 1; i < lines.length && checked < 3; i++) {
            String s = lines[i].trim();
            if (s.isEmpty()) continue;
            checked++;
            if (s.startsWith("(") && s.endsWith(")")) {
                String inner = s.substring(1, s.length() - 1).trim();
                if (!inner.isEmpty() && !inner.toUpperCase(Locale.US).startsWith("OTVOD")) {
                    return inner;
                }
            }
        }
        return "";
    }

    private static void parseTitleMetadata(CncProgram p) {
        String t = p.title == null ? "" : p.title.toUpperCase(Locale.US).trim();
        if (t.isEmpty()) {
            p.prefixFamily = "";
            p.drawingDigits = "";
            p.operationTag = "";
            return;
        }

        p.isNewVariant = t.contains("NOV") || t.contains("NEW") || t.contains("НОВ");

        p.operationTag = operationIn(t);

        String cleaned = stripOperationLabel(t)
                .replaceAll("\\b(NOVAJ|NOVAIJ|NOV\\s*VARIANT|NOV|BAZA\\s*\\d*|BASE|S\\s*PRUTKA|IZ\\s*ZAGOTOVOK|POSLE\\s*FREZ|REZBA|BEZ\\s*TIRE)\\b", " ")
                .trim();

        String letters = cleaned.replaceAll("[^A-Z]", " ").trim();
        String firstWord = letters.isEmpty() ? "" : letters.split("\\s+")[0];
        if (firstWord.equals("GHG") || firstWord.equals("CH")) firstWord = "GH";
        else if (firstWord.equals("ABIK") || firstWord.equals("ABLKA")) firstWord = "ABLK";
        else if (firstWord.equals("KMCI")) firstWord = "KMSI";
        else if (firstWord.equals("OU")) firstWord = "CU";
        else if (firstWord.startsWith("RBM")) firstWord = "RBMK";
        else if (firstWord.startsWith("SGKA")) firstWord = "SGKA";
        else if (firstWord.equals("EI")) firstWord = "EX";
        p.prefixFamily = firstWord;

        String digits = cleaned.replaceAll("[^0-9]", "");
        if (digits.startsWith("0") && digits.length() > 7) {
            digits = digits.substring(1);
        }
        p.drawingDigits = digits;
    }

    static String stripOperationLabel(String label) {
        return OP_PAT.matcher(label).replaceAll(" ");
    }

    private static String operationIn(String label) {
        Matcher op = OP_PAT.matcher(label);
        if (!op.find()) return "";
        return op.group(1) != null ? op.group(1) : op.group(2);
    }

    private static String stripComments(String line) {
        return COMMENT_PAT.matcher(line).replaceAll("").replaceAll(";.*", "");
    }

    private static String normalizeCodeLine(String codeOnly) {
        String noN = codeOnly.replaceFirst("^N\\d+\\s*", "");
        return noN.replaceAll("\\s+", " ").trim();
    }

    private static String cleanNumberStr(String s) {
        if (s.endsWith(".")) return s.substring(0, s.length() - 1);
        return s;
    }

    private static String trimTrailingBlankLines(String text) {
        int end = text.length();
        while (end > 0) {
            char c = text.charAt(end - 1);
            if (c == '\n' || c == '\r' || c == ' ' || c == '\t') {
                end--;
            } else {
                break;
            }
        }
        return text.substring(0, end) + "\n";
    }

    private static String sha256Short(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                hex.append(String.format(Locale.US, "%02x", hash[i]));
            }
            return hex.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
