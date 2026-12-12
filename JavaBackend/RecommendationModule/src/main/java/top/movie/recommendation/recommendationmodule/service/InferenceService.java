package top.movie.recommendation.recommendationmodule.service;

import ai.djl.MalformedModelException;
import ai.djl.Model;
import ai.djl.inference.Predictor;
import ai.djl.translate.TranslateException;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/** 共享只读的 TorchScript 模型，每次推理独占一个 Predictor。 */
@Service
public class InferenceService {

    private final FeatureBuilder featureBuilder;
    private final ReentrantReadWriteLock lifecycle = new ReentrantReadWriteLock();
    private volatile Model model;

    /** 兼容 Spring 容器外的直接调用。 */
    public InferenceService() {
        this(new FeatureBuilder());
    }

    /** 使用与推荐服务相同的特征规范。 */
    @Autowired
    public InferenceService(FeatureBuilder featureBuilder) {
        this.featureBuilder = Objects.requireNonNull(featureBuilder);
    }

    /** 规范与模型校验通过后才允许推理，重复调用不会覆盖已加载的模型。 */
    @PostConstruct
    public void init() {
        lifecycle.writeLock().lock();
        try {
            if (model == null) {
                featureBuilder.init();
                model = TorchScriptLoader.load(featureBuilder.resources(), featureBuilder.specification().modelSha256());
            }
        } catch (IOException | MalformedModelException e) {
            throw new IllegalStateException("Failed to load TorchScript model", e);
        } finally {
            lifecycle.writeLock().unlock();
        }
    }

    /** 逐行验证并批量推理，结果顺序与输入一致。 */
    public float[] predict(float[][] features) {
        lifecycle.readLock().lock();
        try {
            if (model == null) {
                throw new IllegalStateException("PyTorch model is not loaded");
            }
            PredictionBatch batch = PredictionBatch.of(features, featureBuilder.specification().columns());
            try (Predictor<PredictionBatch, float[]> predictor = model.newPredictor(PredictionBatch.TRANSLATOR)) {
                return predictor.predict(batch);
            }
        } catch (TranslateException e) {
            throw new IllegalStateException("TorchScript prediction failed", e);
        } finally {
            lifecycle.readLock().unlock();
        }
    }

    /** 单条输入与批量推理使用同一套校验。 */
    public float predict(float[] features) {
        return predict(new float[][]{features})[0];
    }

    /** 模型是否已成功加载且尚未关闭。 */
    public boolean isHealthy() {
        return model != null;
    }

    /** 等待正在执行的预测结束，再释放原生资源。重复关闭安全。 */
    @PreDestroy
    public void cleanup() {
        lifecycle.writeLock().lock();
        try {
            Model active = model;
            model = null;
            if (active != null) {
                active.close();
            }
        } finally {
            lifecycle.writeLock().unlock();
        }
    }
}
