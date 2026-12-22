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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Writes the cue coverage register of the shipped content to {@code build/reports/vfx-coverage.md} and checks the register
 * itself on small fixtures. The file is never compared with a stored copy, so adding a cue never breaks this test.
 */
class VfxCoverageTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path CODE = Path.of("src/main/java");
    private static final Path REPORT = Path.of("build/reports/vfx-coverage.md");

    @TempDir
    Path root;

    @Test
    void writesTheRegisterOfTheShippedContent() throws IOException {
        String commit = sourceCommit();
        VfxCoverageRegister.Result result = VfxCoverageRegister.generate(RESOURCES, CODE, commit);
        Files.createDirectories(REPORT.getParent());
        Files.writeString(REPORT, result.markdown());

        assertEquals(List.of(), result.problems(), "shipped content the register cannot read or resolve");
        assertEquals(result, VfxCoverageRegister.generate(RESOURCES, CODE, commit), "the same sources give the same register");
        for (String kind : List.of("skill", "element_type", "form", "signature", "status", "passive", "dialogue")) {
            try (Stream<Path> files = Files.list(RESOURCES.resolve("data/mitofus/mitofus/" + kind))) {
                for (Path file : files.toList()) {
                    String id = file.getFileName().toString().replace(".json", "");
                    assertTrue(result.markdown().contains("\n| `" + id + "` |"), kind + " " + id + " has a row");
                }
            }
        }
    }

    /** The cue constants the fallbacks come from, and one cue for each of them. */
    @BeforeEach
    void fixtureDefaults() throws IOException {
        write("code/VfxEvents.java", """
                ResourceLocation DEFAULT_AREA_DAMAGE = Mitofus.id("area");
                ResourceLocation DEFAULT_PROJECTILE = Mitofus.id("shot");
                ResourceLocation DEFAULT_SELF_BUFF = Mitofus.id("buff");
                ResourceLocation DEFAULT_KILL = Mitofus.id("finisher");
                ResourceLocation UNRELATED = Mitofus.id("some_screen");
                """);
        for (String cue : List.of("area", "shot", "buff")) {
            cue(cue, "{\"sound\": [{\"event\": \"minecraft:entity.arrow.shoot\"}]}");
        }
        cue("finisher", "{\"layers\": [{\"type\": \"screen\", \"texture\": \"mitofus:frame\"}]}");
    }

    @Test
    void tellsAnExplicitCueFromAFallbackAndFromNone() throws IOException {
        cue("slash", "{\"layers\": [{\"particle\": {\"type\": \"minecraft:crit\"}}], \"pose\": \"mitofus:slash\"}");
        skill("a_named", "{\"type\": \"area_damage\", \"vfx\": {\"cast\": \"mitofus:slash\", \"hit\": \"mitofus:slash\"}}");
        skill("b_plain", "{\"type\": \"arrow_shot\"}");
        skill("c_leap", "{\"type\": \"leap\"}");
        skill("d_buff", "{\"type\": \"self_buff\", \"vfx\": {\"kill\": \"mitofus:slash\"}}");

        String register = clean();
        assertRow(register, "| `a_named` | `area_damage` | `slash` | n/a | `slash` | `finisher` (fallback) | cast, hit | — | kill | — |");
        assertRow(register, "| `b_plain` | `arrow_shot` | `shot` (fallback) | — | — | `finisher` (fallback) | — | cast | kill | — |");
        assertRow(register, "| `c_leap` | `leap` | n/a | n/a | n/a | n/a | — | — | — | this type sends no cue |");
        assertRow(register, "| `d_buff` | `self_buff` | `buff` (fallback) | n/a | n/a | `slash` (never sent) | — | cast | — | — |");
        // Quiet or unposed content is listed for review, not refused.
        assertRow(register, "- Skill casts with no sound: 1 (`a_named`)");
        assertRow(register, "- Damaging skills that name no hit cue: 1 (`b_plain`)");
        assertRow(register, "- Skill hit cues with no sound: 1 (`slash`)");
        assertFalse(register.contains("some_screen"), "an id that is no cue is not listed");
    }

    @Test
    void aSequenceOrAuraInheritsTheFeedbackOfTheCuesItPlays() throws IOException {
        cue("parent", "{\"sequence\": {\"beats\": [{\"cue\": \"mitofus:middle\"}]}}");
        cue("middle", "{\"aura\": {\"pulse\": \"mitofus:shot\"}, \"layers\": []}");
        cue("loop", "{\"sequence\": {\"beats\": [{\"cue\": \"mitofus:loop\"}]}}");
        skill("chained", "{\"type\": \"self_buff\", \"vfx\": {\"cast\": \"mitofus:parent\"}}");

        String register = clean();
        assertRow(register, "| `chained` | `self_buff` | `parent` | n/a | n/a | n/a | — | cast | — | — |");
        assertRow(register, "- Skill casts with no sound: 0");
        assertRow(register, "| `parent` | sequence | `minecraft:entity.arrow.shoot` (inherited from `shot`) | — | — | skill mitofus:chained effects[0] cast |");
        assertRow(register, "| `loop` | sequence | — | — | — | cue mitofus:loop |");
    }

    @Test
    void sharedCuesNameEveryUserAndUnusedOnesAreListed() throws IOException {
        cue("spare", "{\"sound\": [{\"event\": \"minecraft:block.bell.use\"}]}");
        skill("one", "{\"type\": \"self_buff\", \"vfx\": {\"cast\": \"mitofus:shot\"}}");
        write("resources/data/othermod/mitofus/skill/one.json",
                "{\"effects\": [{\"type\": \"self_buff\", \"vfx\": {\"cast\": \"mitofus:shot\"}}]}");

        String register = clean();
        assertRow(register, "| `shot` | — | `minecraft:entity.arrow.shoot` | — | — | code VfxEvents.DEFAULT_PROJECTILE; "
                + "skill mitofus:one effects[0] cast; skill othermod:one effects[0] cast |");
        assertRow(register, "- Cue files no reference was found for: 1 (`spare`)");
    }

    @Test
    void formsInheritTheirElementAndSignaturesNameTheirOwnCues() throws IOException {
        write("resources/data/mitofus/mitofus/element_type/fire.json",
                "{\"vfx\": {\"equip\": \"mitofus:buff\", \"aura_steps\": [{\"level\": 30, \"cue\": \"mitofus:area\"}]}}");
        write("resources/data/mitofus/mitofus/form/ember.json", "{\"type\": \"mitofus:fire\"}");
        write("resources/data/mitofus/mitofus/signature/staff.json", "{\"spell_status\": {\"hit_cue\": \"mitofus:shot\"}}");
        write("resources/data/mitofus/mitofus/signature/mace.json", "{\"options\": []}");

        String register = clean();
        assertRow(register, "| `fire` | `buff` | — | 30: `area` | — | — |");
        assertRow(register, "| `ember` | `fire` | inherited from the element |");
        assertRow(register, "| `staff` | — | `shot` | `spell_status` |");
        assertRow(register, "| `mace` | — | — | `options` |");
    }

    @Test
    void aCueNamedByAnyOtherDataIsUsedAndMustExist() throws IOException {
        cue("ring", "{\"sound\": [{\"event\": \"minecraft:block.bell.use\"}]}");
        write("resources/data/mitofus/mitofus/item_option/stun.json", "{\"effect\": {\"vfx\": {\"hit\": \"mitofus:ring\"}}}");
        assertRow(clean(), "| `ring` | — | `minecraft:block.bell.use` | — | — | data mitofus/mitofus/item_option/stun.json hit |");

        write("resources/data/mitofus/mitofus/item_option/lost.json", "{\"effect\": {\"vfx\": {\"hit\": \"mitofus:gone\"}}}");
        assertEquals(List.of("data mitofus/mitofus/item_option/lost.json hit: cue mitofus:gone has no file"), generate().problems());
    }

    @Test
    void anotherModsCueIsReportedButNotRefused() throws IOException {
        skill("guest", "{\"type\": \"self_buff\", \"vfx\": {\"cast\": \"othermod:glow\"}}");
        assertRow(clean(), "| `guest` | `self_buff` | `othermod:glow` | n/a | n/a | n/a | — | — | — | — |");
    }

    @Test
    void missingReferencesAndMalformedFilesAreProblems() throws IOException {
        cue("chain", "{\"sequence\": {\"beats\": [{\"cue\": \"mitofus:gone_beat\"}]}}");
        cue("bad_sequence", "{\"sequence\": {}}");
        skill("bad_cast", "{\"type\": \"self_buff\", \"vfx\": {\"cast\": \"mitofus:gone_cast\"}}");
        skill("bad_type", "{\"type\": \"dance\"}");
        write("resources/data/mitofus/mitofus/skill/broken.json", "{\"effects\": ");
        write("resources/data/mitofus/mitofus/skill/no_effects.json", "{}");
        write("resources/data/mitofus/mitofus/form/lost.json", "{\"type\": \"mitofus:nothing\"}");
        write("resources/data/mitofus/mitofus/signature/staff.json", "{\"spell_status\": {\"cast_cue\": \"mitofus:gone_bloom\"}}");
        write("code/Boss.java", "ResourceLocation ROAR_CUE = Mitofus.id(\"gone_roar\");");

        assertEquals(List.of(
                "code Boss.ROAR_CUE: cue mitofus:gone_roar has no file",
                "cue mitofus:bad_sequence: malformed definition",
                "cue mitofus:chain: cue mitofus:gone_beat has no file",
                "data/mitofus/mitofus/skill/broken.json: not a readable JSON object",
                "form mitofus:lost: element mitofus:nothing has no file",
                "signature mitofus:staff cast_cue: cue mitofus:gone_bloom has no file",
                "skill mitofus:bad_cast effects[0] cast: cue mitofus:gone_cast has no file",
                "skill mitofus:bad_type effects[0]: unknown effect type dance",
                "skill mitofus:no_effects: malformed definition"), generate().problems());
    }

    @Test
    void aFallbackWhoseConstantIsGoneIsAProblem() throws IOException {
        write("code/VfxEvents.java", "");
        skill("plain", "{\"type\": \"self_buff\"}");
        assertTrue(generate().problems().contains("code VfxEvents.DEFAULT_SELF_BUFF: no such cue constant, or its cue has no file"));
    }

    private VfxCoverageRegister.Result generate() throws IOException {
        return VfxCoverageRegister.generate(root.resolve("resources"), root.resolve("code"), "fixture");
    }

    private String clean() throws IOException {
        VfxCoverageRegister.Result result = generate();
        assertEquals(List.of(), result.problems());
        return result.markdown();
    }

    private static void assertRow(String register, String row) {
        assertTrue(register.lines().anyMatch(row::equals), () -> "no line " + row + "\nin\n" + register);
    }

    private void cue(String id, String json) throws IOException {
        write("resources/assets/mitofus/vfx/" + id + ".json", json);
    }

    private void skill(String id, String effect) throws IOException {
        write("resources/data/mitofus/mitofus/skill/" + id + ".json", "{\"effects\": [" + effect + "]}");
    }

    private void write(String path, String text) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    /** The commit the register describes, or "unknown" where there is no git; uncommitted main sources are said so. */
    private static String sourceCommit() {
        String commit = git("rev-parse", "HEAD");
        String changes = git("status", "--porcelain", "--", "src/main");
        return commit.isEmpty() ? "unknown" : changes.isEmpty() ? commit : commit + " with uncommitted changes in src/main";
    }

    private static String git(String... arguments) {
        try {
            Process process = new ProcessBuilder(Stream.concat(Stream.of("git"), Stream.of(arguments)).toList())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            return process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0 ? output : "";
        } catch (IOException noGit) {
            return "";
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            return "";
        }
    }
}
