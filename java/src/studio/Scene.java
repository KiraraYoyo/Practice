package studio;

import java.util.*;

public final class Scene {
    final Map<Integer, Role> roles = new LinkedHashMap<>();
    final Map<Integer, Actor> actors = new LinkedHashMap<>();
    final List<Line> lines = new ArrayList<>();
    final Map<Integer, Integer> cast = new LinkedHashMap<>();

    record Voice(String age, String pitch, String timbre) {}

    abstract static class VoiceProfileOwner {
        final int id;
        final String name;
        final Voice voice;

        VoiceProfileOwner(int id, String name, Voice voice) {
            this.id = id;
            this.name = name;
            this.voice = voice;
        }

        String description() {
            return "№" + id + " " + name + " (" + voice.age + ", " + voice.pitch
                    + ", " + voice.timbre + ")";
        }
    }

    static final class Role extends VoiceProfileOwner {
        Role(int id, String name, Voice voice) {
            super(id, name, voice);
        }
    }

    static final class Actor extends VoiceProfileOwner {
        final int rate;

        Actor(int id, String name, Voice voice, int rate) {
            super(id, name, voice);
            if (rate <= 0) throw new IllegalArgumentException("Недопустимый тариф");
            this.rate = rate;
        }

        @Override String description() {
            return super.description() + " — " + rate + " руб./репл.";
        }
    }

    record Line(int role, int start, int end, String text) {
        Line {
            if (start < 0 || start >= end) throw new IllegalArgumentException("Неверное время");
        }
    }
}
