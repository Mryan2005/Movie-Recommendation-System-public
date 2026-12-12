package top.movie.recommendation.recommendationmodule.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** 一组不可混用的推理资源，显式配置目录时不会退回内置文件。 */
final class ModelResources {

    static final String MODEL = "deepfm_traced.pt";
    private static final String SPEC = "feature_spec.json";
    private final Path directory;

    ModelResources(String directory) {
        this.directory = directory.isBlank() ? null : Path.of(directory).toAbsolutePath().normalize();
    }

    FeatureSpec readSpec() throws IOException {
        try (InputStream input = open(SPEC)) {
            FeatureSpec spec = FeatureSpec.read(input);
            if (directory != null) {
                if (!Files.isRegularFile(directory.resolve(MODEL))) {
                    throw new IOException("Missing external model " + MODEL);
                }
                if (spec.modelSha256() == null) {
                    throw new IllegalStateException("External feature_spec.json requires model_sha256");
                }
            }
            return spec;
        }
    }

    InputStream openModel() throws IOException {
        return open(MODEL);
    }

    private InputStream open(String file) throws IOException {
        if (directory != null) {
            return Files.newInputStream(directory.resolve(file));
        }
        InputStream stream = ModelResources.class.getResourceAsStream("/python/" + file);
        if (stream == null) {
            throw new IOException("Missing classpath resource python/" + file);
        }
        return stream;
    }
}
