
package com.capstone.backend.service;

import ai.onnxruntime.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.FloatBuffer;

public class ClipImageEmbeddingTest {

    private static final int SIZE = 224;

    // CLIP 이미지 정규화 값
    private static final float[] MEAN = {
            0.48145466f, 0.4578275f, 0.40821073f
    };

    private static final float[] STD = {
            0.26862954f, 0.26130258f, 0.27577711f
    };

    public static float[] embedImage(String imagePath) throws Exception {

        String modelPath = "models/vision_model.onnx";

        BufferedImage image =
                ImageIO.read(new File(imagePath));

        if (image == null) {
            throw new IllegalArgumentException(
                    "이미지 파일을 읽을 수 없습니다."
            );
        }

        float[] pixelValues = preprocess(image);

        OrtEnvironment env = OrtEnvironment.getEnvironment();

        try (
                OrtSession.SessionOptions options =
                        new OrtSession.SessionOptions();

                OrtSession session =
                        env.createSession(modelPath, options);

                OnnxTensor inputTensor = OnnxTensor.createTensor(
                        env,
                        FloatBuffer.wrap(pixelValues),
                        new long[]{1, 3, SIZE, SIZE}
                )
        ) {

            try (OrtSession.Result result = session.run(
                    java.util.Map.of("pixel_values", inputTensor)
            )) {

                float[][] output =
                        (float[][]) result.get(0).getValue();

                float[] embedding = output[0];

                // 벡터의 크기 계산
                double norm = 0.0;

                for (float value : embedding) {
                    norm += value * value;
                }

                norm = Math.sqrt(norm);

                // 벡터 정규화
                if (norm == 0.0) {
                    throw new IllegalStateException("임베딩 벡터의 크기가 0입니다.");
                }

                for (int i = 0; i < embedding.length; i++) {
                    embedding[i] /= (float) norm;
                }

                System.out.println("이미지 임베딩 성공!");
                System.out.println(
                        "벡터 차원: " + embedding.length
                );

                for (int i = 0; i < 10; i++) {
                    System.out.println(
                            "embedding[" + i + "] = " + embedding[i]
                    );
                }
                return embedding;
            }
        }
    }

    private static float[] preprocess(BufferedImage image) {

        int width = image.getWidth();
        int height = image.getHeight();

        // 짧은 변을 224로 맞춘 뒤 중앙에서 자르기
        double scale = (double) SIZE / Math.min(width, height);
        int newWidth = Math.max(SIZE, (int) Math.round(width * scale));
        int newHeight = Math.max(SIZE, (int) Math.round(height * scale));

        BufferedImage resized = new BufferedImage(
                newWidth, newHeight, BufferedImage.TYPE_INT_RGB
        );

        Graphics2D g = resized.createGraphics();
        g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC
        );
        g.drawImage(image, 0, 0, newWidth, newHeight, null);
        g.dispose();

        int startX = (newWidth - SIZE) / 2;
        int startY = (newHeight - SIZE) / 2;

        float[] data = new float[3 * SIZE * SIZE];

        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {

                int rgb = resized.getRGB(
                        startX + x, startY + y
                );

                float[] channels = {
                        ((rgb >> 16) & 0xFF) / 255.0f,
                        ((rgb >> 8) & 0xFF) / 255.0f,
                        (rgb & 0xFF) / 255.0f
                };

                for (int c = 0; c < 3; c++) {
                    int index = c * SIZE * SIZE + y * SIZE + x;
                    data[index] =
                            (channels[c] - MEAN[c]) / STD[c];
                }
            }
        }

        return data;
    }
}
