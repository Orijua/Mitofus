package com.orijua.mitofus.feature.dialogue;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.DataResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Optional;

/**
 * What an NPC says when its window opens (#430), from data/&lt;namespace&gt;/mitofus/dialogue/&lt;id&gt;.json: a translation
 * key for its {@code greeting} and {@code variants} for the player's situation, the first that applies winning. Only the
 * order and the keys live here; the wording is in the lang files, and every action stays in its own service. An NPC with
 * no file shows its window without a line. The {@code quest_*} situations name the {@code quest} they look at; the others take none.
 */
public record DialogueDefinition(EntityType<?> npc, String greeting, List<Variant> variants) {
    /** The situations a variant can answer to: a closed list, so the data cannot ask for anything else. */
    public enum When implements StringRepresentable {
        /** Covadonga's commission board stands: new commissions are taken there. */
        BOARD_STANDING("board_standing"),
        /** The player has an active quest from this NPC whose goal is met, ready to claim. */
        QUEST_READY("quest_ready"),
        /** The player has this variant's {@code quest} active. */
        QUEST_ACTIVE("quest_active"),
        /** The player has completed this variant's {@code quest}. */
        QUEST_COMPLETED("quest_completed"),
        /** The storekeeper's window offers a purchase (the storage or one more row) the player cannot pay for. */
        STORAGE_UNAFFORDABLE("storage_unaffordable"),
        /** The coachman has no road to offer from here. */
        COACH_NO_DESTINATION("coach_no_destination"),
        /** The coachman has roads to offer, but the player can pay none of their fares. */
        COACH_UNAFFORDABLE("coach_unaffordable"),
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

        /** Whether this situation looks at one quest, which the variant must then name. */
        public boolean needsQuest() {
            return this == QUEST_ACTIVE || this == QUEST_COMPLETED;
        }
    }

    public record Variant(When when, Optional<ResourceLocation> quest, String text) {
        public Variant(When when, String text) {
            this(when, Optional.empty(), text);
        }

        public static final Codec<Variant> CODEC = RecordCodecBuilder.<Variant>create(instance -> instance.group(
                When.CODEC.fieldOf("when").forGetter(Variant::when),
                ResourceLocation.CODEC.optionalFieldOf("quest").forGetter(Variant::quest),
                Codec.STRING.fieldOf("text").forGetter(Variant::text)
        ).apply(instance, Variant::new)).validate(Variant::validate);

        private static DataResult<Variant> validate(Variant variant) {
            if (variant.when.needsQuest() != variant.quest.isPresent()) {
                return DataResult.error(() -> "dialogue variant '" + variant.when.getSerializedName()
                        + (variant.when.needsQuest() ? "' needs a quest" : "' takes no quest"));
            }
            return DataResult.success(variant);
        }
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
