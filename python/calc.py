def analyze(roles, lines):
    stats = {key: [0, 0, 0] for key in roles}
    for line in lines:
        role = line["character_id"]
        if role not in roles:
            raise ValueError("Неизвестный персонаж")
        if not 0 <= line["start"] < line["end"]:
            raise ValueError("Неверное время")
        stats[role][0] += 1
        stats[role][1] += len(line["text"].split())
        stats[role][2] += line["end"] - line["start"]
    return stats


def ranking(role, actors):
    candidates = []
    for key, actor in actors.items():
        score = sum(weight for field, weight in (("age", 30), ("pitch", 30), ("timbre", 40))
                    if role[field] == actor[field])
        candidates.append((key, score, actor["rate"]))
    return sorted(candidates, key=lambda x: (-x[1], x[2], x[0]))


def estimate(stats, actors, cast):
    amounts, free = {}, []
    for role, actor in cast.items():
        if role not in stats or actor not in actors:
            raise ValueError("Неизвестное назначение")
        amounts[role] = stats[role][0] * actors[actor]["rate"]
    for role in stats:
        if role not in cast:
            free.append(role)
    return amounts, free, sum(amounts.values())
