package studio;

import java.util.*;
import java.util.regex.Pattern;
import studio.Scene.*;

final class Calculations {
    interface MatchScorer {
        int score(Voice required, Voice offered);
    }

    static final class WeightedMatchScorer implements MatchScorer {
        public int score(Voice required, Voice offered) {
            int points = 0;
            if (required.age().equals(offered.age())) points += 30;
            if (required.pitch().equals(offered.pitch())) points += 30;
            if (required.timbre().equals(offered.timbre())) points += 40;
            return points;
        }
    }

    record Candidate(Actor actor, int score) {}

    static List<Candidate> ranking(Role role, Collection<Actor> actors, MatchScorer scorer) {
        List<Candidate> list = new ArrayList<>();
        for (Actor actor : actors) {
            list.add(new Candidate(actor, scorer.score(role.voice, actor.voice)));
        }
        list.sort(Comparator.comparingInt(Candidate::score).reversed()
                .thenComparingInt(c -> c.actor.rate).thenComparingInt(c -> c.actor.id));
        return list;
    }

    private static final Pattern WORD = Pattern.compile("(?U)[^\\s\\x1c-\\x1f]+");
    record Stats(int count, long words, long seconds) {}

    static Map<Integer, Stats> analyze(Scene scene) {
        Map<Integer, Stats> result = new LinkedHashMap<>();
        for (int id : scene.roles.keySet()) result.put(id, new Stats(0, 0, 0));
        for (Line line : scene.lines) {
            Stats prev = result.get(line.role());
            if (prev == null) throw new IllegalArgumentException("Неизвестный персонаж");
            var matcher = WORD.matcher(line.text());
            long words = prev.words;
            while (matcher.find()) words++;
            result.put(line.role(), new Stats(prev.count + 1, words,
                    prev.seconds + line.end() - line.start()));
        }
        return result;
    }

    record Estimate(Map<Integer, Long> fees, List<Integer> free, long total) {}

    static Estimate estimate(Scene scene, Map<Integer, Stats> stats) {
        Map<Integer, Long> fees = new LinkedHashMap<>();
        List<Integer> free = new ArrayList<>();
        long total = 0;
        for (var entry : scene.cast.entrySet()) {
            int id = entry.getKey();
            Actor actor = scene.actors.get(entry.getValue());
            if (actor == null || !stats.containsKey(id))
                throw new IllegalArgumentException("Неизвестное назначение");
            long fee = (long) stats.get(id).count * actor.rate;
            fees.put(id, fee);
            total += fee;
        }
        for (int id : stats.keySet()) {
            if (!fees.containsKey(id)) free.add(id);
        }
        return new Estimate(fees, free, total);
    }
}
