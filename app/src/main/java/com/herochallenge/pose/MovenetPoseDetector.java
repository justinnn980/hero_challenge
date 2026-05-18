package com.herochallenge.pose;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.RectF;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class MovenetPoseDetector implements AutoCloseable {
    private static final String MODEL_ASSET = "movenet_multipose_lightning.tflite";
    private static final int INPUT_SIZE = 256;
    private static final int CHANNELS = 3;
    private static final int MAX_MODEL_PEOPLE = 6;
    private static final int KEYPOINT_COUNT = 17;
    private static final int VALUES_PER_KEYPOINT = 3;
    private static final int OUTPUT_SIZE = 56;
    private static final float MIN_PERSON_SCORE = 0.18f;
    private static final float MIN_KEYPOINT_SCORE = 0.12f;

    private final Interpreter interpreter;
    private final ByteBuffer inputBuffer;
    private final int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];

    public MovenetPoseDetector(Context context) throws IOException {
        Interpreter.Options options = new Interpreter.Options()
                .setNumThreads(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors())));
        interpreter = new Interpreter(loadModel(context), options);
        interpreter.resizeInput(0, new int[]{1, INPUT_SIZE, INPUT_SIZE, CHANNELS});
        interpreter.allocateTensors();

        DataType inputType = interpreter.getInputTensor(0).dataType();
        if (inputType != DataType.UINT8) {
            throw new IllegalStateException("Expected UINT8 MoveNet input but found " + inputType);
        }

        inputBuffer = ByteBuffer.allocateDirect(INPUT_SIZE * INPUT_SIZE * CHANNELS);
        inputBuffer.order(ByteOrder.nativeOrder());
    }

    public List<PersonPose> detect(Bitmap frame, int maxPeople) {
        Bitmap scaled = Bitmap.createScaledBitmap(frame, INPUT_SIZE, INPUT_SIZE, true);
        fillInputBuffer(scaled);
        if (scaled != frame) {
            scaled.recycle();
        }

        float[][][] output = new float[1][MAX_MODEL_PEOPLE][OUTPUT_SIZE];
        interpreter.run(inputBuffer, output);
        return decodeOutput(output[0], frame.getWidth(), frame.getHeight(), maxPeople);
    }

    private void fillInputBuffer(Bitmap bitmap) {
        inputBuffer.rewind();
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
        for (int pixel : pixels) {
            inputBuffer.put((byte) ((pixel >> 16) & 0xFF));
            inputBuffer.put((byte) ((pixel >> 8) & 0xFF));
            inputBuffer.put((byte) (pixel & 0xFF));
        }
        inputBuffer.rewind();
    }

    private List<PersonPose> decodeOutput(float[][] people, int sourceWidth, int sourceHeight, int maxPeople) {
        List<PersonPose> poses = new ArrayList<>();

        for (int personIndex = 0; personIndex < MAX_MODEL_PEOPLE; personIndex++) {
            float[] values = people[personIndex];
            float personScore = values[55];
            if (personScore < MIN_PERSON_SCORE) {
                continue;
            }

            List<Keypoint> keypoints = new ArrayList<>(KEYPOINT_COUNT);
            int confidentKeypoints = 0;
            for (int keypointIndex = 0; keypointIndex < KEYPOINT_COUNT; keypointIndex++) {
                int offset = keypointIndex * VALUES_PER_KEYPOINT;
                float y = clamp01(values[offset]) * sourceHeight;
                float x = clamp01(values[offset + 1]) * sourceWidth;
                float score = values[offset + 2];
                if (score >= MIN_KEYPOINT_SCORE) {
                    confidentKeypoints++;
                }
                keypoints.add(new Keypoint(keypointIndex, x, y, score));
            }

            if (confidentKeypoints < 3) {
                continue;
            }

            RectF bounds = new RectF(
                    clamp01(values[52]) * sourceWidth,
                    clamp01(values[51]) * sourceHeight,
                    clamp01(values[54]) * sourceWidth,
                    clamp01(values[53]) * sourceHeight
            );
            poses.add(new PersonPose(keypoints, bounds, personScore));
        }

        poses.sort(Comparator.comparingDouble((PersonPose pose) -> pose.score).reversed());
        if (poses.size() <= maxPeople) {
            return poses;
        }
        return new ArrayList<>(poses.subList(0, maxPeople));
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static MappedByteBuffer loadModel(Context context) throws IOException {
        try (AssetFileDescriptor descriptor = context.getAssets().openFd(MODEL_ASSET);
             FileInputStream inputStream = new FileInputStream(descriptor.getFileDescriptor())) {
            FileChannel channel = inputStream.getChannel();
            return channel.map(FileChannel.MapMode.READ_ONLY, descriptor.getStartOffset(), descriptor.getDeclaredLength());
        }
    }

    @Override
    public void close() {
        interpreter.close();
    }
}
