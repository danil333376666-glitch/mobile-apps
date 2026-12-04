package com.cnc.calculator.logic

import com.cnc.calculator.revisor.engine.LineDiffEngine
import com.cnc.calculator.revisor.engine.MachineCompareEngine
import com.cnc.calculator.revisor.engine.NcAnalyzer
import com.cnc.calculator.revisor.engine.NcParser
import com.cnc.calculator.revisor.model.DiffLine
import com.cnc.calculator.revisor.model.MachineComparison
import org.junit.Assert.assertEquals
import org.junit.Test

class RevisorEngineTest {
    @Test
    fun detectsIdenticalCodeUnderDifferentProgramNumbers() {
        val backup = """
            %
            O00014 (Original)
            G90
            G54
            G00 X10. Z2.
            G01 Z0. F0.2
            G00 Z5.
            M30
            O00022 (Copy)
            G90
            G54
            G00  X10. Z2.
            G01 Z0. F0.2 (Same move)
            G00 Z5.
            M30
            %
        """.trimIndent()

        val report = NcAnalyzer.analyze("backup.nc", NcParser.parse(backup))

        assertEquals(2, report.programs.size)
        assertEquals(1, report.countExactDups)
        assertEquals(setOf("O00014", "O00022"), report.duplicateProgramIds)
    }

    @Test
    fun comparesBackupsAndShowsChangedLinesForTheSameProgramNumber() {
        val firstCode = "O00014\nG90\nG00 X10. Z2.\nM30"
        val secondCode = "O00014\nG90\nG00 X15. Z2.\nM30"
        val first = NcAnalyzer.analyze("first.nc", NcParser.parse(firstCode))
        val second = NcAnalyzer.analyze("second.nc", NcParser.parse(secondCode))

        val comparison = MachineCompareEngine.compare(first, second)
        val changes = LineDiffEngine.diff(firstCode, secondCode)
            .filter { it.type != DiffLine.Type.SAME }

        assertEquals(MachineComparison.Status.CONFLICT_SAME_O_DIFF_CODE, comparison.entries.single().status)
        assertEquals(listOf(DiffLine.Type.REMOVED, DiffLine.Type.ADDED), changes.map { it.type })
        assertEquals(listOf("G00 X10. Z2.", "G00 X15. Z2."), changes.map { it.text })
    }
}
