package com.otectus.runicskills.client.event;

import com.otectus.runicskills.common.model.Skills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.handler.HandlerSkill;
import com.otectus.runicskills.registry.skill.Skill;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Objects;


/**
 * registry CLIENT events into the forge mod bus.
 */
public class RegistryClientEvents {
    @SubscribeEvent
    public void onTooltipDisplay(ItemTooltipEvent event) {
        if ((Minecraft.getInstance()).player != null && (Minecraft.getInstance()).player.isAlive()) {
            List<Component> tooltips = event.getToolTip();
            ItemStack itemStack = event.getItemStack();

            if (com.otectus.runicskills.common.inventory.StackRepresentationProvider.decision().grantsPackMuleCapacity()
                    && itemStack.getCount() > itemStack.getMaxStackSize()) {
                int capacity = com.otectus.runicskills.common.inventory.PlayerStackPolicy.capacity(event.getEntity(), itemStack);
                tooltips.add(Component.translatable(itemStack.getCount() > capacity ? "tooltip.pack_mule.over_limit" : "tooltip.pack_mule.cargo",
                        itemStack.getCount(), capacity).withStyle(ChatFormatting.GRAY));
            }
            if (com.otectus.runicskills.client.tooltip.StackRequirementTooltip.append(itemStack, tooltips)) return;
            ResourceLocation location = ForgeRegistries.ITEMS.getKey(itemStack.getItem());
            if (location == null) return; // unregistered/modded item: no lock entry possible, don't NPE the tooltip
            List<Skills> list = HandlerSkill.getValue(location.toString());
            if (itemStack.getItem() instanceof net.minecraft.world.item.BlockItem blockItem) {
                ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(blockItem.getBlock());
                if (blockId != null && (list == null || list.isEmpty() || HandlerSkill.hasTypedBlockRule(blockId))) {
                    list = HandlerSkill.resolveBlockDisplayRequirements(blockId);
                }
            }
            if (list != null && !list.isEmpty() && HandlerCommonConfig.HANDLER.instance().enableItemLocks) {
                // Capability may not be synced yet when a tooltip renders pre-join; treat
                // as "requirement not met" and colour red rather than NPE the tooltip.
                SkillCapability localCap = SkillCapability.getLocal();
                tooltips.add(Component.empty());
                tooltips.add(Component.translatable("tooltip.skill.item_requirement").withStyle(ChatFormatting.DARK_PURPLE));
                String source = null;
                for (Skills skills : list) {
                    Skill skill = skills.getSkill();
                    if (skill != null) {
                        if (source == null) source = skills.getSource();
                        int level = localCap == null ? 0 : localCap.getSkillLevel(skill);
                        ChatFormatting colour = (level >= skills.getSkillLvl()) ? ChatFormatting.GREEN : ChatFormatting.RED;
                        tooltips.add(Component.translatable("tooltip.skill.item_requirements", Component.translatable(skill.getKey()), Component.literal(String.valueOf(skills.getSkillLvl())).withStyle(colour)));
                    }
                }
                // Lock-source attribution: tells players whether this lock is manual config or which
                // integration generated it (distinct from the Apotheosis affix-gate tooltip line).
                // Friendly names are provided for known sources; unknown provider ids fall back to the
                // raw id so newly-added integrations still attribute correctly without a lang update.
                if (source != null) {
                    Component sourceName = Component.translatableWithFallback("tooltip.skill.lock_source." + source, source);
                    tooltips.add(Component.translatable("tooltip.skill.item_lock_source", sourceName).withStyle(ChatFormatting.DARK_GRAY));
                }
            }
        }
    }
}


