package com.otectus.runicskills.gametest.cgm;

import com.mrcrayfish.guns.common.ShootTracker;
import com.mrcrayfish.guns.common.network.ServerPlayHandler;
import com.mrcrayfish.guns.entity.ProjectileEntity;
import com.mrcrayfish.guns.item.GunItem;
import com.mrcrayfish.guns.network.message.C2SMessageShoot;
import com.otectus.runicskills.gametest.GunFireScenarios;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * MrCrayfish's Gun Mod's real server shot path, through {@link GunFireScenarios}.
 *
 * <p>Registered by {@code CrayfishGunGameTests} only when the Gun Mod is loaded, which takes
 * {@code -PcgmProfile=true}. The method names carry a {@code gunMod} prefix so a run with both gun
 * mods present reports the two sets apart.
 */
@PrefixGameTestTemplate(false)
public final class CrayfishGunFireGameTest {
    private static final GunFireScenarios.GunMod GUN_MOD = new CrayfishGunMod();

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void gunModShotsRespectEachShootersSkillsAndBypasses(GameTestHelper helper) {
        GunFireScenarios.shotsRespectEachShootersSkillsAndBypasses(helper, GUN_MOD);
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void gunModShotsUseTheUseActionOnly(GameTestHelper helper) {
        GunFireScenarios.shotsUseTheUseActionOnly(helper, GUN_MOD);
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void gunModRefusedShotsTellTheShooterOnceAndAllowedShotsSayNothing(GameTestHelper helper) {
        GunFireScenarios.refusedShotsTellTheShooterOnceAndAllowedShotsSayNothing(helper, GUN_MOD);
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void gunModAllowedShotsHurtTheirTargetAndRefusedShotsSpawnNothing(GameTestHelper helper) {
        GunFireScenarios.allowedShotsHurtTheirTargetAndRefusedShotsSpawnNothing(helper, GUN_MOD);
    }

    private static final class CrayfishGunMod implements GunFireScenarios.GunMod {
        private static final ResourceLocation GUN = ResourceLocation.fromNamespaceAndPath("cgm", "pistol");

        @Override
        public String prefix() {
            return "cgm";
        }

        @Override
        public ResourceLocation gun() {
            return GUN;
        }

        @Override
        public boolean hasGunData(ItemStack weapon) {
            return weapon.getItem() instanceof GunItem gun && gun.getModifiedGun(weapon) != null;
        }

        @Override
        public int ammo(ItemStack weapon) {
            Integer rounds = weapon.get(com.mrcrayfish.guns.init.ModDataComponents.AMMO_COUNT.get());
            return rounds == null ? 0 : rounds;
        }

        @Override
        public void setAmmo(ItemStack weapon, int rounds) {
            weapon.set(com.mrcrayfish.guns.init.ModDataComponents.AMMO_COUNT.get(), rounds);
        }

        @Override
        public void shoot(ServerPlayer player) {
            ServerPlayHandler.handleShoot(new C2SMessageShoot(0, -90), player);
        }

        @Override
        public boolean hasCooldown(ServerPlayer player, ItemStack weapon) {
            return ShootTracker.getShootTracker(player).hasCooldown((GunItem) weapon.getItem());
        }

        @Override
        public boolean isProjectile(Entity entity) {
            return entity instanceof ProjectileEntity;
        }
    }
}
