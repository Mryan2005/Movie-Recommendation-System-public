package top.movie.recommendation.recommendationmodule.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.*;

/**
 * 特征编码器 — 从 feature_spec.json 加载 LabelEncoder + MinMaxScaler 参数，
 * 将原始特征值编码为模型输入张量.
 */
@Component
public class FeatureBuilder {

    private static final Logger log = LoggerFactory.getLogger(FeatureBuilder.class);

    private List<String> sparseCols;
    private List<String> denseCols;
    private List<String> featureOrder;

    // LabelEncoder: col -> (value -> index)
    private final Map<String, Map<String, Integer>> labelEncoders = new LinkedHashMap<>();

    // MinMaxScaler: col -> {min, scale}  (data_range = max - min)
    private final Map<String, double[]> scalerParams = new LinkedHashMap<>();

    private final ObjectMapper mapper = new ObjectMapper();

    @PostConstruct
    public void init() {
        try {
            InputStream is = getClass().getClassLoader()
                    .getResourceAsStream("python/feature_spec.json");
            if (is == null) {
                throw new RuntimeException("feature_spec.json not found in classpath");
            }
            JsonNode spec = mapper.readTree(is);

            // 1. 解析稀疏特征 (sparse_features)
            sparseCols = new ArrayList<>();
            JsonNode sparseNode = spec.get("sparse_features");
            if (sparseNode != null) {
                var iter = sparseNode.fields();
                while (iter.hasNext()) {
                    var entry = iter.next();
                    String col = entry.getKey();
                    sparseCols.add(col);
                    JsonNode vocab = entry.getValue().get("vocab");
                    Map<String, Integer> mapping = new LinkedHashMap<>();

                    // 方案二核心对齐：0 位置专门预留给未知分类 (unknown/oov)
                    mapping.put("unknown", 0);
                    if (vocab != null) {
                        for (int i = 0; i < vocab.size(); i++) {
                            mapping.put(vocab.get(i).asText(), i + 1);
                        }
                    }
                    labelEncoders.put(col, mapping);
                }
            }

            // 2. 兼容性解析稠密特征及归一化参数 (dense_features)
            denseCols = new ArrayList<>();
            JsonNode denseNode = spec.get("dense_features");
            if (denseNode != null) {
                if (denseNode.isObject()) {
                    var denseIter = denseNode.fields();
                    while (denseIter.hasNext()) {
                        var entry = denseIter.next();
                        String col = entry.getKey();
                        denseCols.add(col);
                        JsonNode paramNode = entry.getValue();
                        double min = 0.0;
                        double scale = 1.0;
                        if (paramNode.isObject()) {
                            min = paramNode.has("min") ? paramNode.get("min").asDouble() : 0.0;
                            scale = paramNode.has("scale") ? paramNode.get("scale").asDouble() : 1.0;
                        } else if (paramNode.isArray() && paramNode.size() >= 2) {
                            min = paramNode.get(0).asDouble();
                            scale = paramNode.get(1).asDouble();
                        }
                        if (scale == 0.0) scale = 1.0;
                        scalerParams.put(col, new double[]{min, scale});
                    }
                } else if (denseNode.isArray()) {
                    for (JsonNode node : denseNode) {
                        String col = node.asText();
                        denseCols.add(col);

                        double min = 0.0;
                        double scale = 1.0;
                        // 查找特征规范中可能存在的其它归一化节点
                        JsonNode scalerNode = spec.get("scaler");
                        if (scalerNode == null) {
                            scalerNode = spec.get("scaler_params");
                        }
                        if (scalerNode != null && scalerNode.has(col)) {
                            JsonNode pNode = scalerNode.get(col);
                            min = pNode.has("min") ? pNode.get("min").asDouble() : 0.0;
                            scale = pNode.has("scale") ? pNode.get("scale").asDouble() : 1.0;
                        }
                        if (scale == 0.0) scale = 1.0;
                        scalerParams.put(col, new double[]{min, scale});
                    }
                }
            }

            // 3. 特征排序规则
            featureOrder = new ArrayList<>();
            JsonNode orderNode = spec.get("feature_order");
            if (orderNode != null) {
                for (JsonNode node : orderNode) {
                    featureOrder.add(node.asText());
                }
            }

            log.info("FeatureBuilder loaded: {} sparse, {} dense, {} total",
                    sparseCols.size(), denseCols.size(), featureOrder.size());

        } catch (Exception e) {
            log.error("Failed to load feature_spec.json", e);
            throw new RuntimeException(e);
        }
    }

    /**
     * 编码单行特征 → float[] (顺序与 feature_order 一致).
     * sparse 特征输出 LabelEncoder 索引（存为 float），dense 特征应用 MinMaxScaler 归一化后输出.
     */
    public float[] encode(Map<String, Object> rawFeatures) {
        float[] encoded = new float[featureOrder.size()];
        for (int i = 0; i < featureOrder.size(); i++) {
            String col = featureOrder.get(i);
            Object raw = rawFeatures.getOrDefault(col, "");
            if (sparseCols.contains(col)) {
                Map<String, Integer> le = labelEncoders.get(col);
                String key = getSparseKey(raw);
                // le.getOrDefault 会在未找到对应 key 时安全返回 0（代表 unknown 占位符）
                encoded[i] = (float) (le != null ? le.getOrDefault(key, 0) : 0);
            } else {
                // dense 特征转换
                double val = 0.0;
                if (raw instanceof Number) {
                    val = ((Number) raw).doubleValue();
                } else if (raw != null && !raw.toString().isEmpty()) {
                    try {
                        val = Double.parseDouble(raw.toString().trim());
                    } catch (NumberFormatException e) {
                        val = 0.0;
                    }
                }

                // 应用归一化: normalized = (value - min) / scale
                if (scalerParams.containsKey(col)) {
                    double[] params = scalerParams.get(col);
                    double min = params[0];
                    double scale = params[1];
                    encoded[i] = (float) ((val - min) / scale);
                } else {
                    encoded[i] = (float) val;
                }
            }
        }
        return encoded;
    }

    /**
     * 辅助方法：健壮地将任意 Java 数据类型序列化为与 Python 词表匹配的 String Key.
     */
    private String getSparseKey(Object raw) {
        if (raw == null) {
            return "unknown";
        }

        // 处理数值类型（如 Long, Integer, BigDecimal, Float, Double 等）
        if (raw instanceof Number) {
            Number num = (Number) raw;
            double d = num.doubleValue();
            // 如果该数实质上是整数（如 1.0, 100.0 等），规整为去除小数点的长整型字符串形式（"1", "100"）
            if (d == Math.floor(d)) {
                return String.valueOf(num.longValue());
            } else {
                return String.valueOf(d);
            }
        }

        String str = raw.toString().trim();
        if (str.isEmpty()) {
            return "unknown";
        }

        // 特殊边界：如果字符串格式因 JDBC 或其他序列化导致带有后缀 ".0"（如 "123.0"），进行剥离以对应 Python 的整数
        if (str.endsWith(".0")) {
            str = str.substring(0, str.length() - 2);
        }

        return str;
    }

    public int getFeatureDim() {
        return featureOrder.size();
    }

    public List<String> getSparseCols() { return sparseCols; }
    public List<String> getDenseCols() { return denseCols; }

    public List<String> getFeatureOrder() {
        return featureOrder;
    }

    public int getVocabSize(String col) {
        Map<String, Integer> le = labelEncoders.get(col);
        return le != null ? le.size() : 0;
    }
}