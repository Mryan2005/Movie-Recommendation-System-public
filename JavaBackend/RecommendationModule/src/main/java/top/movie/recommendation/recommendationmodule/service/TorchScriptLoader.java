package top.movie.recommendation.recommendationmodule.service;

import ai.djl.MalformedModelException;
import ai.djl.Model;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** 每次加载仅使用自己的临时副本，校验和加载的始终是同一份模型文件。 */
final class TorchScriptLoader {
    private TorchScriptLoader() {
    }

    static Model load(ModelResources resources, String expectedHash) throws IOException, MalformedModelException {
        Model model = null;
        try (ModelCopy copy = new ModelCopy(Files.createTempDirectory("deepfm-"))) {
            copy.extract(resources, expectedHash);
            model = Model.newInstance("deepfm", "PyTorch");
            model.load(copy.directory(), ModelResources.MODEL);
            return model;
        } catch (Exception | Error failure) {
            if (model != null) {
                model.close();
            }
            throw failure;
        }
    }

    private record ModelCopy(Path directory) implements AutoCloseable {
        void extract(ModelResources resources, String expectedHash) throws IOException {
            MessageDigest digest = sha256();
            try (InputStream input = resources.openModel()) {
                Files.copy(new DigestInputStream(input, digest), directory.resolve(ModelResources.MODEL));
            }
            if (expectedHash != null && !expectedHash.equalsIgnoreCase(HexFormat.of().formatHex(digest.digest()))) {
                throw new IllegalStateException("TorchScript model does not match feature_spec.json model_sha256");
            }
        }

        private static MessageDigest sha256() {
            try {
                return MessageDigest.getInstance("SHA-256");
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("SHA-256 is unavailable", e);
            }
        }

        @Override
        public void close() throws IOException {
            Files.deleteIfExists(directory.resolve(ModelResources.MODEL));
            Files.deleteIfExists(directory);
        }
    }
}
