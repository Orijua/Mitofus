package com.orijua.mitofus.core.client;

import com.orijua.mitofus.feature.bestiary.client.BestiaryTab;
import com.orijua.mitofus.feature.economy.client.ShopTab;
import com.orijua.mitofus.feature.economy.client.TradeTab;
import com.orijua.mitofus.feature.fishing.client.CatchLogTab;
import com.orijua.mitofus.feature.form.client.FormsTab;
import com.orijua.mitofus.feature.npc.client.WorkshopTab;
import com.orijua.mitofus.feature.progression.client.ProfileTab;
import com.orijua.mitofus.feature.progression.client.StatusTab;
import com.orijua.mitofus.feature.quest.client.QuestsTab;
import com.orijua.mitofus.feature.skill.client.SkillsTab;
import com.orijua.mitofus.feature.talent.client.TalentsTab;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.function.Supplier;

/** The views of the character journal, in order, group by group. To add a view, add it to its group here: the rest is counted. */
public final class MitofusTabs {
    /** A group: {@code name} gives its icon ({@code journal/<name>}) and its title ({@code journal.mitofus.<name>}). */
    public record Group(String name, List<Supplier<MitofusTab>> views) {
    }

    static final List<Group> GROUPS = List.of(
            new Group("character", List.of(StatusTab::new, ProfileTab::new, BestiaryTab::new, CatchLogTab::new)),
            new Group("power", List.of(SkillsTab::new, TalentsTab::new, FormsTab::new)),
            new Group("quests", List.of(QuestsTab::new)),
            new Group("economy", List.of(TradeTab::new, ShopTab::new, WorkshopTab::new)));

    private MitofusTabs() {
    }

    public static MitofusScreen createScreen() {
        return new MitofusScreen(GROUPS);
    }

    public static void openQuests() {
        Minecraft.getInstance().setScreen(createScreen().showing(QuestsTab.class));
    }

    public static void openBestiary() {
        Minecraft.getInstance().setScreen(createScreen().showing(BestiaryTab.class));
    }

    public static void openWorkshop() {
        Minecraft.getInstance().setScreen(createScreen().showing(WorkshopTab.class));
    }
}
