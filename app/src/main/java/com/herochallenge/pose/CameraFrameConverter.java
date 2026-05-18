package com.herochallenge.pose;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.media.Image;

import androidx.camera.core.ImageProxy;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

final class CameraFrameConverter {
    private CameraFrameConverter() {
    }

    static Bitmap toBitmap(ImageProxy imageProxy) {
        Image image = imageProxy.getImage();
        if (image == null) {
            return null;
        }

        byte[] nv21 = yuv420ToNv21(image);
        YuvImage yuvImage = new YuvImage(
                nv21,
                ImageFormat.NV21,
                imageProxy.getWidth(),
                imageProxy.getHeight(),
                null
        );

        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        yuvImage.compressToJpeg(
                new Rect(0, 0, imageProxy.getWidth(), imageProxy.getHeight()),
                84,
                stream
        );

        byte[] jpeg = stream.toByteArray();
        Bitmap decoded = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
        if (decoded == null) {
            return null;
        }

        int rotation = imageProxy.getImageInfo().getRotationDegrees();
        if (rotation == 0) {
            return decoded;
        }

        Matrix matrix = new Matrix();
        matrix.postRotate(rotation);
        Bitmap rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), matrix, true);
        decoded.recycle();
        return rotated;
    }

    private static byte[] yuv420ToNv21(Image image) {
        int width = image.getWidth();
        int height = image.getHeight();
        int ySize = width * height;
        byte[] nv21 = new byte[ySize + ySize / 2];

        Image.Plane[] planes = image.getPlanes();
        copyPlane(planes[0].getBuffer(), width, height, planes[0].getRowStride(), planes[0].getPixelStride(), nv21, 0, 1);

        ByteBuffer uBuffer = planes[1].getBuffer();
        ByteBuffer vBuffer = planes[2].getBuffer();
        int uRowStride = planes[1].getRowStride();
        int vRowStride = planes[2].getRowStride();
        int uPixelStride = planes[1].getPixelStride();
        int vPixelStride = planes[2].getPixelStride();

        int chromaHeight = height / 2;
        int chromaWidth = width / 2;
        int outputOffset = ySize;
        for (int row = 0; row < chromaHeight; row++) {
            for (int col = 0; col < chromaWidth; col++) {
                nv21[outputOffset++] = vBuffer.get(row * vRowStride + col * vPixelStride);
                nv21[outputOffset++] = uBuffer.get(row * uRowStride + col * uPixelStride);
            }
        }

        return nv21;
    }

    private static void copyPlane(
            ByteBuffer buffer,
            int width,
            int height,
            int rowStride,
            int pixelStride,
            byte[] output,
            int outputOffset,
            int outputPixelStride
    ) {
        int outputIndex = outputOffset;
        for (int row = 0; row < height; row++) {
            int rowOffset = row * rowStride;
            for (int col = 0; col < width; col++) {
                output[outputIndex] = buffer.get(rowOffset + col * pixelStride);
                outputIndex += outputPixelStride;
            }
        }
    }
}
