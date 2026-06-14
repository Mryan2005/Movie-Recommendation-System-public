package top.movie.recommendation.recommendationmodule.service;

import ai.djl.Model;
import ai.djl.inference.Predictor;
import ai.djl.ndarray.NDArray;
import ai.djl.ndarray.NDList;
import ai.djl.ndarray.NDManager;
import ai.djl.translate.Translator;
import ai.djl.translate.TranslatorContext;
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
import java.util.Arrays;
import java.util.List;

/**
 * TorchScript 模型推理服务 — 通过 DJL PyTorch 引擎加载 deepfm_traced.pt.
 */
@Service
public class InferenceService {

    private static final Logger log = LoggerFactory.getLogger(InferenceService.class);

    private Model model;
    private NDManager manager;

    @org.springframework.beans.factory.annotation.Autowired
    private FeatureBuilder featureBuilder;

    // 自定义类型安全的多线程批处理翻译器
    private final Translator<float[][], float[]> batchTranslator = new Translator<>() {
        @Override
        public NDList processInput(TranslatorContext ctx, float[][] input) {
            int rows = input.length;
            int cols = input[0].length;

            // 1. 安全性扫描：确保特征对齐
            for (int r = 0; r < rows; r++) {
                if (input[r].length != cols) {
                    log.error("🚨 警告：第 {} 行特征长度为 {}，而第 0 行长度为 {}！特征维度不一致！",
                            r, input[r].length, cols);
                    throw new IllegalArgumentException("Features dimensions mismatch at row " + r);
                }
            }

            // 2. 连续性一维矩阵展平
            float[] contiguousFlatData = new float[rows * cols];
            for (int r = 0; r < rows; r++) {
                System.arraycopy(input[r], 0, contiguousFlatData, r * cols, cols);
            }

            // 3. 创建精确的 NDArray [500, 20]
            NDArray array = ctx.getNDManager().create(contiguousFlatData, new ai.djl.ndarray.types.Shape(rows, cols));
            return new NDList(array);
        }

        @Override
        public float[] processOutput(TranslatorContext ctx, NDList list) {
            return list.get(0).toFloatArray();
        }

        // ===【核心修复：显式返回 null，禁用 DJL 默认的 STACK 升维机制】===
        // 重写此方法后，DJL 将不再对 [500, 20] 进行 Stack [1, 500, 20] 操作，
        // 而是将 [500, 20] 的二维张量原封不动地直接提交给 PyTorch 引擎。
        @Override
        public ai.djl.translate.Batchifier getBatchifier() {
            return null;
        }
    };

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

            // 改进 1：优雅清除历史残留的、未被占用的过期临时模型文件
            try (var stream = Files.list(tmpDir)) {
                stream.filter(path -> path.getFileName().toString().startsWith("deepfm_traced_"))
                        .forEach(path -> {
                            try {
                                Files.delete(path);
                            } catch (Exception ignored) {
                                // 依然被占用的历史文件直接忽略，不影响新文件加载
                            }
                        });
            } catch (Exception e) {
                log.warn("Clean up temporary directory failed: {}", e.getMessage());
            }

            // 改进 2：使用时间戳生成唯一的临时文件名，从根本上避开 Windows 系统 File Lock 导致的覆盖失败问题
            String uniqueModelName = "deepfm_traced_" + System.currentTimeMillis() + ".pt";
            Path modelFile = tmpDir.resolve(uniqueModelName);

            Files.copy(is, modelFile, StandardCopyOption.REPLACE_EXISTING);
            long fileBytes = Files.size(modelFile);
            log.info("===== 核心诊断：Java 加载的模型物理大小 =====");
            log.info("临时路径下模型物理大小: {} 字节 (bytes)", fileBytes);
            log.info("========================================");

            manager = NDManager.newBaseManager();

            // DJL 加载 TorchScript 模型
            model = Model.newInstance("deepfm", "PyTorch");
            model.load(modelFile.getParent(), modelFile.getFileName().toString());

            log.info("DJL PyTorch model loaded successfully");

            // ===【新增诊断：直接打印 Java 内存中加载的真实模型维度】===
            log.info("===== Java 内存加载模型维度检测 =====");
            for (ai.djl.util.Pair<String, ai.djl.nn.Parameter> pair : model.getBlock().getParameters()) {
                String name = pair.getKey();
                if (name.contains("user_id")) {
                    log.info("Java 内存模型参数: {}, 实际形状: {}", name, pair.getValue().getShape());
                }
            }
            log.info("====================================");

        } catch (Exception e) {
            log.error("Failed to load model", e);
            throw new RuntimeException("Model loading failed", e);
        }
    }

    /**
     * 批量推理：输入 float[][batch][featureDim]，输出 float[] 预测评分.
     * 使用 try-with-resources 自动开闭独立的 Predictor 资源，实现多线程并发安全。
     */
    public float[] predict(float[][] features) {
        if (model == null) {
            throw new IllegalStateException("PyTorch model is not initialized or loaded");
        }

        // 改进 3：特征入参诊断与全特征自动安全扫描
        if (features != null && features.length > 0) {
            log.info("===== DJL 推理特征输入 Debug (前3行样例) =====");
            for (int i = 0; i < Math.min(3, features.length); i++) {
                log.info("第 {} 行特征向量: {}", i, Arrays.toString(features[i]));
            }
            log.info("===========================================");

            // ===【新增诊断：自动安全扫描雷达】===
            if (featureBuilder != null) {
                List<String> order = featureBuilder.getFeatureOrder();
                List<String> sparseCols = featureBuilder.getSparseCols();
                for (int r = 0; r < features.length; r++) {
                    for (int c = 0; c < features[r].length; c++) {
                        if (c < order.size()) {
                            String colName = order.get(c);
                            if (sparseCols.contains(colName)) {
                                int vocabSize = featureBuilder.getVocabSize(colName);
                                float val = features[r][c];
                                // 如果发现数值大于等于词表大小上限，直接打印严重警告
                                if (val >= vocabSize || val < 0.0f) {
                                    log.error("🚨 警告：第 {} 行候选数据的特征 '{}' (第 {} 列) 索引值为 {}，已超出其词表大小上限 {}！这会引发 PyTorch 崩溃！",
                                            r, colName, c, val, vocabSize);
                                }
                            }
                        }
                    }
                }
            } else {
                log.error("🚨 致命错误：featureBuilder 注入失败，为 null，无法执行边界扫描保护！");
            }
        }

        try (Predictor<float[][], float[]> batchPredictor = model.newPredictor(batchTranslator)) {
            return batchPredictor.predict(features);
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

    /**
     * 本地模型是否加载健康
     */
    public boolean isHealthy() {
        return model != null;
    }

    @PreDestroy
    public void cleanup() {
        if (model != null) model.close();
        if (manager != null) manager.close();
    }
}