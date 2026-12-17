package studio;

import java.nio.file.*;
import java.sql.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static studio.Calculations.*;
import static studio.Scene.*;

class StudioTest {
    @TempDir Path temp;
    final Path control = Path.of("../data/control");
    final MatchScorer scorer = new WeightedMatchScorer();
    Scene scene;

    @BeforeEach void prepare() throws Exception {
        try (var db = Store.open(temp.resolve("scene.db"))) {
            assertTrue(Store.initialize(db, control));
            scene = Store.read(db);
        }
    }

    @Test void statistics() {
        assertEquals(2, scene.roles.size());
        assertEquals(3, scene.lines.size());
        assertEquals(Map.of(1, new Stats(2, 5, 5), 2, new Stats(1, 3, 3)), analyze(scene));
    }

    @Test void empty() {
        scene.lines.clear();
        assertEquals(Map.of(1, new Stats(0, 0, 0), 2, new Stats(0, 0, 0)), analyze(scene));
    }

    @Test void badTimes() {
        assertThrows(IllegalArgumentException.class, () -> new Line(1, -1, 1, "а"));
        assertThrows(IllegalArgumentException.class, () -> new Line(1, 1, 1, "б"));
        assertThrows(IllegalArgumentException.class, () -> new Line(1, 2, 1, "в"));
    }

    @Test void unknown() {
        scene.cast.put(1, 99);
        assertThrows(IllegalArgumentException.class, () -> estimate(scene, analyze(scene)));
        scene.lines.add(new Line(99, 0, 3, "Ау"));
        assertThrows(IllegalArgumentException.class, () -> analyze(scene));
    }

    @Test void rank() {
        var list = ranking(scene.roles.get(1), scene.actors.values(), scorer);
        assertEquals(List.of(2, 1, 3), list.stream().map(c -> c.actor().id).toList());
        assertEquals(List.of(100, 100, 60), list.stream().map(Candidate::score).toList());
    }

    @Test void tie() {
        Voice voice = scene.roles.get(1).voice;
        Actor ten = new Actor(10, "Ян", voice, 100);
        var list = ranking(scene.roles.get(1), List.of(ten, scene.actors.get(2)), scorer);
        assertEquals(2, list.getFirst().actor().id);
    }

    @Test void partial() {
        scene.cast.remove(1);
        assertEquals(new Estimate(Map.of(2, 80L), List.of(1), 80), estimate(scene, analyze(scene)));
    }

    @Test void replaceAndRestart() throws Exception {
        assertEquals(new Estimate(Map.of(1, 200L, 2, 80L), List.of(), 280), estimate(scene, analyze(scene)));
        Path file = temp.resolve("scene.db");
        try (var db = Store.open(file)) {
            Store.assign(db, 1, 1);
            Scene updated = Store.read(db);
            assertEquals(320, estimate(updated, analyze(updated)).total());
        }
        try (var db = Store.open(file)) {
            assertFalse(Store.initialize(db, control));
            Scene saved = Store.read(db);
            assertEquals(3, saved.lines.size());
            assertEquals(Map.of(1, 1, 2, 3), saved.cast);
            assertEquals(320, estimate(saved, analyze(saved)).total());
            Store.assign(db, 2, 1);
            assertEquals(Map.of(1, 1, 2, 1), Store.read(db).cast);
        }
    }

    @Test void constraints() throws Exception {
        try (var db = Store.open(temp.resolve("scene.db")); var sql = db.createStatement()) {
            assertThrows(SQLException.class, () -> Store.assign(db, 1, 999));
            assertThrows(SQLException.class, () -> sql.execute("UPDATE actors SET rate=0"));
            assertThrows(SQLException.class, () -> sql.execute("UPDATE replicas SET end=start"));
            assertThrows(SQLException.class, () -> sql.execute("INSERT INTO assignments VALUES(1,1)"));
        }
    }

    @Test void rollback() throws Exception {
        for (String file : List.of("characters.csv", "actors.csv", "replicas.csv"))
            Files.copy(control.resolve(file), temp.resolve(file));
        Files.writeString(temp.resolve("assignments.csv"), "character_id,actor_id\n1,2\n2,99\n");
        try (var db = Store.open(temp.resolve("failed.db")); var sql = db.createStatement()) {
            assertThrows(SQLException.class, () -> Store.initialize(db, temp));
            for (String table : List.of("projects", "characters", "actors", "replicas", "assignments")) {
                try (var rs = sql.executeQuery("SELECT count(*) FROM " + table)) {
                    assertTrue(rs.next());
                    assertEquals(0, rs.getInt(1));
                }
            }
            assertTrue(Store.initialize(db, control));
        }
    }
}
