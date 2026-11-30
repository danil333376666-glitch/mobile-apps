package ru.cnchelper.calculator;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

final class KeySound {
    private final SoundPool pool;
    private final int sample;
    private boolean loaded;

    KeySound(Context context) {
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attributes).build();
        pool.setOnLoadCompleteListener((sounds, id, status) -> loaded = status == 0);
        sample = pool.load(context, R.raw.key_tap, 1);
    }

    void play(int volumePercent) {
        if (!loaded || volumePercent <= 0) return;
        float gain = volumePercent / 100f;
        pool.play(sample, gain, gain, 1, 0, 1);
    }

    void release() {
        pool.setOnLoadCompleteListener(null);
        loaded = false;
        pool.release();
    }
}
