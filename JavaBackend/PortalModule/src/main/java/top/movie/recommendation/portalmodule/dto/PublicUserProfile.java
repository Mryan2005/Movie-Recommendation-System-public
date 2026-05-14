package top.movie.recommendation.portalmodule.dto;

import top.movie.recommendation.portalmodule.model.User;

public record PublicUserProfile(
        Integer id,
        String username,
        String nickname,
        Integer sex,
        Integer age,
        String avatar,
        String city,
        String personalSignature,
        String selfIntroduction
) {
    public static PublicUserProfile from(User user) {
        return new PublicUserProfile(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getSex(),
                user.getAge(),
                user.getAvatar(),
                user.getCity(),
                user.getPersonalSignature(),
                user.getSelfIntroduction()
        );
    }
}
