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

/**
 * The views of the character journal, in order: Character (Status, Profile, Bestiary, Catch log), Power (Skills, Talents, Forms), Quests
 * and Economy (Trade, Shop, Workshop). The group sizes are in {@link JournalLayout}; keep both in step.
 */
public final class MitofusTabs {
    private static final List<Supplier<MitofusTab>> TABS = List.of(
            StatusTab::new,
            ProfileTab::new,
            BestiaryTab::new,
            CatchLogTab::new,
            SkillsTab::new,
            TalentsTab::new,
            FormsTab::new,
            QuestsTab::new,
            TradeTab::new,
            ShopTab::new,
            WorkshopTab::new);

    private MitofusTabs() {
    }

    public static MitofusScreen createScreen() {
        return new MitofusScreen(TABS);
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
