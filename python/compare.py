"""Сверка из корня проекта после mvn package. Рабочая БД не используется."""
import csv
import io
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

JAVA = ["java", "--enable-native-access=ALL-UNNAMED", "-Dstdout.encoding=UTF-8", "-jar", "java/target/studio.jar"]
EXPECTED = """project,2,3
stats,1,2,5,5
stats,2,1,3,3
rank,1,2,100,100
rank,1,1,100,120
rank,1,3,60,80
rank,2,3,100,80
rank,2,2,60,100
rank,2,1,60,120
fee,1,2,200
fee,2,3,80
total,280
"""


def run(command, keys=""):
    return subprocess.run(command, input=keys, encoding="utf-8", stdout=subprocess.PIPE,
                          env={**os.environ, "PYTHONIOENCODING": "utf-8"},
                          check=True).stdout


def normalize(text):
    # Сортировка стабильная, сохраняет порядок кандидатов внутри одной роли.
    return sorted(csv.reader(io.StringIO(text)), key=lambda row: (row[0], int(row[1])))


def check(actual, expected):
    if actual != expected:
        raise AssertionError(f"Получено {actual!r}\nОжидалось {expected!r}")


def compare(folder, db, label):
    py = run([sys.executable, "python/main.py", str(folder), "--csv"])
    java = run(JAVA + [str(folder), str(db), "--csv"])
    check(normalize(java), normalize(py))
    rows = normalize(py)
    total = next(row[1] for row in rows if row[0] == "total")
    print(f"{label:<24} {len(rows):>6} {total:>12}     OK", flush=True)
    return rows


def check_lighthouse(db):
    menu = JAVA + ["data/demo", str(db)]
    same_rate = run(menu, "3\n1\n10\n4\n0\n")
    check("Ника — Лина Мох, 560 руб." in same_rate, True)
    check("Итого по гонорарам 1680 руб." in same_rate, True)

    saved = run(menu, "3\n1\n6\n0\n")
    check("Сохранено — Ника / Саша Лис" in saved, True)
    reopened = run(menu, "4\n0\n")
    for line in (f"Открыта база {db}", "Ника — Саша Лис, 400 руб.",
                 "Смотритель — Виктор Яров, 540 руб.", "Радио — Ира Речная, 220 руб.",
                 "Паша — Клим Берег, 360 руб.", "Итого по гонорарам 1520 руб."):
        check(line in reopened.splitlines(), True)


def verify(temp):
    print("Сравнение результатов Python и Java\n")
    print(f"{'Сценарий':<24} {'Строк':>6} {'Сумма, руб.':>12}   Сверка")
    print("─" * 52)
    compare(Path("data/demo"), temp / "demo.db", "Сцена на маяке")
    check_lighthouse(temp / "demo.db")
    folder = Path("data/control")
    db = temp / "control.db"
    check(compare(folder, db, "Мира и Лев"), normalize(EXPECTED))
    menu = JAVA + [str(folder), str(db)]
    output = run(menu, "х\n1\n2\n3\n99\n1\nabc\n1\n4\n0\n")
    for fragment in ("Введите команду", "Сохранено — Мира / Оля", "гонорарам 320 руб."):
        check(fragment in output, True)
    check(output.count("Введите ID из списка"), 2)
    check("гонорарам 320 руб." in run(menu, "4\n0\n"), True)
    modified = shutil.copytree(folder, temp / "replacement")
    cast = modified / "assignments.csv"
    cast.write_text("character_id,actor_id\n1,1\n2,3\n", encoding="utf-8")
    check(compare(modified, db, "Замена исполнительницы"), normalize(EXPECTED.replace("1,2,200", "1,1,240").replace("280", "320")))
    cast.write_text("character_id,actor_id\n2,3\n", encoding="utf-8")
    partial = temp / "partial.db"
    check(compare(modified, partial, "Свободная роль Миры"), normalize(EXPECTED.replace("fee,1,2,200", "free,1").replace("280", "80")))
    output = run(JAVA + [str(modified), str(partial)], "4\n3\n1\n2\n4\n0\n")
    for fragment in ("Свободна роль Мира", "Промежуточный итог по гонорарам 80", "гонорарам 280"):
        check(fragment in output, True)
    print("─" * 52)
    print("Ручной расчёт, ввод, назначение и перезапуск — OK")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as directory:
        verify(Path(directory))
