package com.cnc.calculator.revisor.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AnalysisReport {
    public String fileName;
    public String rawHeader = "%\n";
    public final List<CncProgram> programs = new ArrayList<>();
    public final Map<String, CncProgram> byId = new HashMap<>();
    public final Map<Integer, CncProgram> byNumber = new HashMap<>();
    public final List<AuditFinding> findings = new ArrayList<>();
    public final Set<String> duplicateProgramIds = new HashSet<>();

    public int countEmptyOrStub;
    public int countExactDups;
    public int countPartDups;
    public int countProtected;
    public int countWithDeadTail;
}
