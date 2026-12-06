import csv
from pathlib import Path


def rows(folder, file, header):
    fields = header.split()
    with (Path(folder) / (file + ".csv")).open(encoding="utf-8", newline="") as src:
        reader = csv.reader(src, strict=True)
        if next(reader, None) != fields:
            raise ValueError(f"{file}: неверный заголовок")
        for values in reader:
            row = dict(zip(fields, values, strict=True))
            for key, value in row.items():
                if not value.strip():
                    raise ValueError(f"{file}: пустое поле {key}")
                if key in ("id", "character_id", "actor_id", "start", "end", "rate"):
                    if not value.isascii() or not value.isdecimal() or int(value) > 2147483647:
                        raise ValueError(f"{file}: неверное число {value}")
                    row[key] = int(value)
            yield row


def profiles(folder, file, suffix=""):
    result = {}
    for row in rows(folder, file, "id name age pitch timbre" + suffix):
        if row["id"] in result or not row["id"] or not row.get("rate", 1):
            raise ValueError("Повтор ID, нулевой ID или тариф")
        result[row["id"]] = row
    return result


def load(folder):
    roles = profiles(folder, "characters")
    actors = profiles(folder, "actors", " rate")
    lines = list(rows(folder, "replicas", "character_id start end text"))
    cast = {}
    for row in rows(folder, "assignments", "character_id actor_id"):
        role, actor = row["character_id"], row["actor_id"]
        if role not in roles or actor not in actors or role in cast:
            raise ValueError("Неизвестный ID или повтор назначения")
        cast[role] = actor
    return roles, actors, lines, cast
