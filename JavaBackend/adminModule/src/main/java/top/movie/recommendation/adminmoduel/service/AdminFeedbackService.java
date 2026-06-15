package top.movie.recommendation.adminmoduel.service;

import org.springframework.stereotype.Service;
import top.movie.recommendation.adminmoduel.entity.ContentFeedback;
import top.movie.recommendation.adminmoduel.mapper.ContentFeedbackMapper;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AdminFeedbackService {

    private final ContentFeedbackMapper contentFeedbackMapper;

    public AdminFeedbackService(ContentFeedbackMapper contentFeedbackMapper) {
        this.contentFeedbackMapper = contentFeedbackMapper;
    }

    public List<ContentFeedback> getFeedbacksByStatus(int status, int page, int size) {
        int offset = (page - 1) * size;
        return contentFeedbackMapper.findByStatus(status, offset, size);
    }

    public int countByStatus(int status) {
        return contentFeedbackMapper.countByStatus(status);
    }

    public ContentFeedback getById(Integer id) {
        if (id == null) {
            return null;
        }
        return contentFeedbackMapper.findById(id);
    }

    public boolean resolveFeedback(Integer id, Integer adminId) {
        if (id == null || adminId == null) {
            return false;
        }
        return contentFeedbackMapper.resolve(id, adminId, LocalDateTime.now()) > 0;
    }
}
