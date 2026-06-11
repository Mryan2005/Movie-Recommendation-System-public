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
    private Map<String, Map<String, Integer>> labelEncoders = new LinkedHashMap<>();

    // MinMaxScaler: col -> {min, scale}  (data_range = max - min)
    // normalized = (value - min) / scale
    private Map<String, double[]> scalerParams = new LinkedHashMap<>();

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

            // sparse columns
            sparseCols = new ArrayList<>();
            JsonNode sparseNode = spec.get("sparse_features");
            var iter = sparseNode.fields();
            while (iter.hasNext()) {
                var entry = iter.next();
                String col = entry.getKey();
                sparseCols.add(col);
                JsonNode vocab = entry.getValue().get("vocab");
                Map<String, Integer> mapping = new LinkedHashMap<>();
                mapping.put("unknown", 0);
                for (int i = 0; i < vocab.size(); i++) {
                    mapping.put(vocab.get(i).asText(), i + 1);
                }
                labelEncoders.put(col, mapping);
            }

            // dense columns
            denseCols = new ArrayList<>();
            JsonNode denseNode = spec.get("dense_features");
            for (JsonNode node : denseNode) {
                denseCols.add(node.asText());
            }

            // feature order
            featureOrder = new ArrayList<>();
            for (JsonNode node : spec.get("feature_order")) {
                featureOrder.add(node.asText());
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
     * sparse 特征输出 int 索引（存为 float），dense 特征直接输出原始值.
     */
    public float[] encode(Map<String, Object> rawFeatures) {
        float[] encoded = new float[featureOrder.size()];
        for (int i = 0; i < featureOrder.size(); i++) {
            String col = featureOrder.get(i);
            Object raw = rawFeatures.getOrDefault(col, "");
            if (sparseCols.contains(col)) {
                Map<String, Integer> le = labelEncoders.get(col);
                String key = raw != null ? raw.toString() : "";
                encoded[i] = (float) le.getOrDefault(key, 0).intValue();
            } else {
                // dense
                encoded[i] = raw instanceof Number ? ((Number) raw).floatValue() : 0f;
            }
        }
        return encoded;
    }

    public int getFeatureDim() {
        return featureOrder.size();
    }

    public List<String> getSparseCols() { return sparseCols; }
    public List<String> getDenseCols() { return denseCols; }
}
