package com.otectus.runicskills.client.gui;

import com.otectus.runicskills.client.core.Utils;
import com.otectus.runicskills.client.screen.RunicSkillsScreen;
import dev.xkmc.l2tabs.tabs.core.TabBase;
import dev.xkmc.l2tabs.tabs.core.TabManager;
import dev.xkmc.l2tabs.tabs.core.TabToken;
import dev.xkmc.l2tabs.tabs.inventory.InvTabData;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * The Skills tab in L2Tabs' inventory strip (L2Tabs 3: a tab belongs to a group, here the inventory
 * group {@link InvTabData}, and its icon is the {@code l2tabs:icon} data map entry
 * {@code runicskills:skills -> runicskills:leveling_book}).
 */
public class TabRunicSkills extends TabBase<InvTabData, TabRunicSkills> {

    public TabRunicSkills(int index, TabToken<InvTabData, TabRunicSkills> token, TabManager<InvTabData> manager,
                          Component title) {
        super(index, token, manager, title);
    }

    @Override
    public void onTabClicked() {
        Utils.playSound();
        Minecraft.getInstance().setScreen(new RunicSkillsScreen());
    }
}
