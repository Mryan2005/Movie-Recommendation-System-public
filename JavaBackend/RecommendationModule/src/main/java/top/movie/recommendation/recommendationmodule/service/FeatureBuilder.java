package top.movie.recommendation.recommendationmodule.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 按训练时的列顺序编码单条特征，多个请求共享一份只读规范。 */
@Component
public class FeatureBuilder {

    private final ModelResources resources;
    private volatile FeatureSpec spec;

    /** 容器外无参调用默认加载内置资源。 */
    public FeatureBuilder() {
        this("");
    }

    /** 显式指定外部模型包，目录内的规范和 TorchScript 必须匹配。 */
    @Autowired
    public FeatureBuilder(@Value("${recommendation.model-dir:}") String directory) {
        resources = new ModelResources(directory);
    }

    FeatureBuilder(FeatureSpec spec) {
        this();
        this.spec = spec;
    }

    ModelResources resources() {
        return resources;
    }

    /** 仅完整加载并校验通过后才发布特征规范。 */
    @PostConstruct
    public synchronized void init() {
        if (spec != null) {
            return;
        }
        try {
            spec = resources.readSpec();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read recommendation model resources", e);
        }
    }

    /** 稀疏特征编码为词表索引，稠密特征使用规范给出的缩放参数。 */
    public float[] encode(Map<String, Object> rawFeatures) {
        Objects.requireNonNull(rawFeatures, "rawFeatures");
        List<FeatureColumn> columns = spec.columns();
        float[] encoded = new float[columns.size()];
        for (int i = 0; i < columns.size(); i++) {
            FeatureColumn column = columns.get(i);
            encoded[i] = column.encode(rawFeatures.get(column.name()));
        }
        return encoded;
    }

    /** 模型单行输入维度。 */
    public int getFeatureDim() {
        return spec.columns().size();
    }

    /** 稀疏特征名，按声明顺序排列。 */
    public List<String> getSparseCols() {
        return spec.sparseCols();
    }

    /** 稠密特征名，按声明顺序排列。 */
    public List<String> getDenseCols() {
        return spec.denseCols();
    }

    /** 训练时的输入列顺序。 */
    public List<String> getFeatureOrder() {
        return spec.featureOrder();
    }

    /** 返回包含未知类别的词表大小，非稀疏特征返回零。 */
    public int getVocabSize(String col) {
        int index = col == null ? -1 : spec.featureOrder().indexOf(col);
        return index < 0 ? 0 : spec.columns().get(index).vocabSize();
    }

    FeatureSpec specification() {
        return spec;
    }
}
