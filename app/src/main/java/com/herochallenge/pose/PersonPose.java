package com.herochallenge.pose;

import android.graphics.RectF;

import java.util.List;

public final class PersonPose {
    public final List<Keypoint> keypoints;
    public final RectF bounds;
    public final float score;

    public PersonPose(List<Keypoint> keypoints, RectF bounds, float score) {
        this.keypoints = keypoints;
        this.bounds = bounds;
        this.score = score;
    }
}
