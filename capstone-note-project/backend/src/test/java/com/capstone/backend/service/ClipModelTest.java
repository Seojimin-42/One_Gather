package com.capstone.backend.service;

import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

public class ClipModelTest {

    public static void main(String[] args) {

        String modelPath = "models/vision_model.onnx";

        OrtEnvironment env = OrtEnvironment.getEnvironment();

        try (
            OrtSession.SessionOptions options =
                    new OrtSession.SessionOptions();

            OrtSession session =
                    env.createSession(modelPath, options)
        ) {
            System.out.println("CLIP 모델 로딩 성공!");

            System.out.println("입력 정보:");
            System.out.println(session.getInputInfo());

            System.out.println("출력 정보:");
            System.out.println(session.getOutputInfo());

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}