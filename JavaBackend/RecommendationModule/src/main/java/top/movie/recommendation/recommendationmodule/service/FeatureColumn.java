package top.movie.recommendation.recommendationmodule.service;

import java.util.Map;
import java.util.regex.Pattern;

/** 一列已编译的特征。推理时无需再查找列类型或缩放参数。 */
interface FeatureColumn {
    String name();

    float encode(Object value);

    /** 稠密列返回零，稀疏列的范围包括索引零。 */
    default int vocabSize() {
        return 0;
    }

    record Sparse(String name, Map<String, Integer> vocab, String fallback, boolean legacy) implements FeatureColumn {
        private static final Pattern DECIMAL_ID = Pattern.compile("[+-]?[0-9]+\\.0");

        @Override
        public int vocabSize() {
            return vocab.size() + 1;
        }

        @Override
        public float encode(Object value) {
            boolean missing = value == null || value instanceof Number n && !Double.isFinite(n.doubleValue());
            String key = key(name, missing ? fallback : value, legacy);
            if (key.isEmpty() || key.equals("unknown")) {
                return 0;
            }
            return vocab.getOrDefault(key, 0);
        }

        /** 旧版所有列都会去除 .0。新版仅对整数 ID 做此处理，保留类别名称中的后缀。 */
        static String key(String name, Object value, boolean legacy) {
            if (legacy && value instanceof Number number) {
                double d = number.doubleValue();
                return d == Math.floor(d) ? Long.toString(number.longValue()) : Double.toString(d);
            }
            String text = value.toString().strip();
            if (text.endsWith(".0") && (legacy || name.endsWith("_id") && DECIMAL_ID.matcher(text).matches())) {
                return text.substring(0, text.length() - 2);
            }
            return text;
        }
    }

    record Dense(String name, double min, double scale, double fallback) implements FeatureColumn {
        @Override
        public float encode(Object value) {
            double raw = asNumber(value);
            if (!Double.isFinite(raw)) {
                raw = fallback;
            }
            float scaled = (float) ((raw - min) / scale);
            if (!Float.isFinite(scaled)) {
                throw new IllegalArgumentException("Non-finite normalized feature " + name);
            }
            return scaled;
        }

        private double asNumber(Object value) {
            if (value == null) {
                return fallback;
            }
            if (value instanceof Number number) {
                return number.doubleValue();
            }
            try {
                return Double.parseDouble(value.toString().strip());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
    }
}
