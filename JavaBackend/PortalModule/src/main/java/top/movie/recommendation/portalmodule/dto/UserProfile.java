package top.movie.recommendation.portalmodule.dto;

import top.movie.recommendation.portalmodule.model.User;

public record UserProfile(
        Integer id,
        String username,
        String nickname,
        String email,
        Integer sex,
        Integer age,
        String avatar,
        String city,
        String personalSignature,
        String selfIntroduction,
        String favoriteGenres,
        String dislikedGenres,
        Boolean isPublic,
        Boolean useForRecommendation
) {

    public static UserProfile from(User user) {
        return new UserProfile(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getEmail(),
                user.getSex(),
                user.getAge(),
                user.getAvatar(),
                user.getCity(),
                user.getPersonalSignature(),
                user.getSelfIntroduction(),
                user.getFavoriteGenres(),
                user.getDislikedGenres(),
                user.getIsPublic(),
                user.getUseForRecommendation()
        );
    }
}
