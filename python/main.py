import argparse
import csv
import sys

from calc import analyze, estimate, ranking
from scene import load


def report(folder, machine):
    roles, actors, lines, cast = load(folder)
    stats = analyze(roles, lines)
    amounts, free, total = estimate(stats, actors, cast)
    writer = csv.writer(sys.stdout, lineterminator="\n")

    def show(message, *values):
        if machine:
            writer.writerow(values)
        else:
            print(message)

    show(f"Персонажей {len(roles)}, реплик {len(lines)}", "project", len(roles), len(lines))
    for key, role in roles.items():
        count, words, seconds = stats[key]
        show(f"\n{role['name']} — реплик {count}, слов {words}, секунд {seconds}",
             "stats", key, count, words, seconds)
        for actor, score, rate in ranking(role, actors):
            show(f"  №{actor} {actors[actor]['name']} — {score} баллов, {rate} руб./репл.",
                 "rank", key, actor, score, rate)
    for key, amount in amounts.items():
        show(f"{roles[key]['name']} — {actors[cast[key]]['name']}, {amount} руб.",
             "fee", key, cast[key], amount)
    for key in free:
        show(f"Свободна роль {roles[key]['name']}", "free", key)
    label = "Промежуточный итог" if free else "Итого"
    show(f"{label} по гонорарам {total} руб.", "total", total)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("folder", nargs="?", default="data/demo")
    parser.add_argument("--csv", action="store_true")
    args = parser.parse_args()
    try:
        report(args.folder, args.csv)
    except (ValueError, OSError, csv.Error) as error:
        sys.exit(f"Ошибка загрузки — {error}")
