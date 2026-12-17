CREATE TABLE IF NOT EXISTS projects (
    id INTEGER PRIMARY KEY CHECK(id = 1),
    name TEXT NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS characters (
    id INTEGER PRIMARY KEY CHECK(id > 0),
    project_id INTEGER NOT NULL DEFAULT 1 REFERENCES projects(id),
    name TEXT NOT NULL,
    age TEXT NOT NULL,
    pitch TEXT NOT NULL,
    timbre TEXT NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS actors (
    id INTEGER PRIMARY KEY CHECK(id > 0),
    name TEXT NOT NULL,
    age TEXT NOT NULL,
    pitch TEXT NOT NULL,
    timbre TEXT NOT NULL,
    rate INTEGER NOT NULL CHECK(rate > 0)
) STRICT;

CREATE TABLE IF NOT EXISTS replicas (
    id INTEGER PRIMARY KEY,
    character_id INTEGER NOT NULL REFERENCES characters(id),
    start INTEGER NOT NULL CHECK(start >= 0),
    end INTEGER NOT NULL CHECK(end > start),
    text TEXT NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS assignments (
    character_id INTEGER PRIMARY KEY REFERENCES characters(id),
    actor_id INTEGER NOT NULL REFERENCES actors(id)
) STRICT;
