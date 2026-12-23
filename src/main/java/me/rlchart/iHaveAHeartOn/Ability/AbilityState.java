package me.rlchart.iHaveAHeartOn.Ability;
import java.util.HashMap;
import java.util.Map;

public class AbilityState {
    private AbilityPhase phase = AbilityPhase.READY;
    private long cooldownEndMs = 0L;
    private long activeEndMs = 0L;
    private long chargeStartMs = 0L;
    private double chargeMaxSeconds = 0.0;
    private int charges = 0;
    private final Map<String, Object> data = new HashMap<>();

    public boolean isOnCooldown() {
        return System.currentTimeMillis() < cooldownEndMs;
    }

    public int getRemainingCooldownSeconds() {
        long diff = cooldownEndMs - System.currentTimeMillis();
        return (int) Math.round(diff > 0 ? diff / 1000.0 : 0.0);
    }

    public void setCooldownSeconds(double seconds) {
        this.cooldownEndMs = System.currentTimeMillis() + (long) (seconds * 1000L);
        this.phase = seconds > 0 ? AbilityPhase.COOLDOWN : AbilityPhase.READY;
    }

    public void reduceCooldownSeconds(double seconds) {
        this.cooldownEndMs = Math.max(0L, this.cooldownEndMs - (long) (seconds * 1000L));
        if (!isOnCooldown() && phase == AbilityPhase.COOLDOWN) {
            this.phase = AbilityPhase.READY;
        }
    }

    public void setActiveDurationSeconds(double seconds) {
        this.activeEndMs = System.currentTimeMillis() + (long) (seconds * 1000L);
        this.phase = AbilityPhase.ACTIVE;
    }

    public boolean isActive() {
        return phase == AbilityPhase.ACTIVE && (activeEndMs == 0L || System.currentTimeMillis() < activeEndMs);
    }

    public double getRemainingActiveSeconds() {
        long diff = activeEndMs - System.currentTimeMillis();
        return diff > 0 ? diff / 1000.0 : 0.0;
    }

    public void startCharging() {
        startCharging(0.0);
    }

    public void startCharging(double maxSeconds) {
        this.chargeStartMs = System.currentTimeMillis();
        this.chargeMaxSeconds = maxSeconds;
        this.phase = AbilityPhase.CHARGING;
    }

    public double getChargeProgress() {
        return getChargeProgress(this.chargeMaxSeconds);
    }

    public double getChargeProgress(double maxSeconds) {
        if (phase != AbilityPhase.CHARGING || maxSeconds <= 0) return 0.0;
        double elapsed = (System.currentTimeMillis() - chargeStartMs) / 1000.0;
        return Math.min(1.0, elapsed / maxSeconds);
    }

    public int getCharges() { return charges; }
    public void setCharges(int charges) { this.charges = charges; }
    public boolean consumeCharge() {
        if (charges <= 0) return false;
        charges--;
        return true;
    }

    public AbilityPhase getPhase() {
        if (phase == AbilityPhase.COOLDOWN && !isOnCooldown()) {
            phase = AbilityPhase.READY;
        }
        return phase;
    }

    public void setPhase(AbilityPhase phase) { this.phase = phase; }

    public void putData(String key, Object value) { data.put(key, value); }

    @SuppressWarnings("unchecked")
    public <T> T getData(String key, Class<T> type) {
        Object val = data.get(key);
        return type.isInstance(val) ? (T) val : null;
    }

    public void clearSessionData() {
        data.clear();
        charges = 0;
        activeEndMs = 0L;
        chargeStartMs = 0L;
        chargeMaxSeconds = 0.0;
    }
}