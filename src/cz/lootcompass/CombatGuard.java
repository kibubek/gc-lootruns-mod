package cz.lootcompass;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;

/** Client-side safety signals for automatic reports only. All state changes run on the client thread. */
public final class CombatGuard {
    private static final int QUIET_TICKS = 8 * 20;
    private static final int COMBAT_TIMEOUT = 20 * 20;
    private static CombatGuard active;
    private LocalPlayer player;
    private ClientPacketListener connection;
    private int combatTicks, quietTicks;
    private float health, absorption;

    void register() {
        active = this;
        AttackEntityCallback.EVENT.register((who, world, _, target, _) -> {
            if (world.isClientSide() && target instanceof LivingEntity) {
                var mc = Minecraft.getInstance();
                if (who == mc.player) {
                    syncPlayer(mc);
                    quietTicks = QUIET_TICKS;
                }
            }
            return InteractionResult.PASS;
        });
    }

    // Vanilla's two empty handlers can run on a network thread, even when the world is changing.
    public static void onCombatPacket(ClientPacketListener source, boolean entered) {
        var mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (active == null || mc.getConnection() != source || mc.player == null) return;
            active.syncPlayer(mc);
            active.combatTicks = entered ? COMBAT_TIMEOUT : 0;
            active.quietTicks = QUIET_TICKS;
        });
    }

    private void syncPlayer(Minecraft mc) {
        if (player == mc.player && connection == mc.getConnection()) return;
        player = mc.player;
        connection = mc.getConnection();
        combatTicks = quietTicks = 0;
        if (player != null) {
            health = player.getHealth();
            absorption = player.getAbsorptionAmount();
        }
    }

    void tick(Minecraft mc) {
        syncPlayer(mc);
        if (player == null) return;
        if (combatTicks > 0) combatTicks--;
        if (quietTicks > 0) quietTicks--;
        if (player.wasHurtRecently() || player.getHealth() < health || player.getAbsorptionAmount() < absorption)
            quietTicks = QUIET_TICKS;
        health = player.getHealth();
        absorption = player.getAbsorptionAmount();
    }

    boolean unsafe(Minecraft mc) {
        syncPlayer(mc);
        if (player == null || mc.level == null || !player.isAlive()) return true;
        if (nearbyThreat(player)) quietTicks = QUIET_TICKS;
        return combatTicks > 0 || quietTicks > 0 || player.isUsingItem();
    }

    // A mob's server-side target is not reliably synchronized. Also check aggression and sight.
    private static boolean nearbyThreat(LocalPlayer player) {
        var body = player.getBoundingBox();
        var area = body.inflate(20);
        for (var mob : player.level().getEntitiesOfClass(Mob.class, area)) {
            double distance = player.distanceToSqr(mob);
            if (!mob.isAlive() || distance > 20 * 20) continue;
            if (mob.getTarget() == player || mob.isAggressive()) return true;
            if (distance <= 10 * 10 && mob instanceof Enemy && player.hasLineOfSight(mob)) return true;
        }
        var danger = body.inflate(1);
        for (var projectile : player.level().getEntitiesOfClass(Projectile.class, area)) {
            var velocity = projectile.getDeltaMovement();
            if (velocity.lengthSqr() <= .01 || projectile.getOwner() == player) continue;
            var from = projectile.position();
            if (danger.contains(from) || danger.clip(from, from.add(velocity.scale(10))).isPresent()) return true;
        }
        return false;
    }
}
