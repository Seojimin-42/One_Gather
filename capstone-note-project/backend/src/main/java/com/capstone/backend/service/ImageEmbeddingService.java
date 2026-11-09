
package com.capstone.backend.service;

import ai.onnxruntime.*;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.FloatBuffer;
import java.time.Duration;
import java.util.Map;

@Service
public class ImageEmbeddingService {

    private static final int SIZE = 224;
    private static final int MAX_BYTES = 10 * 1024 * 1024;

    private static final float[] MEAN = {
            0.48145466f, 0.4578275f, 0.40821073f
    };

    private static final float[] STD = {
            0.26862954f, 0.26130258f, 0.27577711f
    };

    private final String cloudName;
    private final OrtEnvironment env;
    private final OrtSession session;
    private final HttpClient httpClient;

    public ImageEmbeddingService(
            @Value("${cloudinary.cloud-name}") String cloudName
    ) throws OrtException {

        this.cloudName = cloudName;
        this.env = OrtEnvironment.getEnvironment();

        try (OrtSession.SessionOptions options =
                     new OrtSession.SessionOptions()) {

            // ONNX Runtime 내부 스레드 수 제한
            options.setIntraOpNumThreads(2);
            options.setInterOpNumThreads(1);

            this.session = env.createSession(
                    "models/vision_model.onnx",
                    options
            );
        }

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    // Cloudinary 이미지 임베딩
    public float[] embedImage(String imageUrl) throws Exception {

        URI uri = URI.create(imageUrl);

        // 허용된 Cloudinary 이미지 주소인지 검사
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !"res.cloudinary.com".equalsIgnoreCase(uri.getHost())
                || uri.getPort() != -1
                || uri.getRawUserInfo() != null
                || !uri.getPath().startsWith(
                "/" + cloudName + "/image/upload/")) {

            throw new IllegalArgumentException(
                    "허용되지 않은 Cloudinary 이미지 URL입니다."
            );
        }

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        HttpResponse<InputStream> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofInputStream()
        );

        if (response.statusCode() != 200) {
            try (InputStream body = response.body()) {
                throw new IllegalArgumentException(
                        "이미지 다운로드 실패: HTTP "
                                + response.statusCode()
                );
            }
        }

        byte[] bytes;

        try (InputStream body = response.body()) {
            bytes = body.readNBytes(MAX_BYTES + 1);
        }

        if (bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException(
                    "이미지 크기가 10MB를 초과했습니다."
            );
        }

        BufferedImage image = ImageIO.read(
                new ByteArrayInputStream(bytes)
        );

        if (image == null) {
            throw new IllegalArgumentException(
                    "이미지를 읽을 수 없습니다."
            );
        }

        return embedBufferedImage(image);
    }

    // 검색용 업로드 이미지 임베딩
    public float[] embedUploadedImage(
            MultipartFile file
    ) throws Exception {

        // 1. 빈 파일 검사
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "검색할 이미지 파일이 없습니다."
            );
        }

        // 2. 파일 크기 검사 (최대 10MB)
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException(
                    "이미지 크기는 10MB 이하여야 합니다."
            );
        }

        // 3. 업로드한 이미지를 BufferedImage로 변환
        BufferedImage image;

        try (InputStream inputStream = file.getInputStream()) {
            image = ImageIO.read(inputStream);
        }

        // 4. 이미지 형식 검사
        if (image == null) {
            throw new IllegalArgumentException(
                    "지원하지 않는 이미지 형식입니다."
            );
        }

        // 5. 공통 CLIP 임베딩 메서드 호출
        return embedBufferedImage(image);
    }

    // 공통 CLIP 임베딩 생성
    private float[] embedBufferedImage(BufferedImage image) throws OrtException {

        // 이미지 크기 제한 (최대 4천만 픽셀)
        if ((long) image.getWidth() * image.getHeight() > 40_000_000L) {

            throw new IllegalArgumentException("이미지 해상도가 너무 큽니다.");
        }

        // 1. CLIP 입력 형식으로 전처리
        float[] pixels = preprocess(image);

        // 2. ONNX Tensor 생성
        try (OnnxTensor tensor = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(pixels),
                new long[]{1, 3, SIZE, SIZE}
        )) {
            
            // 3.CLIP 모델 실행
            try (OrtSession.Result result = session.run(
                    Map.of("pixel_values", tensor)
            )) {

                float[][] output = (float[][]) result.get(0).getValue();

                float[] embedding = output[0].clone();

                // 4. 벡터 차원 검증
                if (embedding.length != 512) {
                    throw new IllegalStateException(
                            "512차원 벡터가 아닙니다."
                    );
                }
                
                // 5. L2 정규화
                double norm = 0.0;
                
                for (float value : embedding) {
                    
                    if (!Float.isFinite(value)) {
                        throw new IllegalStateException(
                                "유효하지 않은 벡터 값입니다."
                        );
                    }
                    
                    norm += (double) value * value;
                }
                
                norm = Math.sqrt(norm);
                
                if (norm == 0.0) {
                    throw new IllegalStateException(
                            "벡터 크기가 0입니다."
                    );
                }
                
                for (int i = 0; i < embedding.length; i++) {
                    embedding[i] /= (float) norm;
                }
                
                // 6. 512차원 이미지 벡터 반환
                return embedding;
            }
        }
    }

    // 이미지 전처리
    private float[] preprocess(BufferedImage image) {

        int width = image.getWidth();
        int height = image.getHeight();

        double scale =
                (double) SIZE / Math.min(width, height);

        int newWidth = Math.max(
                SIZE, (int) Math.round(width * scale));

        int newHeight = Math.max(
                SIZE, (int) Math.round(height * scale));

        BufferedImage resized = new BufferedImage(
                newWidth,
                newHeight,
                BufferedImage.TYPE_INT_RGB
        );

        Graphics2D g = resized.createGraphics();

        try {
            g.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC
            );

            g.drawImage(
                    image, 0, 0, newWidth, newHeight, null
            );
        } finally {
            g.dispose();
        }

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

                    int index =
                            c * SIZE * SIZE + y * SIZE + x;

                    data[index] =
                            (channels[c] - MEAN[c]) / STD[c];
                }
            }
        }

        return data;
    }

    @PreDestroy
    public void close() throws OrtException {
        session.close();
    }
}
