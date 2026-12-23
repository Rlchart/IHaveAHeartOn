package me.rlchart.iHaveAHeartOn.Ability;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public class AbilityEffectCommons {

    private static final double DEFAULT_GROUND_SNAP_DROP = 2.0;

    public static Location snapToGround(Location location) {
        return snapToGround(location, DEFAULT_GROUND_SNAP_DROP);
    }

    public static Location snapToGround(Location location, double maxDrop) {
        if (location == null || location.getWorld() == null) {
            return location;
        }
        World world = location.getWorld();
        RayTraceResult hit = world.rayTraceBlocks(
                location.clone().add(0, 0.05, 0),
                new Vector(0, -1, 0),
                maxDrop + 0.05,
                FluidCollisionMode.NEVER,
                true
        );
        if (hit != null && hit.getHitBlock() != null) {
            double groundY = hit.getHitPosition().getY();
            double heightAbove = location.getY() - groundY;
            if (heightAbove >= -0.05 && heightAbove < maxDrop) {
                Location snapped = location.clone();
                snapped.setY(groundY);
                return snapped;
            }
        }
        return location.clone();
    }

    public static Particle.DustOptions dust(int rgb, float size) {
        return new Particle.DustOptions(Color.fromRGB(rgb), size);
    }

    public static Particle.DustTransition dustTransition(int fromRgb, int toRgb, float size) {
        return new Particle.DustTransition(Color.fromRGB(fromRgb), Color.fromRGB(toRgb), size);
    }

    public static void particleRing(Player player, Location loc, Particle particle, float width, int points,
            boolean forOriginOnly) {
        particleRing(player, loc, particle, width, points, forOriginOnly, null);
    }

    public static <T> void particleRing(Player player, Location loc, Particle particle, float width, int points,
            boolean forOriginOnly, T data) {
        particleRing(player, loc, particle, width, points, forOriginOnly, data, false);
    }

    public static <T> void particleRing(Player player, Location loc, Particle particle, float width, int points,
            boolean forOriginOnly, T data, boolean force) {
        if (points <= 0)
            return;
        World world = loc.getWorld();
        if (world == null)
            return;

        double angleStep = (2 * Math.PI) / points;

        for (int i = 0; i < points; i++) {
            double angle = i * angleStep;
            double x = loc.getX() + width * Math.cos(angle);
            double z = loc.getZ() + width * Math.sin(angle);

            if (forOriginOnly) {
                player.spawnParticle(particle, x, loc.getY(), z, 1, 0, 0, 0, 0, data);
            } else {
                world.spawnParticle(particle, x, loc.getY(), z, 1, 0, 0, 0, 0, data, force);
            }
        }
    }

    public static void particleLine(Player player, Location pos1, Location pos2, Particle particle, double spacing,
            boolean forOriginOnly) {
        particleLine(player, pos1, pos2, particle, spacing, forOriginOnly, null);
    }

    public static <T> void particleLine(Player player, Location pos1, Location pos2, Particle particle, double spacing,
            boolean forOriginOnly, T data) {
        if (spacing <= 0 || pos1.getWorld() == null || !pos1.getWorld().equals(pos2.getWorld()))
            return;

        double distance = pos1.distance(pos2);
        int points = Math.max(1, (int) Math.round(distance / spacing));

        double stepX = (pos2.getX() - pos1.getX()) / points;
        double stepY = (pos2.getY() - pos1.getY()) / points;
        double stepZ = (pos2.getZ() - pos1.getZ()) / points;

        World world = pos1.getWorld();

        for (int i = 0; i <= points; i++) {
            double x = pos1.getX() + stepX * i;
            double y = pos1.getY() + stepY * i;
            double z = pos1.getZ() + stepZ * i;

            if (forOriginOnly) {
                player.spawnParticle(particle, x, y, z, 1, 0, 0, 0, 0, data);
            } else {
                world.spawnParticle(particle, x, y, z, 1, 0, 0, 0, 0, data);
            }
        }
    }

    public static <T> void particleCrescent(Location origin, Vector forward, double radius, double arcDegrees,
            int points, double tiltDegrees, Particle particle, T data) {
        World world = origin.getWorld();
        if (world == null || points <= 1)
            return;

        Vector fwd = forward.clone().normalize();
        Vector up = new Vector(0, 1, 0);
        if (Math.abs(fwd.dot(up)) > 0.98) {
            up = new Vector(1, 0, 0);
        }
        Vector right = fwd.clone().crossProduct(up).normalize();
        Vector localUp = right.clone().crossProduct(fwd).normalize();

        double tiltRad = Math.toRadians(tiltDegrees);
        Vector planeRight = right.clone().multiply(Math.cos(tiltRad)).add(localUp.clone().multiply(Math.sin(tiltRad)))
                .normalize();

        double halfArc = Math.toRadians(arcDegrees / 2.0);
        for (int i = 0; i < points; i++) {
            double t = (double) i / (points - 1);
            double angle = -halfArc + t * (2.0 * halfArc);
            Vector offset = fwd.clone().multiply(Math.cos(angle) * radius)
                    .add(planeRight.clone().multiply(Math.sin(angle) * radius));
            Location pLoc = origin.clone().add(offset);
            world.spawnParticle(particle, pLoc, 1, 0, 0, 0, 0, data);
        }
    }

    public static <T> void particleSphere(Location center, Particle particle, double radius, int points, T data) {
        World world = center.getWorld();
        if (world == null || points <= 0)
            return;

        double goldenAngle = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int i = 0; i < points; i++) {
            double y = 1.0 - (i / (double) (points - 1)) * 2.0;
            double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double theta = goldenAngle * i;
            double x = Math.cos(theta) * r;
            double z = Math.sin(theta) * r;
            world.spawnParticle(particle, center.getX() + x * radius, center.getY() + y * radius,
                    center.getZ() + z * radius, 1, 0, 0, 0, 0, data);
        }
    }

    public static <T> void particleHelix(Location base, Particle particle, double radius, double height, double turns,
            int points, T data) {
        World world = base.getWorld();
        if (world == null || points <= 0)
            return;

        for (int i = 0; i < points; i++) {
            double t = (double) i / points;
            double angle = t * turns * 2.0 * Math.PI;
            double x = base.getX() + Math.cos(angle) * radius;
            double y = base.getY() + t * height;
            double z = base.getZ() + Math.sin(angle) * radius;
            world.spawnParticle(particle, x, y, z, 1, 0, 0, 0, 0, data);
        }
    }

    private static Object scaleParticleData(Object data, float scale) {
        if (data instanceof Particle.DustTransition dt) {
            float size = Math.max(0.01f, Math.min(4.0f, dt.getSize() * scale));
            return new Particle.DustTransition(dt.getColor(), dt.getToColor(), size);
        }
        if (data instanceof Particle.DustOptions dust) {
            float size = Math.max(0.01f, Math.min(4.0f, dust.getSize() * scale));
            return new Particle.DustOptions(dust.getColor(), size);
        }
        return data;
    }

    public static <T> void particleShockwave(Plugin plugin, Location center, Particle particle, double maxRadius,
            int steps, long periodTicks, T data) {
        World world = center.getWorld();
        if (world == null || steps <= 0)
            return;

        for (int s = 1; s <= steps; s++) {
            final float radius = (float) (maxRadius * ((double) s / steps));
            final int pts = Math.max(12, (int) (radius * 10));
            final float sizeScale = (float) (2.0 * (steps - s + 1) / steps);
            final Object stepData = scaleParticleData(data, sizeScale);
            Bukkit.getScheduler().runTaskLater(plugin,
                    () -> particleRing(null, center, particle, radius, pts, false, stepData),
                    (long) (s - 1) * periodTicks);
        }
    }

    public static <T> void particleBoxEdges(Location center, double halfWidth, double height, Particle particle,
            double spacing, T data) {
        World world = center.getWorld();
        if (world == null || spacing <= 0)
            return;

        double minX = center.getX() - halfWidth;
        double maxX = center.getX() + halfWidth;
        double minZ = center.getZ() - halfWidth;
        double maxZ = center.getZ() + halfWidth;
        double minY = center.getY();
        double maxY = center.getY() + height;

        for (double y = minY; y <= maxY; y += spacing) {
            world.spawnParticle(particle, minX, y, minZ, 1, 0, 0, 0, 0, data);
            world.spawnParticle(particle, maxX, y, minZ, 1, 0, 0, 0, 0, data);
            world.spawnParticle(particle, minX, y, maxZ, 1, 0, 0, 0, 0, data);
            world.spawnParticle(particle, maxX, y, maxZ, 1, 0, 0, 0, 0, data);
        }

        for (double x = minX; x <= maxX; x += spacing) {
            world.spawnParticle(particle, x, minY + 0.15, minZ, 1, 0, 0, 0, 0, data);
            world.spawnParticle(particle, x, minY + 0.15, maxZ, 1, 0, 0, 0, 0, data);
        }
        for (double z = minZ; z <= maxZ; z += spacing) {
            world.spawnParticle(particle, minX, minY + 0.15, z, 1, 0, 0, 0, 0, data);
            world.spawnParticle(particle, maxX, minY + 0.15, z, 1, 0, 0, 0, 0, data);
        }
    }
}
