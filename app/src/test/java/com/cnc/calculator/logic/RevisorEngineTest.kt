package com.cnc.calculator.logic

import com.cnc.calculator.revisor.engine.LineDiffEngine
import com.cnc.calculator.revisor.engine.MachineCompareEngine
import com.cnc.calculator.revisor.engine.NcAnalyzer
import com.cnc.calculator.revisor.engine.NcParser
import com.cnc.calculator.revisor.model.DiffLine
import com.cnc.calculator.revisor.model.MachineComparison
import com.cnc.calculator.ui.screens.ProgramFilter
import com.cnc.calculator.ui.screens.cncExportEligibleIds
import com.cnc.calculator.ui.screens.cncFavoriteKey
import com.cnc.calculator.ui.screens.matchesLibraryFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun programFiltersUseWorkMetadataAndFavoritesAreScopedToMachine() {
        val program = NcParser.parse("O00014 (Part)\nT1212\nG00 X10. Z2.\nM30").single().apply {
            drawingDigits = "758451017"
            operationTag = "2"
        }

        assertTrue(program.matchesLibraryFilter(ProgramFilter.ALL, "00014", false))
        assertTrue(program.matchesLibraryFilter(ProgramFilter.DRAWING, "758.451.017", false))
        assertTrue(program.matchesLibraryFilter(ProgramFilter.TOOL, "t1212", false))
        assertTrue(program.matchesLibraryFilter(ProgramFilter.OPERATION, "2", false))
        assertFalse(program.matchesLibraryFilter(ProgramFilter.OPERATION, "1", false))
        assertFalse(program.matchesLibraryFilter(ProgramFilter.FAVORITES, "", false))
        assertTrue(program.matchesLibraryFilter(ProgramFilter.FAVORITES, "Part", true))
        assertNotEquals(cncFavoriteKey(1, program), cncFavoriteKey(2, program))
    }

    @Test
    fun exportCannotExcludeProtectedOrAmbiguousProgramNumbers() {
        val programs = NcParser.parse(
            "O14\nG00 X10.\nM30\nO00014\nG00 X20.\nM30\n" +
                "O00022\nG00 X5.\nM30\nO00031\nG00 X3.\nM30"
        )
        programs.single { it.programNumber == 22 }.isProtected = true

        assertEquals(setOf("O00031"), cncExportEligibleIds(programs))
    }
}
