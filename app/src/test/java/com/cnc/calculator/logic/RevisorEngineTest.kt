package com.cnc.calculator.logic

import com.cnc.calculator.revisor.engine.LineDiffEngine
import com.cnc.calculator.revisor.engine.MachineCompareEngine
import com.cnc.calculator.revisor.engine.NcAnalyzer
import com.cnc.calculator.revisor.engine.NcParser
import com.cnc.calculator.revisor.model.AuditFinding
import com.cnc.calculator.revisor.model.DiffLine
import com.cnc.calculator.revisor.model.MachineComparison
import com.cnc.calculator.ui.screens.cncExportEligibleIds
import com.cnc.calculator.ui.screens.cncFavoriteKey
import com.cnc.calculator.revisor.engine.CncMotion
import com.cnc.calculator.revisor.engine.analyzeCncCode
import com.cnc.calculator.revisor.engine.findCncSetupGroups
import com.cnc.calculator.revisor.engine.librarySearchRank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
        assertEquals(50, comparison.entries.single().similarity)
        assertEquals(listOf(DiffLine.Type.REMOVED, DiffLine.Type.ADDED), changes.map { it.type })
        assertEquals(listOf("G00 X10. Z2.", "G00 X15. Z2."), changes.map { it.text })
    }

    @Test
    fun numericSearchAcceptsFragmentsAndRanksExactMatchesFirst() {
        val program = NcParser.parse("O00014 (PartAB758.451.017C V42B)\nT1212\nG00 X10. Z2.\nM30").single()

        assertEquals(0, program.librarySearchRank("00014"))
        assertEquals(0, program.librarySearchRank("О14"))
        assertEquals(1, program.librarySearchRank("758451017"))
        assertEquals(1, program.librarySearchRank("758.451.017"))
        assertEquals(1, program.librarySearchRank("42"))
        assertEquals(2, program.librarySearchRank("t1212"))
        assertNull(program.librarySearchRank("O42"))
        assertEquals(2, program.librarySearchRank("58451"))
        assertEquals(2, program.librarySearchRank("758.451"))
        assertEquals(2, program.librarySearchRank("4"))
        assertNull(program.librarySearchRank("99999"))
        assertEquals(1, NcParser.parse("O1 (AB758451017C)\nM30").single().librarySearchRank("758.451.017"))
        assertNotEquals(cncFavoriteKey(1, program), cncFavoriteKey(2, program))
    }

    @Test
    fun modalAnalysisDistinguishesToolFeedAndRapidInCompactBlocks() {
        val text = "O00014\n(T999 G0)\nN10T0300\nG54G0Z-12.3\nX16.\nG1X12.F0.127\n" +
            "X6.9\nG10X1.\nG0X12.4\nG53Z0.\nM30\nF999S999"
        val analysis = analyzeCncCode(text)
        val motions = analysis.blocks.map { it.motion }

        assertEquals(null, motions[1])
        assertEquals(setOf("T0300"), analysis.tools)
        assertEquals(listOf(3..7), analysis.blocks[2].toolRanges)
        assertEquals(listOf(CncMotion.RAPID, CncMotion.RAPID, CncMotion.FEED, CncMotion.FEED), motions.subList(3, 7))
        assertNull(motions[7])
        assertEquals(CncMotion.RAPID, motions[9])
        assertEquals(setOf(0.127), analysis.feedValues)
        assertTrue(analysis.spindleValues.isEmpty())
        assertEquals(setOf("G54"), analysis.workOffsets)
        assertEquals(setOf("M30"), analysis.endCodes)
        assertEquals(listOf("T0300"), NcParser.parse(text).single().tools)
    }

    @Test
    fun setupsCanComeFromCommentsOrFromCorroboratingCode() {
        val labeled = NcParser.parse(
            "O14 (A758.451.017B)\n(1OP)\nG54 G1 X2. Z-1.\nM30\n" +
                "O22 (A758451017B)\n(УСТ 2)\nG55 G1 X4. Z-3.\nM30"
        )
        val explicit = findCncSetupGroups(labeled).single()
        assertTrue(explicit.confirmedByLabels)
        assertEquals("Деталь 758.451.017", explicit.title)
        assertEquals(listOf(1, 2), explicit.stages.map { it.operationTag.toIntOrNull() })

        val inferred = NcParser.parse(
            "O100\nG54 G1 X2. Z-1.\nX4. Z-3.\nX8. Z-5.\nM30\n" +
                "O101\nG55 G1 X2. Z-1.\nX4. Z-3.\nX8. Z-5.\nM30\n" +
                "O102\nG56 G1 X20. Z-10.\nX40. Z-30.\nX80. Z-50.\nM30"
        )
        val probable = findCncSetupGroups(inferred).single()
        assertEquals(false, probable.confirmedByLabels)
        assertEquals(listOf(100, 101), probable.stages.map { it.programNumber })
        assertTrue(probable.stages.all { it.operationTag.isEmpty() })
    }

    @Test
    fun comparisonFindsRenumberedCodeWithoutGuessingRepeatedNumbers() {
        fun report(text: String) = NcAnalyzer.analyze("backup.nc", NcParser.parse(text))
        val first = report("O1\nG1X2.\nM30\nO50\nG1X5.\nM30\nO50\nG1X6.\nM30")
        val second = report("O2\nG1X2.\nM30\nO50\nG1X7.\nM30")
        val comparison = MachineCompareEngine.compare(first, second)

        assertEquals(1, comparison.countRenumbered)
        assertEquals(0, comparison.countConflicts)
        val same = comparison.entries.single { it.status == MachineComparison.Status.IDENTICAL_DIFF_O }
        assertEquals(1, same.left.programNumber)
        assertEquals(2, same.right.programNumber)
        assertEquals(3, comparison.entries.count { it.status == MachineComparison.Status.AMBIGUOUS_O })
    }

    @Test
    fun lineDiffKeepsSourceNumbersAndAlignsLongUnchangedTails() {
        val original = (1..1100).joinToString("\n") { "N$it G1 X$it" }
        val updated = "\n(added)\n$original"
        val changes = LineDiffEngine.diff(original, updated)
        assertEquals(1, changes.count { it.type != DiffLine.Type.SAME })
        assertEquals(2, changes.first().lineB)
        assertEquals(1, changes[1].lineA)
        assertEquals(3, changes[1].lineB)
        assertEquals(1102, changes.last().lineB)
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

    @Test
    fun highlightsBlockNumbersCyclesAndOperationCommentsIndependently() {
        val text = "N15 G0 X10. (УСТАНОВКА 1)\nN20 G71 P30 Q40\nN30 G80"
        val blocks = analyzeCncCode(text).blocks
        fun ranges(index: Int, ranges: List<IntRange>) = ranges.map { blocks[index].text.substring(it) }

        assertEquals(CncMotion.RAPID, blocks[0].motion)
        assertEquals(listOf("N15"), ranges(0, blocks[0].greenRanges))
        assertEquals(listOf("(УСТАНОВКА 1)"), ranges(0, blocks[0].commentRanges))
        assertEquals(CncMotion.FEED, blocks[1].motion)
        assertEquals(listOf("N20", "G71"), ranges(1, blocks[1].greenRanges))
        assertTrue(ranges(1, blocks[1].codeRanges).contains("P30"))
        assertNull(blocks[2].motion)
    }

    @Test
    fun auditListsTailProgramsSeparatelyFromEarlyEndStubs() {
        val programs = NcParser.parse(
            "O1\nG1 X1\nM30\nG1 X2\nO2\nM02\nG1 X3\nO3\nG1 X4\nM02\nG1 X5"
        )
        val report = NcAnalyzer.analyze("backup.nc", programs)
        val trailing = report.findings.filter { it.category == AuditFinding.Category.TRAILING_CODE }
        val stubs = report.findings.filter { it.category == AuditFinding.Category.EMPTY_OR_STUB }

        assertEquals(2, report.countWithDeadTail)
        assertEquals(listOf(1, 3), trailing.flatMap { it.programs }.map { it.programNumber })
        assertEquals(listOf(2), stubs.flatMap { it.programs }.map { it.programNumber })
        assertTrue(trailing.all { it.recommendedDeleteIds.isEmpty() })
    }

}
