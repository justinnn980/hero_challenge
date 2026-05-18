package com.herochallenge.pose;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class PoseOverlay extends View {
    private static final int[][] EDGES = {
            {0, 1}, {0, 2}, {1, 3}, {2, 4},
            {0, 5}, {0, 6}, {5, 7}, {7, 9},
            {6, 8}, {8, 10}, {5, 6}, {5, 11},
            {6, 12}, {11, 12}, {11, 13}, {13, 15},
            {12, 14}, {14, 16}
    };
    private static final int[] COLORS = {
            Color.rgb(0, 229, 255),
            Color.rgb(255, 176, 0),
            Color.rgb(255, 77, 109),
            Color.rgb(82, 210, 115)
    };
    private static final float KEYPOINT_THRESHOLD = 0.18f;

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PointF scratchA = new PointF();
    private final PointF scratchB = new PointF();

    private List<PersonPose> poses = new ArrayList<>();
    private int sourceWidth;
    private int sourceHeight;
    private boolean mirror;
    private float latencyMs;

    public PoseOverlay(Context context) {
        super(context);
        init();
    }

    public PoseOverlay(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public void setResults(List<PersonPose> poses, int sourceWidth, int sourceHeight, boolean mirror, float latencyMs) {
        this.poses = new ArrayList<>(poses);
        this.sourceWidth = sourceWidth;
        this.sourceHeight = sourceHeight;
        this.mirror = mirror;
        this.latencyMs = latencyMs;
        invalidate();
    }

    private void init() {
        setWillNotDraw(false);

        linePaint.setStrokeWidth(dp(4));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStyle(Paint.Style.STROKE);

        pointPaint.setStyle(Paint.Style.FILL);

        boxPaint.setStrokeWidth(dp(2));
        boxPaint.setStyle(Paint.Style.STROKE);

        labelPaint.setColor(Color.WHITE);
        labelPaint.setTextSize(dp(13));
        labelPaint.setFakeBoldText(true);
        labelPaint.setShadowLayer(dp(3), 0, dp(1), Color.BLACK);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (sourceWidth <= 0 || sourceHeight <= 0) {
            return;
        }

        for (int index = 0; index < poses.size(); index++) {
            PersonPose pose = poses.get(index);
            int color = COLORS[index % COLORS.length];
            linePaint.setColor(color);
            pointPaint.setColor(color);
            boxPaint.setColor(color);

            RectF mappedBounds = mapRect(pose.bounds);
            canvas.drawRoundRect(mappedBounds, dp(8), dp(8), boxPaint);

            for (int[] edge : EDGES) {
                Keypoint start = pose.keypoints.get(edge[0]);
                Keypoint end = pose.keypoints.get(edge[1]);
                if (start.score < KEYPOINT_THRESHOLD || end.score < KEYPOINT_THRESHOLD) {
                    continue;
                }
                mapPoint(start, scratchA);
                mapPoint(end, scratchB);
                canvas.drawLine(scratchA.x, scratchA.y, scratchB.x, scratchB.y, linePaint);
            }

            for (Keypoint keypoint : pose.keypoints) {
                if (keypoint.score < KEYPOINT_THRESHOLD) {
                    continue;
                }
                mapPoint(keypoint, scratchA);
                canvas.drawCircle(scratchA.x, scratchA.y, dp(5), pointPaint);
                canvas.drawCircle(scratchA.x, scratchA.y, dp(2), labelPaint);
            }

            String label = String.format(Locale.US, "P%d %.0f%%", index + 1, pose.score * 100f);
            canvas.drawText(label, mappedBounds.left + dp(6), Math.max(dp(24), mappedBounds.top - dp(8)), labelPaint);
        }

        if (latencyMs > 0f) {
            String latency = String.format(Locale.US, "%.0f ms", latencyMs);
            canvas.drawText(latency, dp(16), getHeight() - dp(20), labelPaint);
        }
    }

    private void mapPoint(Keypoint keypoint, PointF output) {
        float[] transform = getTransform();
        float x = mirror ? sourceWidth - keypoint.x : keypoint.x;
        output.x = x * transform[0] + transform[1];
        output.y = keypoint.y * transform[0] + transform[2];
    }

    private RectF mapRect(RectF rect) {
        float[] transform = getTransform();
        float left = mirror ? sourceWidth - rect.right : rect.left;
        float right = mirror ? sourceWidth - rect.left : rect.right;
        return new RectF(
                left * transform[0] + transform[1],
                rect.top * transform[0] + transform[2],
                right * transform[0] + transform[1],
                rect.bottom * transform[0] + transform[2]
        );
    }

    private float[] getTransform() {
        float scale = Math.max(getWidth() / (float) sourceWidth, getHeight() / (float) sourceHeight);
        float dx = (getWidth() - sourceWidth * scale) / 2f;
        float dy = (getHeight() - sourceHeight * scale) / 2f;
        return new float[]{scale, dx, dy};
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
