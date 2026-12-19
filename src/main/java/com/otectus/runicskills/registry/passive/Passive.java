package com.otectus.runicskills.registry.passive;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerResources;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.RegistryPassives;
import com.otectus.runicskills.registry.skill.Skill;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Objects;
import java.util.function.Supplier;

public class Passive {
    // Identity and presentation: fixed by the mod.
    public final ResourceLocation key;
    private final Supplier<Skill> skillSupplier;
    public final ResourceLocation texture;
    public final String attributeUuid;

    // Tunables from the config file. See Perk for the full rationale: these were captured once
    // when the registry was filled, so a reload changed what handlers read live while leaving the
    // registered per-level values and requirement arrays frozen (RS10-005). Refreshed in place by
    // {@link com.otectus.runicskills.registry.RegistryPassives#refreshFromConfig()}.
    public volatile Object attributeValue;
    public volatile int[] levelsRequired;
    // The provider is configuration-derived too: Apothic delegation may change on reload.
    public volatile Holder<Attribute> attribute;

    public Passive(ResourceLocation passiveKey, Supplier<Skill> skillSupplier, ResourceLocation passiveTexture, Holder<Attribute> attribute, String attributeUuid, Object attributeValue, int... levelsRequired) {
        this.key = passiveKey;
        this.skillSupplier = skillSupplier;
        this.texture = passiveTexture;
        this.attribute = attribute;
        this.attributeUuid = attributeUuid;
        this.attributeValue = attributeValue;
        this.levelsRequired = levelsRequired;
    }

    /**
     * Takes on {@code rebuilt}'s configuration-derived values, keeping this registered instance's
     * identity. Fed by re-running this passive's own registration lambda, so the config-field
     * mapping stays at the registration site.
     */
    public void adoptTunables(Passive rebuilt) {
        if (rebuilt == null || rebuilt == this) return;
        this.attributeValue = rebuilt.attributeValue;
        this.levelsRequired = rebuilt.levelsRequired;
        this.attribute = rebuilt.attribute;
    }

    public Skill getSkill() {
        return skillSupplier.get();
    }

    // KubeJS support
    public static Passive add(String passiveName, String skillName, String texture, Holder<Attribute> attribute, String attributeUUID, Object attributeValue, int... levelsRequired){
        Skill skill = RegistrySkills.getSkill(skillName);
        if (skill == null){
            throw new IllegalArgumentException("Skill name doesn't exist: " + skillName);
        }

        final Skill resolvedSkill = skill;
        ResourceLocation key = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, passiveName);
        return new Passive(key, () -> resolvedSkill, HandlerResources.parseTexture(texture), attribute, attributeUUID, attributeValue, levelsRequired);
    }

    public Passive get() {
        return this;
    }

    public String getMod() {
        return this.key.getNamespace();
    }

    public String getName() {
        return this.key.getPath();
    }

    public String getKey() {
        return "passive." + this.key.toLanguageKey();
    }

    public String getDescription() {
        return getKey() + ".description";
    }

    public double getValue() {
        double newValue = 0.0D;
        if (this.attributeValue != null) {
            Object object = this.attributeValue;
            if (object instanceof ModConfigSpec.DoubleValue) {
                ModConfigSpec.DoubleValue value = (ModConfigSpec.DoubleValue) object;
                newValue = value.get();
            }
            if (object instanceof ModConfigSpec.IntValue) {
                ModConfigSpec.IntValue value = (ModConfigSpec.IntValue) object;
                newValue = value.get();
            }
            if (object instanceof Number) {
                Number value = (Number) object;
                newValue = value.doubleValue();
            }

        }
        return newValue;
    }

    public int getNextLevelUp() {
        int[] requirement = new int[this.levelsRequired.length + 2];
        requirement[0] = 0;
        System.arraycopy(this.levelsRequired, 0, requirement, 1, this.levelsRequired.length);
        int index = Math.min(getLevel() + 1, requirement.length - 1); // C7: Bounds check
        return requirement[index];
    }

    public int getLevel() {
        SkillCapability cap = SkillCapability.getLocal();
        return cap != null ? cap.getPassiveLevel(this) : 0;
    }

    public int getLevel(Player player) {
        SkillCapability cap = SkillCapability.get(player);
        return cap != null ? cap.getPassiveLevel(this) : 0;
    }

    /** Allocations survive a lowered skill or changed pack gate; only qualified ranks grant stats. */
    public int getEffectiveLevel(Player player) {
        return getEffectiveLevel(SkillCapability.get(player));
    }

    public int getEffectiveLevel() {
        return getEffectiveLevel(SkillCapability.getLocal());
    }

    private int getEffectiveLevel(SkillCapability cap) {
        if (cap == null || levelsRequired == null || RegistryPassives.isDisabled(this)) return 0;
        int allocated = Math.min(cap.getPassiveLevel(this), levelsRequired.length);
        int skillLevel = cap.getSkillLevel(getSkill());
        int effective = 0;
        while (effective < allocated && skillLevel >= levelsRequired[effective]) effective++;
        return effective;
    }

    public int getMaxLevel() {
        return this.levelsRequired.length;
    }

    public ResourceLocation getTexture() {
        return Objects.requireNonNullElse(this.texture, HandlerResources.NULL_PERK);
    }
}


