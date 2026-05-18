package com.herochallenge.pose;

public final class Keypoint {
    public final int index;
    public final float x;
    public final float y;
    public final float score;

    public Keypoint(int index, float x, float y, float score) {
        this.index = index;
        this.x = x;
        this.y = y;
        this.score = score;
    }
}
