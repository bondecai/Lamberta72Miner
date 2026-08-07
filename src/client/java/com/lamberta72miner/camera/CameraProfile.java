package com.lamberta72miner.camera;

public enum CameraProfile {
    LINEAR,
    EASE_IN_OUT,
    FLICK,
    SINE_WAVE;

    public String getDisplayName() {
        switch (this) {
            case LINEAR: return "Linear";
            case EASE_IN_OUT: return "Ease In/Out";
            case FLICK: return "Flick";
            case SINE_WAVE: return "Sine Wave";
            default: return name();
        }
    }

    public CameraProfile next() {
        CameraProfile[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }
}
