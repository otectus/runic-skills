package com.otectus.runicskills.gametest.scguns;

import com.otectus.runicskills.gametest.GunFireScenarios;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.ribs.scguns.common.ShootTracker;
import top.ribs.scguns.common.network.ServerPlayHandler;
import top.ribs.scguns.entity.projectile.ProjectileEntity;
import top.ribs.scguns.item.GunItem;
import top.ribs.scguns.network.message.C2SMessageShoot;

/**
 * Scorched Guns 2's real server shot path, through {@link GunFireScenarios}.
 *
 * <p>Registered by {@code ScorchedGunsGameTests} only when Scorched Guns is loaded, which takes
 * {@code -PscgunsProfile=true}; {@code -PscgunsFile=7232063} runs the same tests against 0.5.5.
 */
@PrefixGameTestTemplate(false)
public final class ScorchedGunFireGameTest {
    private static final GunFireScenarios.GunMod SCORCHED_GUNS = new ScorchedGuns();

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void nativeShotsRespectEachShootersSkillsAndBypasses(GameTestHelper helper) {
        GunFireScenarios.shotsRespectEachShootersSkillsAndBypasses(helper, SCORCHED_GUNS);
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void nativeShotsUseTheUseActionOnly(GameTestHelper helper) {
        GunFireScenarios.shotsUseTheUseActionOnly(helper, SCORCHED_GUNS);
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void refusedShotsTellTheShooterOnceAndAllowedShotsSayNothing(GameTestHelper helper) {
        GunFireScenarios.refusedShotsTellTheShooterOnceAndAllowedShotsSayNothing(helper, SCORCHED_GUNS);
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void allowedShotsHurtTheirTargetAndRefusedShotsSpawnNothing(GameTestHelper helper) {
        GunFireScenarios.allowedShotsHurtTheirTargetAndRefusedShotsSpawnNothing(helper, SCORCHED_GUNS);
    }

    private static final class ScorchedGuns implements GunFireScenarios.GunMod {
        private static final ResourceLocation GUN = ResourceLocation.fromNamespaceAndPath("scguns", "flintlock_pistol");

        @Override
        public String prefix() {
            return "scgun";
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

        /**
         * Whether {@code upstream} is Scorched Guns 0.5.5's own post-shot animation fault, which happens
         * after everything the scenarios measure.
         *
         * <p>In that build the {@code GunFireEvent.Post} <em>constructor</em> resets the gun's GeckoLib
         * animation controller, and {@code AnimatedGunItem.registerControllers} registers that controller
         * only on the client dist. On a dedicated server {@code ServerPlayHandler.handleShoot} therefore
         * ends in a NullPointerException for every completed shot of an animated gun, after the projectile
         * and the ammunition are committed and before the item-used statistic is awarded or any
         * {@code Post} listener runs. The live server's packet dispatch ({@code MessageContext.execute},
         * an {@code enqueueWork} future) swallows it and the shot stands; calling {@code handleShoot}
         * directly surfaces it instead, and it must not be mistaken for a fault in this mod's {@code Pre}
         * handler. The 2024 build the mod compiles against has no animation controllers and never throws.
         */
        @Override
        public boolean isPostShotFault(RuntimeException upstream) {
            if (!(upstream instanceof NullPointerException)) return false;
            StackTraceElement[] frames = upstream.getStackTrace();
            return frames.length > 0
                    && frames[0].getClassName().equals("top.ribs.scguns.event.GunFireEvent$Post")
                    && frames[0].getMethodName().equals("<init>");
        }
    }
}
