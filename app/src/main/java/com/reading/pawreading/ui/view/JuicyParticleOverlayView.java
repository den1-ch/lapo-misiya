package com.reading.pawreading.ui.view;

import android.content.Context;
import android.util.AttributeSet;

/**
 * Універсальний оверлей тематичних фонтанів частинок (JuicyParticleOverlayView),
 * що розширює ConfettiView і підтримує CONFETTI, RAINBOW_STARS, DANDELION_PUFFS та WATER_SPLASH.
 */
public class JuicyParticleOverlayView extends ConfettiView {

    public JuicyParticleOverlayView(Context context) {
        super(context);
    }

    public JuicyParticleOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public JuicyParticleOverlayView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }
}
