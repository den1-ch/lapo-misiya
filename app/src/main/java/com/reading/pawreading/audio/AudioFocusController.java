package com.reading.pawreading.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Handler;

/**
 * Інкапсулює запит і звільнення {@link AudioFocusRequest} для {@link SoundManager} (Рівень 2).
 */
final class AudioFocusController {

    private final AudioManager audioManager;
    private final AudioFocusRequest focusRequest;
    private boolean hasFocus = false;

    AudioFocusController(Context appContext, AudioAttributes attributes, Handler handler, Runnable onFocusLoss) {
        this.audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
        this.focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(focusChange -> {
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS
                            || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        hasFocus = false;
                        onFocusLoss.run();
                    }
                }, handler)
                .build();
    }

    void requestIfNeeded(boolean muted) {
        if (muted || hasFocus || audioManager == null) return;
        int result = audioManager.requestAudioFocus(focusRequest);
        hasFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED);
    }

    void abandonIfHeld() {
        if (hasFocus && audioManager != null) {
            audioManager.abandonAudioFocusRequest(focusRequest);
            hasFocus = false;
        }
    }

    boolean hasFocus() {
        return hasFocus;
    }
}
