package top.movie.recommendation.recommendationmodule.service;

import ai.djl.ndarray.NDArray;
import ai.djl.ndarray.NDList;
import ai.djl.ndarray.types.Shape;
import ai.djl.translate.NoBatchifyTranslator;
import ai.djl.translate.TranslatorContext;

import java.util.List;

/** 每个请求独立校验并展平输入，原生引擎始终接收二维张量。 */
record PredictionBatch(int rows, int columns, float[] values) {

    static PredictionBatch of(float[][] input, List<FeatureColumn> columns) {
        if (input == null || input.length == 0) {
            throw new IllegalArgumentException("Expected a non-empty feature batch");
        }
        int width = columns.size();
        float[] values = new float[Math.multiplyExact(input.length, width)];
        for (int row = 0; row < input.length; row++) {
            float[] data = input[row];
            if (data == null || data.length != width) {
                throw new IllegalArgumentException("Expected " + width + " features at row " + row);
            }
            for (int col = 0; col < width; col++) {
                float value = data[col];
                int size = columns.get(col).vocabSize();
                if (!Float.isFinite(value) || size > 0 && (value < 0 || value >= size || value != (int) value)) {
                    throw new IllegalArgumentException("Invalid feature at row " + row + ", column " + col);
                }
                values[row * width + col] = value;
            }
        }
        return new PredictionBatch(input.length, width, values);
    }

    static float[] ratings(int rows, Shape shape, float[] scores) {
        if (scores.length != rows || !(shape.equals(new Shape(rows)) || shape.equals(new Shape(rows, 1)))) {
            throw new IllegalStateException("Expected one rating per row");
        }
        for (float score : scores) {
            if (!Float.isFinite(score)) {
                throw new IllegalStateException("Non-finite model rating");
            }
        }
        return scores;
    }

    /** 不让 DJL 再次拼接批次，避免 [N,D] 被提升为 [1,N,D]。 */
    static final NoBatchifyTranslator<PredictionBatch, float[]> TRANSLATOR = new NoBatchifyTranslator<>() {
        @Override
        public NDList processInput(TranslatorContext ctx, PredictionBatch batch) {
            ctx.setAttachment("rows", batch.rows());
            return new NDList(ctx.getNDManager().create(batch.values(), new Shape(batch.rows(), batch.columns())));
        }

        @Override
        public float[] processOutput(TranslatorContext ctx, NDList output) {
            NDArray tensor = output.singletonOrThrow();
            return ratings((int) ctx.getAttachment("rows"), tensor.getShape(), tensor.toFloatArray());
        }
    };
}
