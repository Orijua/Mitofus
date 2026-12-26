/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orijua.mitofus.feature.effect.EffectType;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Developer-only register of which cue each piece of content plays, as Markdown. It reads the shipped data, the cue files
 * and the cue constants in the code; it is never part of the game. A gap (no pose, no sound, no hit cue) is listed, not
 * refused: only a file that cannot be read or a cue that does not exist is a problem. {@link VfxResourcesTest} stays the
 * authority on what a cue file may hold.
 * <p>
 * What a cue file declares and what the client plays differ by how the cue is used: see {@link Role}. The register keeps
 * the two apart, following {@code VfxPlayer}, {@code VfxTimelines}, {@code FormAuras} and {@code BossAuras}.
 */
final class VfxCoverageRegister {
    /** A cue constant in the code, such as {@code ResourceLocation MARK_CUE = Mitofus.id("light_impact")}. */
    private static final Pattern CODE_CUE = Pattern.compile("ResourceLocation\\s+(\\w+)\\s*=\\s*Mitofus\\.id\\(\"([^\"]+)\"\\)");
    /** The effect types whose moments {@link #moment} knows; a later one is listed as not classified until it is added. */
    private static final Set<EffectType> CLASSIFIED = EnumSet.of(EffectType.AREA_DAMAGE, EffectType.PROJECTILE, EffectType.ARROW_SHOT,
            EffectType.SELF_BUFF, EffectType.AREA_BUFF, EffectType.STONE_SKIN, EffectType.LEAP);
    private static final List<String> MOMENTS = List.of("cast", "launch", "hit", "kill");
    private static final String NONE = "—";
    private static final String NOT_SENT = "n/a";
    private static final String NEVER_SENT = "never sent";
    private static final String NOT_CLASSIFIED = "not classified";

    /** The register text and what stops it from being trusted: unreadable files and references to nothing. */
    record Result(String markdown, List<String> problems) {
    }

    /** How the client plays a cue. Its layers play in every role; the rest depends on it, and nothing is followed further. */
    private enum Role {
        /** Sent by the server on an entity: everything but the aura pulse. */
        EVENT("event", true, true, true, false),
        /** Sent on a projectile, which has no body to pose and no held item. */
        LAUNCH("launch", true, false, true, false),
        /** A beat of a sequence: layers and sounds only. */
        BEAT("beat", true, false, false, false),
        /** The aura of a form or a boss: its layers, and those of its pulse. */
        AURA("aura", false, false, false, true),
        /** The pulse of an aura: layers only. */
        PULSE("aura pulse", false, false, false, false);

        private final String label;
        private final boolean sound;
        private final boolean body;
        private final boolean beats;
        private final boolean pulse;

        Role(String label, boolean sound, boolean body, boolean beats, boolean pulse) {
            this.label = label;
            this.sound = sound;
            this.body = body;
            this.beats = beats;
            this.pulse = pulse;
        }
    }

    /** What plays of one kind of feedback: from the cue itself, and from the beats it plays, by beat cue. */
    private record Feedback(Set<String> own, Map<String, Set<String>> beats) {
        boolean present() {
            return !own.isEmpty() || !beats.isEmpty();
        }

        String cell() {
            List<String> parts = new ArrayList<>(own.stream().map(VfxCoverageRegister::code).toList());
            beats.forEach((beat, values) -> parts.add(codes(values) + " (beat " + code(beat) + ")"));
            return joined(parts);
        }
    }

    /** The cue of one moment of an effect. {@code unsent} says why a cue named there does not play, or is null when it does. */
    private record Moment(String cue, boolean fallback, String unsent) {
        boolean plays() {
            return cue != null && unsent == null;
        }

        String cell() {
            if (cue == null) {
                return NEVER_SENT.equals(unsent) ? NOT_SENT : NONE;
            }
            return code(cue) + (unsent != null ? " (" + unsent + ")" : fallback ? " (fallback)" : "");
        }
    }

    private final Path resources;
    private final Path code;
    private final TreeSet<String> problems = new TreeSet<>();
    private final TreeMap<String, JsonObject> cues = new TreeMap<>();
    /** Every cue id something plays, with the places that play it. */
    private final TreeMap<String, TreeSet<String>> uses = new TreeMap<>();
    /** The roles those places play it in. */
    private final Map<String, Set<Role>> roles = new HashMap<>();
    /** Every cue id named where nothing plays it, with the places that name it. */
    private final TreeMap<String, TreeSet<String>> unplayed = new TreeMap<>();
    /** {@code File.CONSTANT} to cue id. */
    private final TreeMap<String, String> codeCues = new TreeMap<>();
    private final TreeSet<String> castsWithoutSound = new TreeSet<>();
    private final TreeSet<String> attacksWithoutHitCue = new TreeSet<>();
    private final TreeSet<String> hitCuesWithoutSound = new TreeSet<>();

    private VfxCoverageRegister(Path resources, Path code) {
        this.resources = resources;
        this.code = code;
    }

    static Result generate(Path resources, Path code, String sourceCommit) throws IOException {
        return new VfxCoverageRegister(resources, code).build(sourceCommit);
    }

    private Result build(String sourceCommit) throws IOException {
        readCues();
        readCodeCues();
        TreeMap<String, JsonObject> skills = content("skill");
        String skillTable = skills(skills);
        String elements = elements();
        String forms = forms();
        String signatures = signatures();
        String statuses = table(List.of("Status", "Effect", "Feedback"), rows(content("status"), (id, json) ->
                List.of(code(id), code(text(json, "effect", NONE)), "code-owned: particles of the effect class; no cue field")));
        String passives = table(List.of("Passive", "Bonus types", "Feedback"), rows(content("passive"), (id, json) ->
                List.of(code(id), bonusTypes(json), "no cue field: a quiet stat, or feedback owned by the code of its bonus")));
        String dialogue = table(List.of("Profile", "Feedback"), rows(content("dialogue"), (id, json) ->
                List.of(code(id), "manual: text only, no cue field")));
        String codeOwned = table(List.of("Constant", "Cue"), codeCues.entrySet().stream()
                .map(entry -> List.of(code(entry.getKey()), code(entry.getValue()))).toList());
        otherReferences();
        cueReferences();
        String cueTable = cueTable();

        StringBuilder out = new StringBuilder();
        out.append("# Cue coverage register\n\nGenerated by `VfxCoverageTest`; do not edit. Source commit: `").append(sourceCommit).append("`.\n\n");
        out.append("- (fallback): the content names no cue and the code plays this one. (never sent): the field is there, but the effect type does not use it, so it is no use of the cue.\n");
        out.append("- `").append(NONE).append("`: nothing is named or found. It is a fact to review, not an error, and never proof of silence: vanilla sounds and code-owned feedback still play.\n");
        out.append("- `").append(NOT_SENT).append("`: the effect type has no such moment.\n");
        out.append("- Pose, sound and screen are what the client plays in that role, not all the files declare. (beat ...): it comes from a direct beat of the cue's sequence.\n");
        out.append("- What each role plays besides layers: an event, its pose, sounds and beats; a launch, its sounds and beats; a beat, its sounds; an aura, the layers of its pulse; an aura pulse, nothing. Beats and pulses are not followed further.\n");
        out.append("- Conditions the tables do not show: a screen frame is only for the player who acts, and a beat's also needs the transformation sequence setting; in the air, in water or riding only the last beat plays; in first person your own aura plays only its first_person layers. Players can turn poses and effects off.\n");
        out.append("- Ids without a namespace are `mitofus:`. An external id belongs to a namespace this mod ships no assets for, so this register does not check it. That is no exemption: VfxResourcesTest still refuses a shipped vfx object, beat or aura pulse whose cue has no file in this mod.\n\n");
        out.append("## Counts\n\n").append(counts(skills)).append('\n');
        section(out, "Skills", "One row per effect. Pose, sound and screen name the moments that play them.", skillTable);
        section(out, "Elements", "The cues every form and boss of the element shares.", elements);
        section(out, "Forms", "A form names no cue: it inherits those of its element.", forms);
        section(out, "Signatures", "Only a spell rule names cues. Arrow looks, procs and attributes are owned by code or have no feedback of their own.", signatures);
        section(out, "Statuses", "", statuses);
        section(out, "Passives", "", passives);
        section(out, "Dialogue", "Service actions (shops, forge, travel) are not in this register either: they have no cue field and are reviewed by hand.", dialogue);
        section(out, "Cues named in code", "", codeOwned);
        section(out, "Cues", "A cue with several users is shared: a change to it reaches all of them. Declared but not played names what the file has and a role leaves out.", cueTable);
        return new Result(out.toString(), List.copyOf(problems));
    }

    // --- Reading ---

    private void readCues() throws IOException {
        Path assets = resources.resolve("assets");
        for (Path namespace : children(assets)) {
            Path folder = namespace.resolve("vfx");
            for (Path file : jsonFiles(folder)) {
                read(file).ifPresent(json -> cues.put(id(namespace, folder, file), json));
            }
        }
    }

    /** The beats and pulses cues name, once every other use is known: they play only from a cue whose role plays them. */
    private void cueReferences() {
        for (String cue : cues.keySet()) {
            for (String beat : beats(cue)) {
                refer(beat, "cue " + cue + " beat", plays(cue, role -> role.beats) ? Role.BEAT : null);
            }
            String pulse = pulse(cue);
            if (pulse != null) {
                refer(pulse, "cue " + cue + " aura pulse", plays(cue, role -> role.pulse) ? Role.PULSE : null);
            }
        }
    }

    private void readCodeCues() throws IOException {
        if (!Files.isDirectory(code)) {
            return;
        }
        List<Path> files;
        try (Stream<Path> walk = Files.walk(code)) {
            files = walk.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        }
        for (Path file : files) {
            Matcher matcher = CODE_CUE.matcher(Files.readString(file));
            while (matcher.find()) {
                String cue = "mitofus:" + matcher.group(2);
                // Other ids share the pattern (screens, sounds), so without the cue suffix only an existing cue counts.
                if (matcher.group(1).endsWith("_CUE") || cues.containsKey(cue)) {
                    String constant = file.getFileName().toString().replace(".java", "") + "." + matcher.group(1);
                    codeCues.put(constant, cue);
                    use(cue, "code " + constant, Role.EVENT);
                }
            }
        }
    }

    /** Every definition of a kind by id, in id order, from every namespace the mod ships. */
    private TreeMap<String, JsonObject> content(String kind) throws IOException {
        TreeMap<String, JsonObject> found = new TreeMap<>();
        for (Path namespace : children(resources.resolve("data"))) {
            Path folder = namespace.resolve("mitofus").resolve(kind);
            for (Path file : jsonFiles(folder)) {
                read(file).ifPresent(json -> found.put(id(namespace, folder, file), json));
            }
        }
        return found;
    }

    /** The {@code vfx} objects of every other kind of data, such as item options: no table of their own, but their cues are used. */
    private void otherReferences() throws IOException {
        Path data = resources.resolve("data");
        for (Path file : jsonFiles(data)) {
            String name = slashes(data.relativize(file));
            if (!name.matches("[^/]+/mitofus/(skill|element_type)/.*")) {
                guarded("data " + name, null, () -> {
                    vfxOf(name, JsonParser.parseString(text(file)));
                    return null;
                });
            }
        }
    }

    private void vfxOf(String name, JsonElement json) {
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(element -> vfxOf(name, element));
        } else if (json.isJsonObject()) {
            json.getAsJsonObject().entrySet().forEach(field -> {
                if (field.getKey().equals("vfx") && field.getValue().isJsonObject()) {
                    field.getValue().getAsJsonObject().entrySet().forEach(cue -> use(cue.getValue().getAsString(), "data " + name + " " + cue.getKey(), Role.EVENT));
                } else {
                    vfxOf(name, field.getValue());
                }
            });
        }
    }

    private static String text(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    private Optional<JsonObject> read(Path file) throws IOException {
        try {
            return Optional.of(JsonParser.parseString(Files.readString(file)).getAsJsonObject());
        } catch (RuntimeException broken) {
            problems.add(slashes(resources.relativize(file)) + ": not a readable JSON object");
            return Optional.empty();
        }
    }

    // --- Content ---

    private String skills(TreeMap<String, JsonObject> skills) {
        return table(List.of("Skill", "Effect", "Cast", "Launch", "Hit", "Kill", "Pose", "Sound", "Screen", "Notes"),
                skills.entrySet().stream().flatMap(skill -> guarded("skill " + skill.getKey(), List.<List<String>>of(), () -> {
                    List<List<String>> rows = new ArrayList<>();
                    JsonArray effects = skill.getValue().getAsJsonArray("effects");
                    for (int i = 0; i < effects.size(); i++) {
                        rows.add(effect(skill.getKey(), i, effects.get(i).getAsJsonObject()));
                    }
                    return rows;
                }).stream()).toList());
    }

    private List<String> effect(String skill, int index, JsonObject effect) {
        String name = effect.get("type").getAsString();
        String where = "skill " + skill + " effects[" + index + "]";
        EffectType type = Arrays.stream(EffectType.values()).filter(value -> value.getSerializedName().equals(name)).findFirst().orElse(null);
        if (type == null) {
            problems.add(where + ": unknown effect type " + name);
            return List.of(code(skill), code(name), NONE, NONE, NONE, NONE, NONE, NONE, NONE, "unknown effect type");
        }
        JsonObject vfx = effect.has("vfx") ? effect.getAsJsonObject("vfx") : new JsonObject();
        Map<String, Moment> moments = new LinkedHashMap<>();
        for (String moment : MOMENTS) {
            moments.put(moment, moment(type, moment, text(vfx, moment, null)));
        }
        moments.forEach((moment, cue) -> {
            if (cue.cue != null) {
                refer(cue.cue, where + " " + moment + (cue.unsent != null ? " (" + cue.unsent + ")" : cue.fallback ? " (fallback)" : ""),
                        cue.unsent != null ? null : role(moment));
            }
        });
        Moment cast = moments.get("cast");
        if (cast.plays() && !sound(cast.cue, EnumSet.of(Role.EVENT)).present()) {
            castsWithoutSound.add(skill);
        }
        Moment hit = moments.get("hit");
        if (type.dealsDamage() && hit.cue == null) {
            attacksWithoutHitCue.add(skill);
        }
        if (hit.plays() && !sound(hit.cue, EnumSet.of(Role.EVENT)).present()) {
            hitCuesWithoutSound.add(hit.cue);
        }
        return List.of(code(skill), code(name), cast.cell(), moments.get("launch").cell(), hit.cell(), moments.get("kill").cell(),
                having(moments, this::pose), having(moments, this::sound), having(moments, this::screen), notes(type, where, effect, vfx));
    }

    /** What the code of each effect type does with a moment: see the {@code apply} of each effect and {@link VfxEvents}. */
    private Moment moment(EffectType type, String moment, String named) {
        String fallback = switch (type) {
            case AREA_DAMAGE -> switch (moment) {
                case "cast" -> "VfxEvents.DEFAULT_AREA_DAMAGE";
                case "hit" -> "";
                case "kill" -> "VfxEvents.DEFAULT_KILL";
                default -> null;
            };
            case PROJECTILE, ARROW_SHOT -> switch (moment) {
                case "cast" -> "VfxEvents.DEFAULT_PROJECTILE";
                case "kill" -> "VfxEvents.DEFAULT_KILL";
                default -> "";
            };
            case SELF_BUFF, AREA_BUFF -> moment.equals("cast") ? "VfxEvents.DEFAULT_SELF_BUFF" : null;
            case STONE_SKIN -> switch (moment) {
                case "cast" -> "StoneSkinEffect.DEFAULT_CAST";
                case "hit" -> "StoneSkinEffect.DEFAULT_HIT";
                default -> null;
            };
            // Leap, and any type added later until its moments are written here.
            default -> null;
        };
        if (fallback == null) {
            return new Moment(named, false, CLASSIFIED.contains(type) ? NEVER_SENT : NOT_CLASSIFIED);
        }
        return named != null || fallback.isEmpty() ? new Moment(named, false, null) : new Moment(codeCue(fallback), true, null);
    }

    private static Role role(String moment) {
        return moment.equals("launch") ? Role.LAUNCH : Role.EVENT;
    }

    private String notes(EffectType type, String where, JsonObject effect, JsonObject vfx) {
        List<String> notes = new ArrayList<>();
        if (type == EffectType.LEAP) {
            notes.add("this type sends no cue");
        } else if (!CLASSIFIED.contains(type)) {
            notes.add("effect type not classified in this register yet");
        }
        if (type == EffectType.ARROW_SHOT && effect.has("mirror_seconds") && effect.get("mirror_seconds").getAsInt() > 0) {
            notes.add("code-owned: mark " + code(codeCue("MirrorArrow.MARK_CUE")) + ", strike " + code(codeCue("MirrorArrow.STRIKE_CUE")));
        }
        if (type == EffectType.STONE_SKIN) {
            String expire = text(effect, "expire", null);
            String cue = expire != null ? expire : codeCue("StoneSkinEffect.DEFAULT_EXPIRE");
            use(cue, where + " expire", Role.EVENT);
            notes.add("expires with " + code(cue) + (expire == null ? " (fallback)" : ""));
        }
        if (type == EffectType.AREA_DAMAGE && effect.has("particle") && !effect.has("vfx")) {
            notes.add("legacy particle");
        }
        vfx.keySet().stream().filter(key -> !MOMENTS.contains(key)).sorted().forEach(key -> notes.add("unknown vfx field " + code(key)));
        return notes.isEmpty() ? NONE : String.join("; ", notes);
    }

    private String elements() throws IOException {
        return table(List.of("Element", "Equip", "Unequip", "Aura by form level", "Strong hit", "Boss aura by phase"), rows(content("element_type"), (id, json) -> {
            JsonObject vfx = json.has("vfx") ? json.getAsJsonObject("vfx") : new JsonObject();
            List<String> steps = new ArrayList<>();
            if (vfx.has("aura_steps")) {
                for (JsonElement step : vfx.getAsJsonArray("aura_steps")) {
                    String level = step.getAsJsonObject().get("level").getAsString();
                    String cue = step.getAsJsonObject().get("cue").getAsString();
                    // FormAuras skips a cue with no aura block; BossAuras plays it.
                    boolean skipped = cues.containsKey(cue) && !cues.get(cue).has("aura");
                    refer(cue, "element " + id + " aura_steps " + level + (skipped ? " (no aura block)" : ""), skipped ? null : Role.AURA);
                    steps.add(level + ": " + code(cue) + (skipped ? " (no aura block: not played)" : ""));
                }
            }
            List<String> phases = new ArrayList<>();
            if (vfx.has("boss_aura")) {
                for (JsonElement cue : vfx.getAsJsonArray("boss_aura")) {
                    phases.add(code(used(cue.getAsString(), "element " + id + " boss_aura", Role.AURA)));
                }
            }
            return List.of(code(id), named(vfx, "equip", "element " + id), named(vfx, "unequip", "element " + id), joined(steps),
                    named(vfx, "strong_hit", "element " + id), joined(phases));
        }));
    }

    private String forms() throws IOException {
        Set<String> elements = content("element_type").keySet();
        return table(List.of("Form", "Element", "Feedback"), rows(content("form"), (id, json) -> {
            String element = json.get("type").getAsString();
            if (!elements.contains(element) && !external(element)) {
                problems.add("form " + id + ": element " + element + " has no file");
            }
            return List.of(code(id), code(element), "inherited from the element");
        }));
    }

    private String signatures() throws IOException {
        return table(List.of("Signature", "Cast cue", "Hit cue", "Rules"), rows(content("signature"), (id, json) -> {
            JsonObject spell = json.has("spell_status") ? json.getAsJsonObject("spell_status") : new JsonObject();
            return List.of(code(id), named(spell, "cast_cue", "signature " + id), named(spell, "hit_cue", "signature " + id),
                    joined(json.keySet().stream().sorted().map(VfxCoverageRegister::code).toList()));
        }));
    }

    private static String bonusTypes(JsonObject passive) {
        TreeSet<String> types = new TreeSet<>();
        if (passive.has("bonuses")) {
            passive.getAsJsonArray("bonuses").forEach(bonus -> types.add(bonus.getAsJsonObject().get("type").getAsString()));
        }
        return types.isEmpty() ? NONE : codes(types);
    }

    private String cueTable() {
        return table(List.of("Cue", "Layers", "Played as", "Sound", "Pose", "Screen", "Declared but not played", "Used by", "Named without playing it"),
                cues.entrySet().stream().map(entry -> {
                    String cue = entry.getKey();
                    Set<Role> played = roles.getOrDefault(cue, Set.of());
                    String notPlayed = unplayed.containsKey(cue) ? String.join("; ", unplayed.get(cue)) : NONE;
                    return List.of(code(cue), guarded("cue " + cue, NONE, () -> layers(entry.getValue())),
                            joined(played.stream().map(role -> role.label).toList()), sound(cue, played).cell(), pose(cue, played).cell(),
                            screen(cue, played).cell(), dropped(cue, played),
                            uses.containsKey(cue) ? String.join("; ", uses.get(cue)) : unplayed.containsKey(cue) ? NONE : "no reference found", notPlayed);
                }).toList());
    }

    /** What the file of a cue declares that a role leaves out. */
    private String dropped(String cue, Set<Role> played) {
        JsonObject json = cues.get(cue);
        List<String> parts = new ArrayList<>();
        for (Role role : played) {
            List<String> missing = new ArrayList<>();
            if (json.has("sound") && !role.sound) {
                missing.add("sound");
            }
            if (json.has("pose") && !role.body) {
                missing.add("pose");
            }
            if (json.has("held_look_ticks") && !role.body) {
                missing.add("held look");
            }
            if (json.has("sequence") && !role.beats) {
                missing.add("sequence");
            }
            if (json.has("aura") && !role.pulse) {
                missing.add("aura");
            }
            if (!missing.isEmpty()) {
                parts.add("as " + role.label + ": " + String.join(", ", missing));
            }
        }
        return parts.isEmpty() ? NONE : String.join("; ", parts);
    }

    private String counts(TreeMap<String, JsonObject> skills) {
        List<String> notPlayed = cues.keySet().stream().filter(cue -> !uses.containsKey(cue) && unplayed.containsKey(cue)).toList();
        List<String> unused = cues.keySet().stream().filter(cue -> !uses.containsKey(cue) && !unplayed.containsKey(cue)).toList();
        List<String> dropping = cues.keySet().stream().filter(cue -> !dropped(cue, roles.getOrDefault(cue, Set.of())).equals(NONE)).toList();
        return "- Skills: " + skills.size() + "\n- Skill casts with no sound: " + listed(castsWithoutSound)
                + "\n- Damaging skills that name no hit cue: " + listed(attacksWithoutHitCue)
                + "\n- Skill hit cues with no sound: " + listed(hitCuesWithoutSound)
                + "\n- Cue files: " + cues.size() + "; declaring a sound " + direct(cue -> cue.has("sound"))
                + ", pose " + direct(cue -> cue.has("pose")) + ", screen layer " + direct(cue -> layerTypes(cue).contains("screen"))
                + "\n- Cue files that declare something a role leaves out: " + listed(dropping)
                + "\n- Cue files named only where nothing plays them: " + listed(notPlayed)
                + "\n- Cue files no reference was found for: " + listed(unused) + "\n";
    }

    private long direct(Predicate<JsonObject> test) {
        return cues.entrySet().stream().filter(cue -> guarded("cue " + cue.getKey(), false, () -> test.test(cue.getValue()))).count();
    }

    // --- Cues ---

    private Feedback sound(String cue, Set<Role> played) {
        return feedback(cue, played, role -> role.sound, true, json -> json.has("sound") ? json.getAsJsonArray("sound").asList().stream()
                .map(sound -> sound.getAsJsonObject().get("event").getAsString()).toList() : List.of());
    }

    private Feedback pose(String cue, Set<Role> played) {
        return feedback(cue, played, role -> role.body, false, json -> json.has("pose") ? List.of(json.get("pose").getAsString()) : List.of());
    }

    private Feedback screen(String cue, Set<Role> played) {
        return feedback(cue, played, role -> true, true, json -> json.has("layers") ? json.getAsJsonArray("layers").asList().stream()
                .map(JsonElement::getAsJsonObject).filter(layer -> "screen".equals(text(layer, "type", "particles")))
                .map(layer -> layer.get("texture").getAsString()).toList() : List.of());
    }

    /** What {@code read} finds in the cue, if one of its roles plays it, and in its direct beats, if {@code inBeats} and a role plays those. */
    private Feedback feedback(String cue, Set<Role> played, Predicate<Role> own, boolean inBeats, Function<JsonObject, List<String>> read) {
        TreeMap<String, Set<String>> beats = new TreeMap<>();
        if (inBeats && played.stream().anyMatch(role -> role.beats)) {
            for (String beat : beats(cue)) {
                Set<String> found = read(beat, read);
                if (!found.isEmpty()) {
                    beats.put(beat, found);
                }
            }
        }
        return new Feedback(played.stream().anyMatch(own) ? read(cue, read) : Set.of(), beats);
    }

    private Set<String> read(String cue, Function<JsonObject, List<String>> read) {
        JsonObject json = cues.get(cue);
        return json == null ? Set.of() : new TreeSet<>(guarded("cue " + cue, List.<String>of(), () -> read.apply(json)));
    }

    /** The cues the sequence of a cue names. */
    private List<String> beats(String cue) {
        JsonObject json = cues.get(cue);
        return json == null || !json.has("sequence") ? List.of() : guarded("cue " + cue, List.<String>of(), () ->
                json.getAsJsonObject("sequence").getAsJsonArray("beats").asList().stream()
                        .map(beat -> beat.getAsJsonObject().get("cue").getAsString()).toList());
    }

    /** The cue the aura of a cue names as its pulse, or null. */
    private String pulse(String cue) {
        JsonObject json = cues.get(cue);
        return !json.has("aura") ? null : guarded("cue " + cue, null, () -> text(json.getAsJsonObject("aura"), "pulse", null));
    }

    private boolean plays(String cue, Predicate<Role> what) {
        return roles.getOrDefault(cue, Set.of()).stream().anyMatch(what);
    }

    private static TreeSet<String> layerTypes(JsonObject cue) {
        TreeSet<String> types = new TreeSet<>();
        if (cue.has("layers")) {
            cue.getAsJsonArray("layers").forEach(layer -> types.add(text(layer.getAsJsonObject(), "type", "particles")));
        }
        return types;
    }

    private static String layers(JsonObject cue) {
        List<String> parts = new ArrayList<>(layerTypes(cue));
        if (cue.has("aura")) {
            parts.add("aura");
        }
        if (cue.has("sequence")) {
            parts.add("sequence");
        }
        return joined(parts);
    }

    private String codeCue(String constant) {
        String cue = codeCues.get(constant);
        if (cue == null) {
            problems.add("code " + constant + ": no such cue constant, or its cue has no file");
            return "missing " + constant;
        }
        return cue;
    }

    private String named(JsonObject json, String field, String where) {
        return json.has(field) ? code(used(json.get(field).getAsString(), where + " " + field, Role.EVENT)) : NONE;
    }

    private String used(String cue, String where, Role role) {
        use(cue, where, role);
        return cue;
    }

    private void use(String cue, String where, Role role) {
        uses.computeIfAbsent(cue, key -> new TreeSet<>()).add(where);
        roles.computeIfAbsent(cue, key -> EnumSet.noneOf(Role.class)).add(role);
        exists(cue, where);
    }

    /** A cue named in {@code where}: used in {@code role}, or only named there when the role is null. Both need the file. */
    private void refer(String cue, String where, Role role) {
        if (role != null) {
            use(cue, where, role);
        } else {
            unplayed.computeIfAbsent(cue, key -> new TreeSet<>()).add(where);
            exists(cue, where);
        }
    }

    private void exists(String cue, String where) {
        if (!cues.containsKey(cue) && !external(cue)) {
            problems.add(where + ": cue " + cue + " has no file");
        }
    }

    /**
     * Whether an id belongs to a namespace this mod ships no assets for: another mod's, which cannot be
     * checked here. Only this register lets it pass: {@link VfxResourcesTest} refuses such a cue in a shipped
     * {@code vfx} object, beat or aura pulse.
     */
    private boolean external(String id) {
        return id.contains(":") && !Files.isDirectory(resources.resolve("assets").resolve(id.substring(0, id.indexOf(':'))));
    }

    // --- Text ---

    private static String having(Map<String, Moment> moments, BiFunction<String, Set<Role>, Feedback> feedback) {
        List<String> parts = new ArrayList<>();
        moments.forEach((name, moment) -> {
            if (moment.plays() && feedback.apply(moment.cue, EnumSet.of(role(name))).present()) {
                parts.add(name);
            }
        });
        return joined(parts);
    }

    private interface Row {
        List<String> of(String id, JsonObject json);
    }

    private List<List<String>> rows(TreeMap<String, JsonObject> content, Row row) {
        List<List<String>> rows = new ArrayList<>();
        content.forEach((id, json) -> {
            List<String> cells = guarded(id, null, () -> row.of(id, json));
            if (cells != null) {
                rows.add(cells);
            }
        });
        return rows;
    }

    /** Runs {@code body}; a wrong or missing JSON value becomes a problem naming {@code where}, not a crash. */
    private <T> T guarded(String where, T otherwise, Supplier<T> body) {
        try {
            return body.get();
        } catch (RuntimeException malformed) {
            problems.add(where + ": malformed definition");
            return otherwise;
        }
    }

    private static void section(StringBuilder out, String title, String intro, String table) {
        out.append("\n## ").append(title).append("\n\n").append(intro.isEmpty() ? "" : intro + "\n\n").append(table);
    }

    private static String table(List<String> header, List<List<String>> rows) {
        StringBuilder out = new StringBuilder("| " + String.join(" | ", header) + " |\n" + "|---".repeat(header.size()) + "|\n");
        rows.forEach(row -> out.append("| ").append(String.join(" | ", row)).append(" |\n"));
        return out.toString();
    }

    private static String text(JsonObject json, String field, String otherwise) {
        return json.has(field) ? json.get(field).getAsString() : otherwise;
    }

    private static String code(String id) {
        return "`" + (id.startsWith("mitofus:") ? id.substring("mitofus:".length()) : id) + "`";
    }

    private static String codes(Set<String> ids) {
        return ids.stream().map(VfxCoverageRegister::code).collect(Collectors.joining(", "));
    }

    private static String joined(List<String> parts) {
        return parts.isEmpty() ? NONE : String.join(", ", parts);
    }

    private static String listed(Collection<String> ids) {
        return ids.size() + (ids.isEmpty() ? "" : " (" + codes(new TreeSet<>(ids)) + ")");
    }

    private static List<Path> children(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(Files::isDirectory).sorted().toList();
        }
    }

    private static List<Path> jsonFiles(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static String id(Path namespace, Path folder, Path file) {
        return namespace.getFileName() + ":" + slashes(folder.relativize(file)).replaceAll("\\.json$", "");
    }

    private static String slashes(Path path) {
        return path.toString().replace('\\', '/');
    }
}
