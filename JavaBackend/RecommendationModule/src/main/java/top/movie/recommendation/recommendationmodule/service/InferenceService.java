package top.movie.recommendation.recommendationmodule.service;

import ai.djl.Model;
import ai.djl.inference.Predictor;
import ai.djl.ndarray.NDArray;
import ai.djl.ndarray.NDList;
import ai.djl.ndarray.NDManager;
import ai.djl.ndarray.types.DataType;
import ai.djl.ndarray.types.Shape;
import ai.djl.translate.NoopTranslator;
import ai.djl.translate.TranslateException;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * TorchScript 模型推理服务 — 通过 DJL PyTorch 引擎加载 deepfm_traced.pt.
 */
@Service
public class InferenceService {

    private static final Logger log = LoggerFactory.getLogger(InferenceService.class);

    private Model model;
    private Predictor<float[], float[]> predictor;
    private NDManager manager;

    @PostConstruct
    public void init() {
        try {
            // 从 classpath 提取 TorchScript 模型到临时文件（DJL 需要文件路径）
            InputStream is = getClass().getClassLoader()
                    .getResourceAsStream("python/deepfm_traced.pt");
            if (is == null) {
                throw new RuntimeException("deepfm_traced.pt not found in classpath");
            }

            Path tmpDir = Path.of(System.getProperty("java.io.tmpdir"), "recommendation");
            Files.createDirectories(tmpDir);
            Path modelFile = tmpDir.resolve("deepfm_traced.pt");
            Files.copy(is, modelFile, StandardCopyOption.REPLACE_EXISTING);
            log.info("Model file: {}", modelFile);

            manager = NDManager.newBaseManager();

            // DJL 加载 TorchScript 模型
            model = Model.newInstance("deepfm", "PyTorch");
            model.load(modelFile.getParent(), modelFile.getFileName().toString());

            // 使用 NoopTranslator，手动构造 NDList 输入
            predictor = model.newPredictor(new NoopTranslator() {
                @Override
                public NDList processInput(ai.djl.translate.TranslatorContext ctx, Object input) {
                    float[] features = (float[]) input;
                    NDArray array = manager.create(features, new Shape(1, features.length));
                    return new NDList(array);
                }

                @Override
                public float[] processOutput(ai.djl.translate.TranslatorContext ctx, NDList list) {
                    return list.get(0).toFloatArray();
                }
            });

            log.info("DJL PyTorch model loaded successfully");

        } catch (Exception e) {
            log.error("Failed to load model", e);
            throw new RuntimeException("Model loading failed", e);
        }
    }

    /**
     * 批量推理：输入 float[][batch][featureDim]，输出 float[] 预测评分.
     */
    public float[] predict(float[][] features) {
        try {
            NDArray batch = manager.create(features, new Shape(features.length, features[0].length));
            predictor = model.newPredictor(new NoopTranslator() {
                @Override
                public NDList processInput(ai.djl.translate.TranslatorContext ctx, Object input) {
                    float[][] f = (float[][]) input;
                    NDArray array = manager.create(f, new Shape(f.length, f[0].length));
                    return new NDList(array);
                }

                @Override
                public float[] processOutput(ai.djl.translate.TranslatorContext ctx, NDList list) {
                    return list.get(0).toFloatArray();
                }
            });
            return predictor.predict(features);
        } catch (TranslateException e) {
            log.error("Inference failed", e);
            throw new RuntimeException(e);
        }
    }

    /**
     * 单条推理.
     */
    public float predict(float[] features) {
        return predict(new float[][]{features})[0];
    }

    @PreDestroy
    public void cleanup() {
        if (predictor != null) predictor.close();
        if (model != null) model.close();
        if (manager != null) manager.close();
    }
}
