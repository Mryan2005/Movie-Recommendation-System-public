package top.movie.recommendation.recommendationmodule.service;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FeatureBuilderTest {

    private static final String V2 = """
            {
              "schema_version":2,
              "sparse_features":{
                "movie_id":{"vocab":["7","A.0"],"vocab_size":3},
                "tag":{"vocab":["v.0","1.0"]},
                "user_sentiment":{"vocab":["positive","neutral"]}
              },
              "dense_features":["score","constant"],
              "feature_order":["score","user_sentiment","movie_id","constant","tag"],
              "scaler":{"score":{"min":2,"scale":4},"constant":{"min":9,"scale":1}},
              "defaults":{"movie_id":"unknown","tag":"unknown","user_sentiment":"neutral","score":3,"constant":9}
            }
            """;

    @Test
    void usesModelOrderAndOnlyRemovesDecimalSuffixFromIntegerIds() throws IOException {
        FeatureBuilder builder = load(V2);
        assertEquals(List.of("movie_id", "tag", "user_sentiment"), builder.getSparseCols());
        assertEquals(List.of("score", "constant"), builder.getDenseCols());
        assertEquals(5, builder.getFeatureDim());
        assertEquals(3, builder.getVocabSize("movie_id"));
        assertEquals(0, builder.getVocabSize("score"));
        assertEquals(0, builder.getVocabSize("absent"));
        assertThrows(UnsupportedOperationException.class, () -> builder.getFeatureOrder().clear());
        assertArrayEquals(new float[]{0.5f, 1, 1, 0, 1}, builder.encode(Map.of(
                "movie_id", " 7.0 ", "tag", " v.0 ", "score", "4", "user_sentiment", "positive")));
        assertArrayEquals(new float[]{-1, 2, 2, 1, 2}, builder.encode(Map.of(
                "movie_id", "A.0", "tag", 1.0, "score", -2, "constant", 10)));
    }

    @Test
    void usesDefaultsForMissingValuesAndReservesZeroForUnknownCategories() throws IOException {
        FeatureBuilder builder = load(V2);
        float[] defaults = {0.25f, 2, 0, 0, 0};
        assertArrayEquals(defaults, builder.encode(Map.of()));
        Map<String, Object> missing = new HashMap<>();
        missing.put("user_sentiment", null);
        missing.put("score", null);
        assertArrayEquals(defaults, builder.encode(missing));
        assertArrayEquals(defaults, builder.encode(Map.of("user_sentiment", Double.NaN)));
        for (Object invalid : List.of(" ", "bad", Double.NaN, Float.NEGATIVE_INFINITY)) {
            assertArrayEquals(defaults, builder.encode(Map.of("score", invalid)));
        }
        for (String category : List.of(" ", "unknown", "unseen")) {
            assertArrayEquals(new float[]{0.25f, 0, 0, 0, 0}, builder.encode(Map.of("user_sentiment", category)));
        }
        assertThrows(IllegalArgumentException.class, () -> builder.encode(Map.of("score", Double.MAX_VALUE)));
    }

    @Test
    void legacySpecPreservesVocabOffsetsAndUnscaledValues() throws IOException {
        FeatureBuilder builder = load("""
                {"sparse_features":{"tag":{"vocab":["","v","1"]}},
                 "dense_features":["score","raw"],"scaler_params":{"score":{"min":4,"scale":2}},
                 "feature_order":["tag","score","raw"]}
                """);
        assertArrayEquals(new float[]{2, 1, 95}, builder.encode(Map.of("tag", "v.0", "score", 6, "raw", 95)));
        assertArrayEquals(new float[]{3, -2, 0}, builder.encode(Map.of("tag", 1.0)));
        assertArrayEquals(new float[]{0, -2, 0}, builder.encode(Map.of("tag", " ")));
    }

    @Test
    void legacyDenseObjectSupportsBothParameterForms() throws IOException {
        FeatureBuilder builder = load("""
                {"dense_features":{"x":[2,4],"y":{"min":3,"scale":0}},"feature_order":["y","x"]}
                """);
        assertArrayEquals(new float[]{-2, 0.5f}, builder.encode(Map.of("x", 4, "y", 1)));
    }

    @Test
    void rejectsInconsistentSpecsBeforePrediction() {
        for (String broken : List.of(
                V2.replace("\"schema_version\":2", "\"schema_version\":3"),
                V2.replace("\"scaler\"", "\"omitted\""),
                V2.replace("\"scale\":4", "\"scale\":0"),
                V2.replace("\"scale\":4", "\"scale\":-1"),
                V2.replace("\"min\":9", "\"min\":\"NaN\""),
                V2.replace("\"constant\":9", "\"other\":9"),
                V2.replace("\"user_sentiment\":\"neutral\"", "\"other\":\"neutral\""),
                V2.replace("\"vocab_size\":3", "\"vocab_size\":2"),
                V2.replace("\"A.0\"", "\"7.0\""),
                V2.replace("\"v.0\"", "\"unknown\""),
                V2.replace("\"v.0\"", "\" \""),
                V2.replace("\"score\",\"user_sentiment\"", "\"score\",\"score\""),
                V2.replace("\"score\",\"user_sentiment\"", "\"extra\",\"user_sentiment\""),
                V2.replace("\"score\",\"user_sentiment\"", "\"user_sentiment\""),
                V2.replace("\"score\",\"constant\"", "\"score\",\"tag\""),
                V2.replace("\"schema_version\":2", "\"schema_version\":2,\"model_sha256\":\"invalid\""))) {
            assertThrows(IllegalArgumentException.class, () -> load(broken), broken);
        }
        assertThrows(IOException.class, () -> load(V2 + "{}"));
        assertThrows(IOException.class, () -> load(V2.replace("\"min\":2", "\"min\":2,\"min\":1")));
    }

    private static FeatureBuilder load(String json) throws IOException {
        return new FeatureBuilder(FeatureSpec.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))));
    }
}
