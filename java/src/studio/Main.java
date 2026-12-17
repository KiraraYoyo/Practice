package studio;

import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import static studio.Calculations.*;

public class Main {
    private final Scene scene;
    private final Map<Integer, Stats> stats;
    private final MatchScorer scorer = new WeightedMatchScorer();
    private final boolean csv;

    Main(Scene scene, boolean csv) {
        this.scene = scene;
        this.csv = csv;
        stats = analyze(scene);
    }

    private void show(String message, String type, long... values) {
        if (!csv) {
            System.out.println(message);
            return;
        }
        StringJoiner row = new StringJoiner(",");
        row.add(type);
        for (long value : values) row.add(Long.toString(value));
        System.out.println(row);
    }

    private void statistics() {
        int count = scene.roles.size(), lines = scene.lines.size();
        show("Персонажей " + count + ", реплик " + lines, "project", count, lines);
        stats.forEach((id, s) -> show(scene.roles.get(id).description() + " — реплик " + s.count()
                + ", слов " + s.words() + ", секунд " + s.seconds(),
                "stats", id, s.count(), s.words(), s.seconds()));
    }

    private void candidates(int role) {
        for (Candidate c : ranking(scene.roles.get(role), scene.actors.values(), scorer)) {
            show(c.actor().description() + " — " + c.score() + " баллов",
                    "rank", role, c.actor().id, c.score(), c.actor().rate);
        }
    }

    private void fees() {
        Estimate result = estimate(scene, stats);
        result.fees().forEach((id, amount) -> {
            int actor = scene.cast.get(id);
            show(scene.roles.get(id).name + " — " + scene.actors.get(actor).name
                    + ", " + amount + " руб.", "fee", id, actor, amount);
        });
        for (int id : result.free()) show("Свободна роль " + scene.roles.get(id).name, "free", id);
        String label = result.free().isEmpty() ? "Итого" : "Промежуточный итог";
        show(label + " по гонорарам " + result.total() + " руб.", "total", result.total());
    }

    private static int choose(Scanner input, String prompt, Set<Integer> ids) {
        System.out.println(prompt + " (0 — назад)");
        while (input.hasNextLine()) {
            try {
                int id = Integer.parseInt(input.nextLine().strip());
                if (id == 0 || ids.contains(id)) return id;
            } catch (NumberFormatException ignored) {
                // Повторяем запрос и для нечислового ввода, и для неизвестного ID.
            }
            System.out.println("Введите ID из списка или 0.");
        }
        return 0;
    }

    private void casting(Connection db, Scanner input) throws SQLException {
        scene.roles.values().forEach(role -> System.out.println(role.description()));
        int role = choose(input, "Введите номер роли", scene.roles.keySet());
        if (role == 0) return;
        candidates(role);
        int actor = choose(input, "Назначить актёра по номеру", scene.actors.keySet());
        if (actor == 0) return;
        Store.assign(db, role, actor);
        scene.cast.put(role, actor);
        System.out.println("Сохранено — " + scene.roles.get(role).name + " / " + scene.actors.get(actor).name);
    }

    private void menu(Connection db) throws SQLException {
        Scanner input = new Scanner(System.in);
        while (true) {
            System.out.println("\n1 Объём реплик   2 Актёры   3 Подбор и назначение   4 Гонорары   0 Выход");
            if (!input.hasNextLine()) return;
            switch (input.nextLine().strip()) {
                case "1" -> statistics();
                case "2" -> scene.actors.values().forEach(a -> System.out.println(a.description()));
                case "3" -> casting(db, input);
                case "4" -> fees();
                case "0" -> { return; }
                default -> System.out.println("Введите команду от 0 до 4.");
            }
        }
    }

    public static void main(String[] args) {
        Path folder = Path.of(args.length > 0 ? args[0] : "data/demo");
        Path file = Path.of(args.length > 1 ? args[1] : "studio.db");
        boolean csv = args.length == 3 && args[2].equals("--csv");
        try (Connection db = Store.open(file)) {
            boolean created = Store.initialize(db, folder);
            Main app = new Main(Store.read(db), csv);
            if (csv) {
                app.statistics();
                app.scene.roles.keySet().forEach(app::candidates);
                app.fees();
            } else {
                System.out.println((created ? "Импорт завершён. База " : "Открыта база ") + file);
                app.menu(db);
            }
        } catch (Exception e) {
            System.err.println("Ошибка работы с проектом — " + e.getMessage());
            System.exit(1);
        }
    }
}
