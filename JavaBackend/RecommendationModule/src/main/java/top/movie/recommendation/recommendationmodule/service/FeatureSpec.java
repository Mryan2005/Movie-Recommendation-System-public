package top.movie.recommendation.recommendationmodule.service;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** 加载训练端导出的规范，所有列名、参数及顺序在首次推理前完成校验。 */
record FeatureSpec(List<String> sparseCols, List<String> denseCols, List<String> featureOrder,
                   List<FeatureColumn> columns, String modelSha256) {

    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    static FeatureSpec read(InputStream input) throws IOException {
        JsonNode root = JSON.readTree(input);
        require(root != null && root.isObject(), "expected a JSON object");
        JsonNode version = root.path("schema_version");
        require(version.isMissingNode() || version.isIntegralNumber()
                && (version.asText().equals("1") || version.asText().equals("2")), "invalid schema_version");
        boolean legacy = version.asInt(1) == 1;
        JsonNode defaults = root.path("defaults");
        require(defaults.isObject() || legacy && defaults.isMissingNode(), "invalid defaults");

        Map<String, FeatureColumn> byName = new HashMap<>();
        List<String> sparseCols = readSparse(root.path("sparse_features"), defaults, legacy, byName);
        List<String> denseCols = readDense(root, defaults, legacy, byName);
        List<String> order = names(root.path("feature_order"), "feature_order");
        require(!order.isEmpty() && new HashSet<>(order).equals(byName.keySet()), "feature_order does not match columns");

        JsonNode hash = root.path("model_sha256");
        require(legacy || !root.has("weights_sha256") || !hash.isMissingNode(),
                "training weights require a TorchScript export with model_sha256");
        require(hash.isMissingNode() || hash.isTextual() && hash.textValue().matches("[0-9a-fA-F]{64}"),
                "invalid model_sha256");
        return new FeatureSpec(sparseCols, denseCols, order, order.stream().map(byName::get).toList(), hash.textValue());
    }

    private static List<String> readSparse(JsonNode sparse, JsonNode defaults, boolean legacy,
                                           Map<String, FeatureColumn> byName) {
        require(sparse.isObject() || sparse.isMissingNode(), "invalid sparse_features");
        List<String> names = new ArrayList<>();
        for (var entry : sparse.properties()) {
            String name = entry.getKey();
            require(!name.isBlank(), "blank sparse column");
            Map<String, Integer> indices = vocabulary(name, entry.getValue(), legacy);
            JsonNode fallback = defaults.path(name);
            require(fallback.isTextual() || fallback.isNumber() || legacy && fallback.isMissingNode(),
                    "invalid default for " + name);
            byName.put(name, new FeatureColumn.Sparse(name, indices, fallback.asText("unknown"), legacy));
            names.add(name);
        }
        return List.copyOf(names);
    }

    private static Map<String, Integer> vocabulary(String name, JsonNode spec, boolean legacy) {
        JsonNode vocab = spec.path("vocab");
        require(vocab.isArray(), "invalid vocab for " + name);
        JsonNode size = spec.path("vocab_size");
        if (!size.isMissingNode()) {
            require(size.isIntegralNumber() && size.canConvertToInt(), "invalid vocab_size for " + name);
            require(legacy ? size.intValue() > vocab.size() : size.intValue() == vocab.size() + 1,
                    "incorrect vocab_size for " + name);
        }

        Map<String, Integer> indices = new HashMap<>();
        for (int i = 0; i < vocab.size(); i++) {
            JsonNode token = vocab.get(i);
            require(token.isTextual() || token.isNumber(), "invalid vocab entry for " + name);
            // 原模型含空词条，必须保留原位置，否则后续所有嵌入都会偏移。
            String key = legacy ? token.asText() : FeatureColumn.Sparse.key(name, token.asText(), false);
            require(legacy || !key.isEmpty() && !key.equals("unknown"), "reserved vocab entry for " + name);
            require(indices.put(key, i + 1) == null, "duplicate vocab entry for " + name);
        }
        return Map.copyOf(indices);
    }

    private static List<String> readDense(JsonNode root, JsonNode defaults, boolean legacy,
                                          Map<String, FeatureColumn> byName) {
        JsonNode dense = root.path("dense_features");
        JsonNode scaler = root.path("scaler");
        List<String> names;
        if (legacy && dense.isObject()) {
            scaler = dense;
            names = new ArrayList<>();
            for (var entry : dense.properties()) {
                names.add(entry.getKey());
            }
        } else {
            names = dense.isMissingNode() ? List.of() : names(dense, "dense_features");
            if (legacy && scaler.isMissingNode()) {
                scaler = root.path("scaler_params");
            }
        }
        require(scaler.isObject() || legacy && scaler.isMissingNode(), "invalid scaler");
        for (String name : names) {
            require(!name.isBlank() && !byName.containsKey(name), "invalid or duplicate dense column " + name);
            JsonNode params = scaler.path(name);
            boolean pair = legacy && params.isArray() && params.size() >= 2;
            require(params.isObject() || pair || legacy && params.isMissingNode(), "invalid scaler for " + name);
            double min = number(pair ? params.get(0) : params.path("min"), name, legacy, 0);
            double scale = number(pair ? params.get(1) : params.path("scale"), name, legacy, 1);
            if (legacy && scale == 0) {
                scale = 1;
            }
            require(scale > 0, "non-positive scale for " + name);
            double fallback = number(defaults.path(name), name, legacy, 0);
            byName.put(name, new FeatureColumn.Dense(name, min, scale, fallback));
        }
        return List.copyOf(names);
    }

    private static double number(JsonNode node, String name, boolean legacy, double fallback) {
        if (legacy && node.isMissingNode()) {
            return fallback;
        }
        require(node.isNumber() && Double.isFinite(node.doubleValue()), "invalid numeric parameter for " + name);
        return node.doubleValue();
    }

    private static List<String> names(JsonNode array, String field) {
        require(array.isArray(), "invalid " + field);
        List<String> names = new ArrayList<>();
        for (JsonNode node : array) {
            require(node.isTextual() && !node.textValue().isBlank(), "invalid name in " + field);
            names.add(node.textValue());
        }
        require(new HashSet<>(names).size() == names.size(), "duplicate name in " + field);
        return List.copyOf(names);
    }

    private static void require(boolean condition, String error) {
        if (!condition) {
            throw new IllegalArgumentException("Invalid feature_spec.json: " + error);
        }
    }
}
