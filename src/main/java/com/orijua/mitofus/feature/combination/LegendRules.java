package com.orijua.mitofus.feature.combination;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Checks on the talents and legendaries written in the combinations and the quests that give them. No Minecraft state here. */
public final class LegendRules {
    private LegendRules() {
    }

    /** What validation needs of one combination: how many branches, its talent ids and the talent its legendary gives. */
    public record Facts(int branches, List<String> talents, Optional<String> legendaryTalent) {
    }

    /** A quest's {@code talent_reward} or a Golden Orb in a reward: {@code talent} is empty for an orb. */
    public record Reward(String from, ResourceLocation combination, Optional<String> talent) {
    }

    /**
     * Talents and a legendary only on full trios, talent ids written once, the legendary's talent one of them, and every reward
     * naming a combination and talent that exist (an orb, a combination with a legendary).
     */
    public static List<String> validate(Map<ResourceLocation, Facts> combinations, List<Reward> rewards) {
        List<String> problems = new ArrayList<>();
        combinations.forEach((id, facts) -> {
            String from = "combination " + id;
            boolean extras = !facts.talents().isEmpty() || facts.legendaryTalent().isPresent();
            if (extras && facts.branches() != CombinationRules.MAX_BRANCHES) {
                problems.add(from + ": only a final class (three branches) can have talents or a legendary");
            }
            Set<String> seen = new HashSet<>();
            facts.talents().forEach(talent -> {
                if (!seen.add(talent)) {
                    problems.add(from + ": talent " + talent + " is written twice");
                }
            });
            facts.legendaryTalent().filter(talent -> !seen.contains(talent))
                    .ifPresent(talent -> problems.add(from + ": its legendary gives talent " + talent + " that it does not have"));
        });
        for (Reward reward : rewards) {
            Facts facts = combinations.get(reward.combination());
            if (facts == null) {
                problems.add(reward.from() + ": combination " + reward.combination() + " does not exist");
            } else if (reward.talent().isEmpty() && facts.legendaryTalent().isEmpty()) {
                problems.add(reward.from() + ": combination " + reward.combination() + " has no legendary");
            } else if (reward.talent().isPresent() && !facts.talents().contains(reward.talent().get())) {
                problems.add(reward.from() + ": combination " + reward.combination() + " has no talent " + reward.talent().get());
            }
        }
        problems.sort(null);
        return problems;
    }
}
