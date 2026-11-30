"""Generate the editable vector artwork for mass comparisons."""
from generate_catalog_icons import BROWN, BLUE, GREEN, LIGHT, PURPLE, RED, WHITE, YELLOW
from generate_catalog_icons import dot, rect, fill, line, render, ICONS

def wheels():
    return [fill("#142D49",dot(13,35,6)+dot(35,35,6)),fill(LIGHT,dot(13,35,2)+dot(35,35,2))]

def vehicle(color, body, glass):
    return [fill(color,body),fill(LIGHT,glass),*wheels()]

def bag(color):
    return [line(color,"M17,14v-3q0,-5 7,-5t7,5v3",3),fill(color,rect(9,11,30,32,7)),
            fill(LIGHT,rect(13,25,22,13,3)),fill(YELLOW,rect(21,26,6,7,1))]

ART = {
"feather": [fill(LIGHT,"M8,37c0,-17 18,-32 35,-32 -1,10 -3,19 -11,24l-5,-3 1,5 -8,3 -3,-3v4z"),
            line(BLUE,"M6,42c8,-13 19,-24 30,-30",2.6)],
"paperclip": [line(BLUE,"M18,12l-9,18c-8,16 9,22 16,7l12,-23c4,-9 -7,-13 -11,-4L15,31c-3,5 1,7 4,2l9,-17",3.3)],
"coin": [fill(YELLOW,dot(24,24,17)),line(BROWN,"M24,11v26 M30,17h-8q-8,3 1,7t1,8h-7",2.5)],
"key": [fill(YELLOW,"M8,10a11,11 0 1,0 12,18l13,13 9,-9 -4,-4 -4,4 -4,-4 4,-4 -6,-6a11,11 0 0,0 -20,-8z"),
        fill(WHITE,dot(15,16,4))],
"battery": ICONS["18_energy"],
"egg": [fill("#F2BA69","M24,5c-7,0 -15,15 -15,23a15,15 0 1,0 30,0C39,20 31,5 24,5z"),
        line(WHITE,"M15,27q0,-8 7,-15",2.5)],
"soap": [fill("#B76284",rect(6,14,36,25,7)),fill("#F9B9CE",rect(6,10,36,25,7)),line(WHITE,"M15,24q9,-9 18,-3",2.6)],
"apple": [fill(RED,"M24,16c-14,-9 -25,5 -15,20 6,9 11,9 15,7 5,2 11,1 15,-7 9,-15 -2,-28 -15,-20z"),
          line(BROWN,"M24,16q-1,-6 2,-11",2.7),fill(GREEN,"M26,11q4,-9 14,-7 -2,9 -14,7z")],
"phone": [fill(BLUE,rect(13,5,22,38,5)),fill(LIGHT,rect(16,9,16,27,2)),line(YELLOW,"M19,31l11,-16",2),fill(WHITE,dot(24,39,1.5))],
"mug": [fill(BLUE,"M6,14h27v19q0,7 -7,7H13q-7,0 -7,-7z"),line(BLUE,"M33,18h4q11,8 0,13h-4",4),
        line(YELLOW,"M10,17v13",2.8)],
"hammer":[line(BROWN,"M12,39L28,20",7),fill(BLUE,"M17,10l11,-6 16,14 -8,8 -9,-7 -5,2 -8,-7z")],
"book": [fill(PURPLE,rect(8,6,33,36,4)),fill(LIGHT,rect(10,35,31,5,1)),line(WHITE,"M17,14h16 M17,20h12",2.4)],
"laptop": [fill(BLUE,rect(8,8,32,25,3)),fill(LIGHT,rect(12,11,24,17,1)),fill(BLUE,"M7,32h34l5,6q-2,4 -6,4H8q-4,0 -6,-4z")],
"brick": [fill(RED,"M5,14l25,-8 13,8v24l-26,5 -12,-8z"),fill("#BE6C66","M5,14l25,-8 13,8 -26,6z"),line(WHITE,"M17,21v18 M10,28l6,3 M22,30l15,-4",1.7)],
"monitor": [fill(BLUE,rect(4,7,40,27,4)+rect(21,32,6,8,0)+rect(13,39,22,3,1)),fill(LIGHT,rect(8,11,32,18,2))],
"microwave": [fill(BLUE,rect(5,11,38,26,4)),fill(LIGHT,rect(9,15,24,17,2)),fill(YELLOW,dot(38,24,2)+dot(38,29,2))],
"bicycle": [line(BLUE,"M20,32a8,8 0 1,0 -16,0a8,8 0 1,0 16,0 M44,32a8,8 0 1,0 -16,0a8,8 0 1,0 16,0",3),
            line(YELLOW,"M12,32l10,-15 14,15H12l5,-19h6 M35,31l-4,-19h6",2.2)],
"bag": bag(GREEN),
"anvil": [fill(BLUE,"M5,16h36q-2,9 -13,11l-2,9h9v6H12v-6h7l-3,-9q-10,-2 -11,-11z"),line(LIGHT,"M10,19h26",2)],
"workbench": [fill(BROWN,rect(4,12,40,9,2)+rect(8,19,6,23,1)+rect(34,19,6,23,1)),fill(YELLOW,rect(13,27,22,5,1))],
"fridge": [fill(BLUE,rect(13,5,22,38,4)),line(LIGHT,"M15,19h18 M18,26v8 M18,11v5",2)],
"motor": [fill(BLUE,rect(10,12,26,26,6)+rect(31,21,12,7,1)+rect(7,36,32,5,1)),line(LIGHT,"M17,17v15 M24,17v15 M30,17v15",2.4)],
"scooter": [fill(BLUE,dot(11,36,6)+dot(39,36,6)),line(RED,"M11,31h17l9,4 -8,-26h9 M27,27l-7,-7H10",4)],
"piano": [fill(BROWN,rect(5,8,38,30,4)),fill(WHITE,rect(8,17,32,16,1)),line(BLUE,"M16,19v12 M24,19v12 M32,19v12",2.5)],
"lathe": [fill(BLUE,rect(5,35,38,5,1)+rect(6,13,9,23,2)+rect(33,22,9,13,2)),line(WHITE,"M15,25h18",2),fill(YELLOW,dot(18,25,5))],
"car": ICONS["28_speed"],
"van": vehicle(BLUE,"M5,12h28l9,12v13H5z","M9,16h11v9H9z M23,16h8l6,9H23z"),
"forklift": [*vehicle(YELLOW,"M5,21h17v-8h11v24H5z","M23,16h6v11h-6z"),line(BLUE,"M40,9v27h5",3.4)],
"truck": vehicle(RED,"M4,11h27v10h7l5,8v8H4z","M32,23h5l4,6h-9z"),
"bus": vehicle(BLUE,"M4,13h38v24H4z","M9,17h5v10H9z M17,17h5v10h-5z M25,17h5v10h-5z M33,17h5v10h-5z"),
"excavator": [fill(RED,rect(5,32,35,10,5)),fill(YELLOW,rect(8,23,18,10,2)),line(YELLOW,"M23,28l9,-16 8,9v6",4.2),fill(BLUE,"M39,24h7l-6,8 -5,-4z")],
"train": [fill(RED,rect(8,6,32,31,6)),fill(LIGHT,rect(12,10,24,12,3)),fill(YELLOW,dot(16,31,2)+dot(32,31,2)),line(BLUE,"M16,37l-5,7 M32,37l5,7 M12,42h24",2.5)],
"airplane": [fill(BLUE,"M23,4q5,0 5,6l-1,11 15,8v5l-15,-5v8l5,5v2l-8,-3 -8,3v-2l5,-5v-8L6,34v-5l15,-8V10q0,-6 2,-6z")],
"locomotive": [fill(BLUE,rect(6,24,35,13,3)+rect(9,10,17,16,2)),fill(LIGHT,rect(12,14,10,10,2)),
               fill(YELLOW,rect(33,14,5,11,1)),fill(BROWN,dot(14,37,6)+dot(31,37,6))],
"ship": [fill(BLUE,"M4,29h40l-7,12H12z"),fill(LIGHT,rect(13,15,23,15,2)),fill(RED,rect(20,9,9,7,1)),
         line(YELLOW,"M16,22h16",2.5)],
"spice": [fill(YELLOW,"M7,27q17,14 34,0 -1,12 -17,12 -16,0 -17,-12z"),line(BLUE,"M10,27h28 M15,17l5,-2 M23,13l5,2 M32,19l4,-2",2.4)],
"kettle": [fill(BLUE,"M13,15h20v7l6,15q0,5 -6,5H11q-5,0 -5,-5l5,-9z"),line(BLUE,"M32,18h7q9,8 -1,13",3),line(YELLOW,"M18,13h8",3)],
"vise": [fill(BLUE,rect(6,32,36,8,2)+rect(9,21,29,13,2)+rect(9,10,7,12,1)+rect(27,10,7,12,1)),line(YELLOW,"M22,27h20 M41,22v10",2.6)],
"tire": [fill(BLUE,dot(24,24,17)),fill(LIGHT,dot(24,24,11)),line(BLUE,"M16,24h16 M24,16v16",2.2),fill(YELLOW,dot(24,24,3))],
"engine": [fill(BLUE,rect(6,13,31,24,5)+rect(31,20,12,10,1)),fill(LIGHT,rect(9,17,24,7,2)),line(YELLOW,"M12,29h16",2.4)],
"helicopter": [fill(BLUE,rect(9,22,26,12,5)),line(BLUE,"M33,27l10,-6 M24,22V9 M10,12h28 M14,37h18",2.8),fill(YELLOW,rect(20,23,11,5,2))],
}

if __name__ == "__main__":
    for name, art in ART.items():
        render("mass_" + name, art)
