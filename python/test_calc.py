import unittest
from pathlib import Path

from calc import analyze, estimate, ranking
from scene import load

DATA = Path(__file__).resolve().parents[1] / "data"


class SceneTest(unittest.TestCase):
    def setUp(self):
        self.roles, self.actors, self.lines, self.cast = load(DATA / "control")
        self.stats = analyze(self.roles, self.lines)

    def test_stats(self):
        self.assertEqual((len(self.roles), len(self.lines)), (2, 3))
        self.assertEqual(self.stats, {1: [2, 5, 5], 2: [1, 3, 3]})

    def test_empty(self):
        self.assertEqual(analyze(self.roles, []), {1: [0]*3, 2: [0]*3})

    def test_time(self):
        for start, end in [(-1, 2), (2, 2), (3, 1)]:
            with self.assertRaises(ValueError):
                analyze(self.roles, [dict(self.lines[0], start=start, end=end)])

    def test_unknown(self):
        with self.assertRaises(ValueError):
            analyze({}, self.lines)
        with self.assertRaises(ValueError):
            estimate(self.stats, self.actors, {1: 9})

    def test_ranking(self):
        self.assertEqual(ranking(self.roles[1], self.actors),
                         [(2, 100, 100), (1, 100, 120), (3, 60, 80)])

    def test_tie_and_quotes(self):
        roles, actors, lines, _ = load(DATA / "demo")
        self.assertEqual(lines[3]["text"], 'Вызывает катер "Вега", приём.')
        self.assertEqual([x[0] for x in ranking(roles[1], actors)][:2], [2, 10])

    def test_free(self):
        self.assertEqual(estimate(self.stats, self.actors, {2: 3}), ({2: 80}, [1], 80))

    def test_replace(self):
        self.assertEqual(estimate(self.stats, self.actors, self.cast), ({1: 200, 2: 80}, [], 280))
        self.cast[1] = 1
        self.assertEqual(estimate(self.stats, self.actors, self.cast), ({1: 240, 2: 80}, [], 320))
