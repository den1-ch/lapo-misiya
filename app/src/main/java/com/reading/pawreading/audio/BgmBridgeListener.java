package com.reading.pawreading.audio;

/**
 * Легкий міст Рівня 2 між {@link SoundManager} та {@link HomeMusicPlayer} без залежностей вгору та витоків Activity.
 */
public interface BgmBridgeListener {
    void onMuteChanged(boolean muted);

    void onVoiceActiveChanged(boolean active);

    void onExternalStopAll();
}
