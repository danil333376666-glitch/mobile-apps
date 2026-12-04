package com.cnc.calculator.revisor.engine;

public final class DemoBackupProvider {

    private DemoBackupProvider() {}

    public static String getDemoBackup() {
        return "%\n"
                + "O00014 (RBM-K7.236-141 OPER.2)\n"
                + "G99\nG97\nG54\n"
                + "T202 (PROHODNOI CHERN)\n"
                + "M03 S1200\nG00 X124. Z3.\nM08\n"
                + "G01 Z0.03 F0.2\nX77. F0.1\nZ-49.5 F0.1\nG00 Z180.\n"
                + "T404 (CHISTOVOI)\n"
                + "G00 X78. Z2.\nG01 Z0 F0.1\nX121.\nX121.9 Z-0.45 F0.03\nZ-4.5 F0.06\nG28 W0\n"
                + "M30\n\n"

                + "O00022 (RBM-K7.236-141 2OP. NOVAJ)\n"
                + "G99\nG96\nG54\nG50 S1200\n"
                + "T202 (KANAVOCHNII G75)\n"
                + "M03 S180\nG00 X126. Z0.03\nM08\n"
                + "G01 X78. F0.05\nG75 Z-3. X97. I1. K3. F0.04\nG28 W0\n"
                + "T404 (CHISTOVOI)\n"
                + "G00 X78. Z2.\nG01 Z0 F0.1\nX121.\nX121.9 Z-0.45 F0.03\nZ-4.5 F0.06\nG28 W0\n"
                + "M30\n\n"

                + "O00039 (KMSI 758.451.017 OPER.2)\n"
                + "G97\nG99\nG54\n"
                + "M30\n"
                + "(STARIY KOD NIZHE M30)\n"
                + "T404\nM03 S1200\nG00 X15. Z1.\nG01 Z0 F0.05\nX0 F0.035\nG00 Z110.\n\n"

                + "O00059 (RASTOCHKA KULACHKOV DLA RITM)\n"
                + "G97\nG99\nG54\n"
                + "T808\nM03 S450\nG00 X11.15 Z0.5\nM08\nG01 Z-12.1 F0.02\nX8. F0.03\nG00 Z110.\n"
                + "M30\n\n"

                + "O00071 (GH 8.980.676)\n"
                + "G99\nG97\nG54\n"
                + "T101 (UPOR)\nG28 W0\n"
                + "T707 (RASTOCHNOI)\nM03 S1200\nG00 X10. Z2.\n"
                + "G71 P30 Q40 U-0.1 W0.04 D0.8 F0.18\n"
                + "N30 X18.7\nG01 Z0\nX17.1 Z-0.8\nZ-10.05\nN40 X6.7\n"
                + "T1111 (REZBA)\nS800\nG00 X16.8 Z4.\nM24\nG76 X18.3 Z-9.5 K0.5 D0.1 F1.\n"
                + "T1212 (OTREZNOI)\nG00 X28. Z-12.\nG01 X-0.5 F0.025\nG28 W0\n"
                + "M30\n\n"

                + "O00073 (GH 8.930.676)\n"
                + "G99\nG97\nG54\n"
                + "T202 (UPOR)\nG28 W0\n"
                + "T707 (RASTOCHNOI)\nM03 S1200\nG00 X10.2 Z2.\n"
                + "G71 P16 Q18 U-0.1 W0.04 D1. F0.17\n"
                + "N16 X19.1\nG01 Z0\nX17.1 Z-1.\nZ-10.05\nN18 X7.\n"
                + "T909 (REZBA)\nS800\nG00 X16.8 Z3.5\nM24\nG76 X18.2 Z-9.5 D0.1 K0.5 F1.\n"
                + "T1212 (OTREZNOI)\nG00 X27.5 Z-12.\nG01 X-0.6 F0.025\nG28 W0\n"
                + "M30\n\n"

                + "O00147 (GH 7.071.913 2 OP)\n"
                + "G99\nG96\nG54\nG50 S1400\n"
                + "T202 (PROHODNOI NARUZHKA)\nM03 S200\nG00 X100. Z5.\n"
                + "G01 Z0 F0.06\nX35.2\nX36. Z-0.4\nZ-11.\nX43.1 Z-14.5\nX90. Z-17.\nG00 Z180.\n"
                + "M30\n\n"

                + "O00191 (GH 7.071.913 2OP)\n"
                + "G99\nG97\nG54\n"
                + "T707 (RASTOCHNOI VNUTRENNIY)\nM03 S1100\nG00 X34.6 Z3.\n"
                + "G01 Z0 F0.04\nX88.9 Z-0.3\nZ-6. R-1.5\nX35. R-4. F0.03\nZ-21.4\nG28 W0\n"
                + "M30\n\n"

                + "O00641 (DETAL S PAZOM)\n"
                + "G99\nG97\nG54\n"
                + "T404\nM03 S1000\nG00 X30. Z2.\nG01 Z-15. F0.08\n"
                + "G65 P1681 A3. B15.\n"
                + "G28 W0\nM30\n\n"

                + "O00906 (E3 8.036.329)\n"
                + "G99\nG97\nG54\n\n"

                + "O01681 (PAZ R3 NEUDALAT)\n"
                + "G99\nG97\n"
                + "T606\nG00 X18. Z2.\nG01 Z-15. F0.05\nG00 X16.\nM99\n\n"

                + "O09010 (PROGREV STANKA)\n"
                + "G97\nM03 S500\nG04 P60.\nM03 S1500\nG04 P60.\nM30\n"
                + "%\n";
    }
}
