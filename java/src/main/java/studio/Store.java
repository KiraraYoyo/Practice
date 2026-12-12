package studio;

import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import org.apache.commons.csv.*;
import studio.Scene.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Store {
    static Connection open(Path file) throws SQLException, IOException {
        Connection db = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (Statement sql = db.createStatement();
             InputStream resource = Store.class.getResourceAsStream("/schema.sql")) {
            sql.execute("PRAGMA foreign_keys = ON");
            for (String command : new String(resource.readAllBytes(), UTF_8).split(";")) {
                if (!command.isBlank()) sql.execute(command);
            }
            return db;
        } catch (Exception e) {
            db.close();
            throw e;
        }
    }

    static boolean initialize(Connection db, Path folder) throws SQLException, IOException {
        try (Statement sql = db.createStatement()) {
            try (ResultSet rs = sql.executeQuery("SELECT id FROM projects")) {
                if (rs.next()) return false;
            }
            db.setAutoCommit(false);
            try {
                try (var insert = db.prepareStatement("INSERT INTO projects VALUES(1, ?)")) {
                    insert.setString(1, folder.normalize().getFileName().toString());
                    insert.executeUpdate();
                }
                importTable(db, folder, "characters", "id,name,age,pitch,timbre");
                importTable(db, folder, "actors", "id,name,age,pitch,timbre,rate");
                importTable(db, folder, "replicas", "character_id,start,end,text");
                importTable(db, folder, "assignments", "character_id,actor_id");
                db.commit();
                return true;
            } catch (Exception e) {
                db.rollback();
                throw e;
            } finally {
                db.setAutoCommit(true);
            }
        }
    }

    // Имена таблиц и столбцов задаёт только initialize. Данные передаются параметрами.
    private static void importTable(Connection db, Path dir, String table, String header)
            throws IOException, SQLException {
        List<String> fields = Arrays.asList(header.split(","));
        String params = String.join(",", Collections.nCopies(fields.size(), "?"));
        String query = "INSERT INTO " + table + "(" + header + ") VALUES(" + params + ")";
        try (CSVParser csv = CSVFormat.RFC4180.parse(Files.newBufferedReader(dir.resolve(table + ".csv")));
             PreparedStatement insert = db.prepareStatement(query)) {
            Iterator<CSVRecord> rows = csv.iterator();
            if (!rows.hasNext() || !rows.next().toList().equals(fields))
                throw new IOException(table + " — неверный заголовок");
            while (rows.hasNext()) {
                CSVRecord row = rows.next();
                if (row.size() != fields.size()) throw new IOException(table + " — неверное число полей");
                for (int i = 0; i < fields.size(); i++) {
                    String value = row.get(i);
                    if (value.matches("(?U)[\\s\\x1c-\\x1f]*")) throw new IOException(table + " — пустое поле");
                    switch (fields.get(i)) {
                        case "id", "character_id", "actor_id", "start", "end", "rate" -> {
                            if (!value.matches("[0-9]+")) throw new IOException("Недопустимое число " + value);
                            insert.setInt(i + 1, Integer.parseInt(value));
                        }
                        default -> insert.setString(i + 1, value);
                    }
                }
                insert.executeUpdate();
            }
        }
    }

    private static Voice voice(ResultSet rs) throws SQLException {
        return new Voice(rs.getString("age"), rs.getString("pitch"), rs.getString("timbre"));
    }

    static Scene read(Connection db) throws SQLException {
        Scene scene = new Scene();
        try (Statement sql = db.createStatement()) {
            try (var rs = sql.executeQuery("SELECT * FROM characters ORDER BY id")) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    scene.roles.put(id, new Role(id, rs.getString("name"), voice(rs)));
                }
            }
            try (var rs = sql.executeQuery("SELECT * FROM actors ORDER BY id")) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    scene.actors.put(id, new Actor(id, rs.getString("name"), voice(rs), rs.getInt("rate")));
                }
            }
            try (var rs = sql.executeQuery("SELECT * FROM replicas ORDER BY id")) {
                while (rs.next()) scene.lines.add(new Line(rs.getInt("character_id"),
                        rs.getInt("start"), rs.getInt("end"), rs.getString("text")));
            }
            try (var rs = sql.executeQuery("SELECT * FROM assignments ORDER BY character_id")) {
                while (rs.next()) scene.cast.put(rs.getInt("character_id"), rs.getInt("actor_id"));
            }
        }
        return scene;
    }

    static void assign(Connection db, int role, int actor) throws SQLException {
        try (var sql = db.prepareStatement("""
                INSERT INTO assignments(character_id, actor_id) VALUES(?, ?)
                ON CONFLICT(character_id) DO UPDATE SET actor_id = excluded.actor_id
                """)) {
            sql.setInt(1, role);
            sql.setInt(2, actor);
            sql.executeUpdate();
        }
    }
}
