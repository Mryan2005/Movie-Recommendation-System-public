package top.movie.recommendation.recommendationmodule.service;

import ai.djl.ndarray.types.Shape;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class InferenceServiceTest {
    private static final List<FeatureColumn> COLUMNS = List.of(
            new FeatureColumn.Dense("rating", 0, 1, 0),
            new FeatureColumn.Sparse("movie_id", Map.of("7", 1), "unknown", false)
    );
    private static final String BASELINE_HASH = "f6ae696f11cf9950cee95e6afaf3d33feae1c5afd33e1e0e183cd85853cec51c";
    private static final FeatureBuilder builder = new FeatureBuilder();
    private static String modelHash;
    private static boolean baseline;

    /** 只有随仓库发布的旧模型才使用固定向量和评分，重新训练后仍验证通用约束。 */
    @BeforeAll
    static void init() throws Exception {
        builder.init();
        var digest = MessageDigest.getInstance("SHA-256");
        try (var model = InferenceServiceTest.class.getResourceAsStream("/python/deepfm_traced.pt");
             var spec = InferenceServiceTest.class.getResourceAsStream("/python/feature_spec.json")) {
            assertNotNull(model);
            assertNotNull(spec);
            new DigestInputStream(model, digest).transferTo(OutputStream.nullOutputStream());
            modelHash = HexFormat.of().formatHex(digest.digest());
            int version = new ObjectMapper().readTree(spec).path("schema_version").asInt(1);
            baseline = version == 1 && BASELINE_HASH.equals(modelHash);
        }
    }

    @Test
    void flattensInRowOrderAndRejectsInvalidFeaturesBeforeNativeCalls() {
        float[][] valid = {{3, 0}, {-2, 1}};
        assertArrayEquals(new float[]{3, 0, -2, 1}, PredictionBatch.of(valid, COLUMNS).values());
        assertThrows(IllegalArgumentException.class, () -> PredictionBatch.of(null, COLUMNS));
        assertThrows(IllegalArgumentException.class, () -> PredictionBatch.of(new float[0][], COLUMNS));
        for (float[] row : new float[][]{null, {}, {3}, {1, 0, 0}, {Float.NaN, 1}, {Float.POSITIVE_INFINITY, 1},
                {3, -1}, {3, 0.5f}, {3, 2}, {3, Float.NaN}}) {
            assertThrows(IllegalArgumentException.class,
                    () -> PredictionBatch.of(new float[][]{valid[0], row}, COLUMNS));
        }
    }

    @Test
    void requiresExactlyOneFiniteScorePerInputRow() {
        float[] scores = {1, 2};
        assertArrayEquals(scores, PredictionBatch.ratings(2, new Shape(2), scores));
        assertArrayEquals(scores, PredictionBatch.ratings(2, new Shape(2, 1), scores));
        assertThrows(IllegalStateException.class, () -> PredictionBatch.ratings(2, new Shape(1, 2), scores));
        assertThrows(IllegalStateException.class, () -> PredictionBatch.ratings(3, new Shape(3), scores));
        assertThrows(IllegalStateException.class,
                () -> PredictionBatch.ratings(1, new Shape(1), new float[]{Float.NaN}));
    }

    @Test
    void rejectsWrongModelHashBeforeInitializingDjl() throws IOException {
        String json = """
                {"dense_features":["a"], "feature_order":["a"], "model_sha256":"%s"}
                """.formatted("0".repeat(64));
        FeatureSpec spec = FeatureSpec.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
        InferenceService service = new InferenceService(new FeatureBuilder(spec));
        assertTrue(assertThrows(IllegalStateException.class, service::init).getMessage().contains("model_sha256"));
        assertFalse(service.isHealthy());
        assertThrows(IllegalStateException.class, () -> service.predict(new float[]{1}));
        service.cleanup();
    }

    @Test
    @EnabledIfSystemProperty(named = "djl.integration", matches = "true")
    void bundledTorchScriptScoresConsistentlyAndClosesCleanly() {
        InferenceService service = new InferenceService(builder);
        float[][] rows = syntheticRows();
        try {
            service.init();
            service.init();
            assertTrue(service.isHealthy());
            float[] scores = service.predict(rows);
            assertEquals(rows.length, scores.length);
            for (int i = 0; i < rows.length; i++) {
                assertTrue(Float.isFinite(scores[i]));
                assertEquals(scores[i], service.predict(rows[i]), 1e-5f);
            }
            if (baseline) {
                assertArrayEquals(new float[]{0.85870934f, 4.6445394f, 2.246941f}, scores, 1e-5f);
            }
            assertThrows(IllegalArgumentException.class, () -> service.predict(new float[0]));
        } finally {
            service.cleanup();
        }
        service.cleanup();
        assertFalse(service.isHealthy());
        assertThrows(IllegalStateException.class, () -> service.predict(rows));
    }

    @Test
    void bundledSpecProducesValidFeaturesAndMatchesDeclaredHash() {
        String declared = builder.specification().modelSha256();
        if (declared != null) {
            assertTrue(modelHash.equalsIgnoreCase(declared));
        }
        float[][] rows = syntheticRows();
        for (float[] row : rows) {
            assertEquals(builder.getFeatureDim(), row.length);
        }
        PredictionBatch.of(rows, builder.specification().columns());
        if (!baseline) {
            return;
        }
        assertArrayEquals(new float[24], rows[0]);
        assertArrayEquals(new float[]{1, 1, 0, 2, 1, 0, 0, 0, 0, 0, 0, 0,
                3, 0, 0, 0, 0, 3.5f, 0, 0, 95, 0, 0, 0}, rows[1]);
        assertArrayEquals(new float[]{0, 2, 2, 0, 0, 0, 2, 0, 0, 1, 0, 0,
                0, 0, 7, 0, 0, 0, 0, 0, 0, 0, 0, -2}, rows[2]);
    }

    @Test
    @EnabledIfSystemProperty(named = "djl.integration", matches = "true")
    void verifiedExternalModelSupportsConcurrentBatches(@TempDir Path directory) throws Exception {
        ObjectMapper json = new ObjectMapper();
        try (var source = InferenceServiceTest.class.getResourceAsStream("/python/feature_spec.json");
             var model = InferenceServiceTest.class.getResourceAsStream("/python/deepfm_traced.pt")) {
            ObjectNode spec = (ObjectNode) json.readTree(source);
            spec.put("model_sha256", modelHash);
            json.writeValue(directory.resolve("feature_spec.json").toFile(), spec);
            Files.copy(model, directory.resolve("deepfm_traced.pt"));
        }
        InferenceService service = new InferenceService(new FeatureBuilder(directory.toString()));
        float[][] rows = syntheticRows();
        try (var pool = Executors.newFixedThreadPool(2)) {
            service.init();
            var batch = pool.submit(() -> service.predict(rows));
            var single = pool.submit(() -> service.predict(rows[1]));
            float[] scores = batch.get();
            assertEquals(rows.length, scores.length);
            assertEquals(scores[1], single.get(), 1e-5f);
        } finally {
            service.cleanup();
        }
    }

    @Test
    void externalDirectoryMustHaveBothFilesAndNeverFallsBackToBundledModel(@TempDir Path directory) throws IOException {
        FeatureBuilder external = new FeatureBuilder(directory.toString());
        assertThrows(IllegalStateException.class, external::init);
        String json = """
                {"dense_features":["x"], "feature_order":["x"], "model_sha256":"%s"}
                """.formatted(modelHash);
        Files.writeString(directory.resolve("feature_spec.json"), json);
        assertThrows(IllegalStateException.class, external::init);
        Files.writeString(directory.resolve("deepfm_traced.pt"), "wrong model");
        external.init();
        assertEquals(List.of("x"), external.getFeatureOrder());
        InferenceService service = new InferenceService(external);
        assertTrue(assertThrows(IllegalStateException.class, service::init).getMessage().contains("model_sha256"));
        assertFalse(service.isHealthy());
    }

    @Test
    void externalDirectoryRequiresModelChecksum(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("feature_spec.json"), """
                {"dense_features":["x"], "feature_order":["x"]}
                """);
        Files.writeString(directory.resolve("deepfm_traced.pt"), "unchecked model");
        FeatureBuilder external = new FeatureBuilder(directory.toString());
        assertTrue(assertThrows(IllegalStateException.class, external::init).getMessage().contains("model_sha256"));
    }

    @Test
    void trainingWeightsWithoutTorchScriptExportAreNotDeployable() {
        String json = """
                {"schema_version":2, "dense_features":["x"], "feature_order":["x"],
                 "scaler":{"x":{"min":0,"scale":1}}, "defaults":{"x":0}, "weights_sha256":"%s"}
                """.formatted("0".repeat(64));
        var input = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> FeatureSpec.read(input)).getMessage().contains("model_sha256"));
    }

    private float[][] syntheticRows() {
        if (!baseline) {
            Map<String, Object> unknown = new HashMap<>();
            builder.getSparseCols().forEach(name -> unknown.put(name, "__out_of_vocabulary__"));
            return new float[][]{builder.encode(Map.of()), builder.encode(unknown)};
        }
        return new float[][]{
                builder.encode(Map.of()),
                builder.encode(Map.of("user_id", 1, "movie_id", "1775.0", "main_type", "电影", "language", "英语",
                        "user_avg_rating", 3.0, "movie_avg_rating", 3.5, "runtime", 95)),
                builder.encode(Map.of("user_id", 99999, "movie_id", "1897", "genre", "悬疑 / 恐怖", "country_region", "日本",
                        "user_fav_actor_count", 7, "user_sentiment", "positive", "genre_dislike_match_score", -2))
        };
    }
}
