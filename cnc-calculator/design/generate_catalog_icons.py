"""Generate Android vectors for the catalog. Run from any directory with Python 3."""
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app/src/main/res/drawable"
BLUE = "#254E80"
LIGHT = "#9EC1E6"
YELLOW = "#F8B728"
WHITE = "#F9FCFF"
RED = "#933C43"
GREEN = "#2B7761"
PURPLE = "#6B4F85"
BROWN = "#88592C"

def rect(x, y, w, h, r=3):
    return f"M{x+r},{y}h{w-2*r}q{r},0 {r},{r}v{h-2*r}q0,{r} {-r},{r}h{-w+2*r}q{-r},0 {-r},{-r}v{-h+2*r}q0,{-r} {r},{-r}z"

def dot(x, y, r):
    return f"M{x-r},{y}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0z"

def fill(color, path): return (path, color, None, 0)
def line(color, path, width=2.6): return (path, None, color, width)

def plus(x,y): return f"M{x-4},{y}h8 M{x},{y-4}v8"

def tile(color=BLUE): return fill(color, rect(7,7,34,34,8))
def gear():
    return "M20,4h8l2,6 5,2 6,-2 5,7 -4,5v5l4,4 -5,7 -6,-2 -5,2 -2,6h-8l-2,-6 -5,-2 -6,2 -5,-7 4,-4v-5l-4,-5 5,-7 6,2 5,-2z"

def clock(color, extra=""):
    return [fill(color,dot(23,24,18)),fill(LIGHT,dot(23,24,13)),line(color,"M23,15v9l-6,4"),
            fill(YELLOW,dot(23,24,2)+extra)]

def dial():
    return [fill(BLUE,"M6,32a18,18 0 0,1 36,0z"),fill(LIGHT,"M11,30a13,13 0 0,1 26,0z"),
            line(YELLOW,"M24,30l8,-10",3),fill(YELLOW,dot(24,30,3))]

def cloud():
    return fill(BLUE,"M10,30a7,7 0 0,1 -1,-14a9,9 0 0,1 17,-3a7,7 0 0,1 11,4a7,7 0 0,1 -1,13z")

def battery():
    return fill(BLUE,rect(14,9,21,33,4)+rect(20,5,9,5,1))

def bolt():
    return fill(YELLOW,"M26,10L16,26h8l-3,12 12,-17h-9z")

def money():
    return fill(GREEN,rect(7,15,34,23,4))

def percent(close="M26,12l-8,10"):
    return line(WHITE,close,2.4)

def render(name, shapes, folder=OUT, size=48):
    rendered = [f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="48dp" android:height="48dp" android:viewportWidth="{size}" android:viewportHeight="{size}">']
    for path, f, s, w in shapes:
        stroke = f' android:strokeColor="{s}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round"' if s else ""
        fill_attr = f' android:fillColor="{f}"' if f else ""
        rendered.append(f'    <path{fill_attr}{stroke} android:pathData="{escape(path)}"/>')
    rendered.append('</vector>')
    (folder / f"{name}.xml").write_text("\n".join(rendered)+"\n",encoding="utf-8")

ICONS = {
"01_percent": [fill(RED,"M23,6a17,17 0 1,0 17,17H23z"),fill(YELLOW,"M27,3a17,17 0 0,1 17,17H27z"),
               percent("M15,31l9,-9"),fill(WHITE,dot(16,24,1.7)+dot(23,30,1.7))],
"02_average": [fill(RED,rect(7,27,7,13,1)+rect(20,23,7,17,1)+rect(33,16,7,24,1)),
               line(YELLOW,"M8,21l11,-9 8,3 12,-9 M33,6h6v6")],
"03_proportion": [fill(RED,rect(7,7,15,15)+rect(26,7,15,15)+rect(7,26,15,15)),fill(YELLOW,rect(26,26,15,15))],
"04_ratio": [fill(RED,rect(15,14,26,26,5)),fill(YELLOW,rect(6,7,19,19,4)),line(WHITE,"M29,25h5v5 M32,34h-5v-5")],
"05_equations": [line(RED,"M9,17l17,23 M26,17l-17,23",6),line(YELLOW,"M30,10q0,-4 5,-4 5,0 5,4 0,3 -9,8h10",3)],
"06_gcd_lcm": [fill(RED,rect(6,14,26,27,6)+rect(16,7,26,27,6)),fill(WHITE,rect(13,13,22,22,5)),fill(YELLOW,rect(17,17,14,14,3))],
"07_combinations": [fill(RED,rect(16,7,18,16,4)+rect(7,24,18,16,4)),fill(YELLOW,rect(26,24,15,16,4))],
"08_prime_check": [fill(RED,"M5,18l8,-9h22l8,9 -19,23z"),fill("#BD6666","M5,18h38l-19,23 -8,-23 8,-9 8,9 -8,23z"),
                    line(YELLOW,"M6,9l3,3 M42,9l-3,3 M24,6v-3",2)],
"09_random_numbers": [fill(YELLOW,dot(28,20,15)),fill(RED,dot(19,28,14)),fill(WHITE,dot(19,28,9)),
                     line(RED,"M19,24q-6,0 0,4q6,4 0,4q-6,0 0,-4q6,-4 0,-4")],
"10_shapes": [fill(BROWN,rect(14,7,27,27,5)),fill(YELLOW,dot(16,33,10))],
"11_solids": [fill(BROWN,"M15,15v19c0,10 26,10 26,0V15z"),fill("#B18453","M15,15c0,-10 26,-10 26,0s-26,10 -26,0z"),
               fill(YELLOW,"M14,19l-9,18c1,6 17,6 18,0z")],
"12_acceleration": [*dial(),line(BLUE,"M8,36h31")],
"13_angle": [fill(BLUE,"M23,6a18,18 0 1,0 18,18H23z"),fill(YELLOW,"M27,4a16,16 0 0,1 16,16H27z")],
"14_area": [fill(YELLOW,rect(6,6,23,23)),fill(BLUE,rect(17,17,25,25))],
"15_cooking": [fill(BLUE,rect(9,20,30,19,5)+rect(6,16,36,6,2)+rect(19,9,10,4,1)),
               fill(LIGHT,rect(10,13,28,6,2)),fill(YELLOW,"M24,42q-11,-2 -4,-12 0,6 4,4 4,-5 4,-9 10,13 -4,17z")],
"16_data_storage": [tile(),fill(LIGHT,dot(24,22,12)),fill(BLUE,dot(24,22,4)),line(YELLOW,"M15,37l10,-13",4)],
"17_data_transfer": [cloud(),line(YELLOW,"M16,27v14l-4,-5 M16,41l4,-5 M31,42V28l-4,5 M31,28l4,5",3)],
"18_energy": [battery(),bolt()],
"19_force": [fill(BLUE,"M6,26q7,-4 13,4l6,-1 2,-12 8,-1 6,16q2,9 -8,9H6z"),
             fill(LIGHT,rect(28,8,15,17,6)),line(YELLOW,"M16,22l4,2 M22,16l1,4",2)],
"20_fuel": [fill(BLUE,"M8,22c0,-9 7,-16 16,-16h8v10h-8c-3,0 -6,5 -6,9v14H8z"),fill(LIGHT,rect(28,5,15,12,3)),
            line(YELLOW,"M13,29h7",3)],
"21_length": [fill(BLUE,rect(5,8,30,30,9)),fill(LIGHT,dot(20,22,7)),fill(YELLOW,rect(32,23,11,11,2)),
              line(BLUE,"M38,23v6 M42,25v4",1.5)],
"22_number_base": [fill(BLUE,rect(5,7,38,26,5)+rect(21,31,6,8,0)+rect(14,38,20,4,2)),
                   line(YELLOW,"M12,14h6v12h-6z M23,16l4,-2v12 M33,14h4v12h-4z",2)],
"23_power": [fill(BLUE,"M5,19h17l4,6h13q4,0 4,5v5H5z"),fill(LIGHT,"M22,12h10l4,13H25z"),
             fill("#122C47",dot(13,34,9)+dot(37,35,6)),fill(LIGHT,dot(13,34,4)+dot(37,35,2)),
             line(YELLOW,"M36,23v-9l3,-2",3)],
"24_pressure": [fill(BLUE,dot(24,20,15)+rect(14,32,20,9,3)),fill(LIGHT,dot(24,20,11)),
                line(BLUE,"M24,20l6,-6 M14,14l3,2 M32,24l2,2"),fill(YELLOW,dot(24,20,3))],
"25_ring_size": [line(BLUE,"M34,29a10,10 0 1,0 -20,0a10,10 0 1,0 20,0",5),fill(YELLOW,"M13,11l5,-6h12l5,6 -11,11z"),line("#D98C11","M13,11h22",1)],
"26_roman_numerals": [fill(BLUE,rect(6,16,36,24,3)),fill(LIGHT,"M4,17l20,-13 20,13z"),line(WHITE,"M12,22v11 M19,22l4,11 4,-11 M32,22l8,11 M40,22l-8,11",2)],
"27_shoe_size": [fill(BLUE,"M6,12l9,2 7,10 18,4q5,2 4,9H5Q3,24 6,12z"),fill(LIGHT,rect(4,36,40,5,2)),line(YELLOW,"M16,17l5,3 M19,22l6,2",3)],
"28_speed": [fill(BLUE,"M8,24l8,-11h17l7,11 4,4v7H5v-6z"),fill(LIGHT,"M17,17h7v8H11z M27,17h5l6,8H27z"),
              fill("#172F49",dot(13,35,6)+dot(35,35,6)),fill(LIGHT,dot(13,35,2)+dot(35,35,2)),line(YELLOW,"M4,11h6 M3,17h5",2)],
"29_temperature": [fill(BLUE,"M14,4a6,6 0 0,0 -6,6v19a10,10 0 1,0 12,0V10a6,6 0 0,0 -6,-6z"),
                    line(LIGHT,"M14,11v24 M22,14h4 M22,20h4 M22,26h4",2.8),fill(YELLOW,dot(34,27,9)+dot(14,35,4))],
"30_time": clock(BLUE),
"31_torque": [line(BLUE,"M10,38l24,-23",9),line(LIGHT,"M32,16l6,-7 M32,16l8,-1",4),line(YELLOW,"M19,32l-5,-5",4)],
"32_volume": [fill(LIGHT,"M17,13h14l1,6 5,7v12a4,4 0 0,1 -4,4H15a4,4 0 0,1 -4,-4V26l5,-7z"),fill(BLUE,"M11,29q7,-4 13,0t13,0v10q0,3 -4,3H15q-4,0 -4,-3z"),fill(YELLOW,rect(15,7,18,6,2))],
"33_volume_flow": [line(BLUE,"M10,35V18q0,-9 11,-9h7q11,0 11,9v3",8),fill(LIGHT,"M39,25q-11,14 0,14 11,0 0,-14z"),line(YELLOW,"M14,28h6",3)],
"34_weight": [fill(BLUE,rect(6,10,36,30,7)),fill(LIGHT,"M12,10q12,-6 24,0l-3,14H15z"),line(YELLOW,"M24,22l5,-7",2.5),line(LIGHT,"M17,34h14",2.5)],
"35_currency_converter": [fill(YELLOW,rect(6,7,22,6,2)+rect(11,14,21,6,2)+rect(5,21,19,6,2)),fill(GREEN,rect(14,20,29,20,4)),line(WHITE,"M34,25h-7q-4,4 2,5 8,4 -2,6h-3 M29,23v15",2)],
"36_unit_price": [fill(GREEN,"M6,22l13,-14h19v18L24,40z"),fill(WHITE,dot(31,15,3)),line(YELLOW,"M31,15l8,-9 5,-1 -1,4 -6,5",2.5),line(WHITE,"M15,28h9 M19,23v10",2)],
"37_sales_tax": [money(),line(YELLOW,"M29,13L19,30 M18,14l14,17",3),line(YELLOW,"M23,34a4,4 0 1,0 -8,0a4,4 0 1,0 8,0 M35,33a4,4 0 1,0 -8,0a4,4 0 1,0 8,0",2)],
"38_tip": [fill(LIGHT,rect(11,13,26,28,5)),fill(GREEN,rect(9,7,30,8,3)),fill(YELLOW,dot(18,34,5)+dot(28,34,5)+dot(23,27,5))],
"39_loan": [fill(GREEN,"M5,22L24,7l19,15 -5,3v13H10V25z"),fill(YELLOW,dot(27,32,11)),line(BROWN,"M28,26v11 M31,28h-6q-3,3 2,4t3,3h-5",1.7)],
"40_interest": [fill(GREEN,"M10,20q6,-9 18,-6l8,-4 1,9 6,5v10h-6v5h-6l-2,-4h-8l-2,4h-6v-5L6,29z"),
                fill(YELLOW,dot(24,9,5)),line(LIGHT,"M24,20h6 M34,24h1",2)],
"41_bmi": [fill(GREEN,rect(7,7,34,34,5)),fill(LIGHT,"M13,22a11,11 0 0,1 22,0z"),line(BLUE,"M24,22l3,-6"),fill(YELLOW,rect(12,29,24,5,2))],
"42_calories": [fill(GREEN,rect(8,12,11,27,3)),line(LIGHT,"M19,34l-3,-24 -6,-3",2.5),fill(YELLOW,"M31,42c-16,0 -15,-15 -6,-22 -1,6 5,4 7,-4 11,8 15,26 -1,26z")],
"43_body_fat": [fill(GREEN,"M13,7h22l-2,10 4,15 -6,8H17l-6,-8 4,-15z"),fill(LIGHT,"M14,18l10,5 10,-5 1,8 -11,6 -11,-6z"),
                line(YELLOW,"M4,24h5l-3,-3 M44,24h-5l3,-3",2.5)],
"44_age": [fill(PURPLE,rect(6,25,36,15,4)),fill(LIGHT,rect(20,13,8,16,2)),fill(YELLOW,"M24,3q-8,11 0,11 8,0 0,-11z"),line(WHITE,"M11,31q6,5 12,0 6,5 14,0",2)],
"45_date_add_subtract": [*clock(PURPLE),fill(YELLOW,dot(36,34,9)),line(WHITE,plus(36,34),2)],
"46_time_interval": [fill(PURPLE,rect(5,9,36,29,5)),fill(LIGHT,rect(7,17,32,18,2)),line(PURPLE,"M14,7v7 M32,7v7 M13,23h16 M13,29h10",2),
                     fill(YELLOW,dot(36,33,9)),line(WHITE,"M36,29v4h4",2)],
"47_fuel_consumption": [fill(BLUE,"M6,18l5,-7h16l7,7h5v9H6z"),fill(LIGHT,"M13,14h12l3,4H10z"),fill(BLUE,dot(13,27,5)+dot(32,27,5)),
                        line(YELLOW,"M9,41h22q8,-7 0,-8H21",3),fill(YELLOW,dot(9,40,3))],
"48_ohms_law": [tile(),fill(LIGHT,rect(12,12,23,10,2)),line(BLUE,"M17,19q0,-5 4,-5t4,5h-2 M17,19h2",1.6),
                fill(YELLOW,dot(24,32,6)),line(WHITE,"M24,32l3,-3")],
"50_search": [line(BLUE,"M29,28l9,9 M17,10a10,10 0 1,0 0,20a10,10 0 1,0 0,-20",3)],
}

EXTRAS = {
"illuminance": [fill(YELLOW,"M24,7a13,13 0 0,0 -9,22l3,6h12l3,-6a13,13 0 0,0 -9,-22z"),fill(BLUE,rect(18,33,12,8,2)),line(BLUE,"M20,27l4,5 4,-5 M24,2v2 M6,14l5,3 M42,14l-5,3",2)],
"luminance": [fill(YELLOW,dot(24,24,11)),line(BLUE,"M24,4v5 M24,39v5 M4,24h5 M39,24h5 M10,10l4,4 M34,34l4,4 M38,10l-4,4 M14,34l-4,4",3)],
"density": [fill(BLUE,"M5,16l19,-10 19,10v18L24,44 5,34z"),fill(LIGHT,"M5,16l19,10 19,-10 -19,-10z"),fill(YELLOW,"M24,26l19,-10v18L24,44z"),line(BLUE,"M28,32l10,-5 M28,37l10,-5",1.8)],
"dynamic_viscosity": [fill(BLUE,"M24,5C20,14 9,23 9,33a15,15 0 0,0 30,0C39,23 28,14 24,5z"),line(LIGHT,"M16,30q-3,7 4,10",2.5),line(YELLOW,"M25,32h9 M30,28l4,4 -4,4",2)],
"kinematic_viscosity": [fill(BLUE,"M17,4C13,13 4,19 4,27a13,13 0 0,0 26,0C30,19 21,13 17,4z"),fill(YELLOW,"M35,22c-4,8 -9,11 -9,16a9,9 0 0,0 18,0c0,-5 -5,-8 -9,-16z"),line(LIGHT,"M11,25q-2,6 4,9",2.5)],
"amount_of_substance": [line(BLUE,"M24,5c-13,0 -13,38 0,38s13,-38 0,-38 M8,14c-6,9 26,29 32,20S14,5 8,14z M8,34c6,9 38,-11 32,-20S2,25 8,34z",2),fill(YELLOW,dot(24,24,4)+dot(24,5,2.5))],
"heat_capacity": [fill(BLUE,rect(9,20,30,20,5)),fill(LIGHT,rect(7,18,34,5,2)),line(YELLOW,"M18,5c-6,5 5,6 0,11 M29,5c-6,5 5,6 0,11",2.5),line(LIGHT,"M16,31h16",2)],
"thermal_conductivity": [fill(BLUE,"M15,6a5,5 0 0,0 -5,5v17a9,9 0 1,0 10,0V11a5,5 0 0,0 -5,-5z"),line(LIGHT,"M15,12v23",2),line(YELLOW,"M26,15h12l-4,-4 M26,23h16l-4,-4 M26,31h12l-4,-4",2.4)],
"voltage": [tile(),bolt()],
"current": [fill(BLUE,rect(4,11,40,28,6)),line(YELLOW,"M9,30h8l6,-14 5,16 4,-7h6",2.5)],
"resistance": [fill(BLUE,rect(10,15,28,18,5)),line(BLUE,"M4,24h5 M39,24h5",3),line(YELLOW,"M18,17v14 M24,17v14 M30,17v14",2.5)],
"capacitance": [fill(BLUE,rect(4,11,40,26,6)),line(LIGHT,"M10,24h10 M28,24h10"),line(YELLOW,"M20,16v16 M28,16v16",2.8)],
"inductance": [fill(BLUE,rect(4,11,40,26,6)),line(YELLOW,"M8,27h4c0,-12 8,-12 8,0 0,-12 8,-12 8,0 0,-12 8,-12 8,0h4",2)],
"charge": [battery(),line(YELLOW,plus(24,21)+" M20,32h8",2.5)],
"magnetic_induction": [fill(BLUE,"M7,36V23a17,17 0 0,1 34,0v13H31V23a7,7 0 0,0 -14,0v13z"),fill(YELLOW,rect(7,33,10,9,1)+rect(31,33,10,9,1)),line(LIGHT,"M14,11l3,-5 M34,11l-3,-5",2.3)],
"frequency": [fill(BLUE,rect(4,11,40,26,6)),line(LIGHT,"M8,24h32",1.4),line(YELLOW,"M8,24c5,0 5,-9 10,-9s5,18 10,18 5,-9 12,-9",2.2)],
"astronomy": [fill(BLUE,dot(24,24,14)),line(LIGHT,"M14,19q10,-4 19,1",2.4),line(YELLOW,"M11,26c-25,20 48,8 31,-4 -6,-4 -21,0 -31,4z",2.4),line(YELLOW,plus(39,8),1.8)],
}

if __name__ == "__main__":
    for key, art in ICONS.items(): render("icon_" + key, art)
    for key, art in EXTRAS.items(): render("unit_" + key, art)
