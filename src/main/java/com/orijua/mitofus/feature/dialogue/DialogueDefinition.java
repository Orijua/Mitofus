package com.orijua.mitofus.feature.dialogue;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;

import java.util.List;

/**
 * What an NPC says when its window opens (#430), from data/&lt;namespace&gt;/mitofus/dialogue/&lt;id&gt;.json: a translation
 * key for its {@code greeting} and {@code variants} for the player's situation, the first that applies winning. Only the
 * order and the keys live here; the wording is in the lang files, and every action stays in its own service. An NPC with
 * no file shows its window without a line.
 */
public record DialogueDefinition(EntityType<?> npc, String greeting, List<Variant> variants) {
    /** The situations a variant can answer to: a closed list, so the data cannot ask for anything else. */
    public enum When implements StringRepresentable {
        /** Covadonga's commission board stands: new commissions are taken there. */
        BOARD_STANDING("board_standing"),
        /** The player has an active quest from this NPC whose goal is met, ready to claim. */
        QUEST_READY("quest_ready"),
        /** The player completed this NPC's trial for a job and may accept the invitation to learn it (see JobInvitations). */
        JOB_INVITATION("job_invitation");

        public static final Codec<When> CODEC = StringRepresentable.fromEnum(When::values);

        private final String name;

        When(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Variant(When when, String text) {
        public static final Codec<Variant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                When.CODEC.fieldOf("when").forGetter(Variant::when),
                Codec.STRING.fieldOf("text").forGetter(Variant::text)
        ).apply(instance, Variant::new));
    }

    public static final Codec<DialogueDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("npc").forGetter(DialogueDefinition::npc),
            Codec.STRING.fieldOf("greeting").forGetter(DialogueDefinition::greeting),
            Variant.CODEC.listOf().optionalFieldOf("variants", List.of()).forGetter(DialogueDefinition::variants)
    ).apply(instance, DialogueDefinition::new));

    /** Every translation key this entry names. */
    public List<String> keys() {
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(greeting), variants.stream().map(Variant::text)).toList();
    }
}
