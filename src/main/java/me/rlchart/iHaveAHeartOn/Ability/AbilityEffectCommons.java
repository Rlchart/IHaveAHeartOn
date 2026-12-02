package me.rlchart.iHaveAHeartOn.Ability;

import com.destroystokyo.paper.ParticleBuilder;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

public class AbilityEffectCommons {
    public static void particleRing(Player player, Location loc, Particle particle, Float radius, int points, boolean forOriginOnly) {
        World world = player.getWorld();
        if (world == null) return;

        double angleStep = (2 * Math.PI) / points;

        for (int i = 0; i < points; i++) {
            double angle = i * angleStep;
            double x = loc.getX() + radius * Math.cos(angle);
            double z = loc.getZ() + radius * Math.sin(angle);

            if (forOriginOnly) {
                player.spawnParticle(particle, x, loc.getY(), z, 1, 0, 0, 0, 0);
                return;
            }

            world.spawnParticle(particle, x, loc.getY(), z, 1, 0, 0, 0, 0);
        }
    }

    public static void particleLine(Player player, Location pos1, Location pos2, Particle particle, float spacing, boolean hasRandomOffset) {
        double distance = pos1.distance(pos2);
        int points = (int) Math.round(distance / spacing);

        double distX = (pos2.getX() - pos1.getX()) / points;
        double distY = (pos2.getY() - pos1.getY()) / points;
        double distZ = (pos2.getZ() - pos1.getZ()) / points;

        double randomX = Math.random();
        double randomY = Math.random();
        double randomZ = Math.random();

        for (int i = 1; i <= points; i++) {
            if (hasRandomOffset) {
                player.spawnParticle(particle,distX * i + Math.sin(i+randomX),distY * i + Math.sin(i+randomY),distZ * i + Math.sin(i+randomZ),1,0,0,0, 0);
                return;
            }
            player.spawnParticle(particle,distX * i,distY * i,distZ * i,1,0,0,0, 0);
        }
    }
}
