package top.movie.recommendation.portalmodule.dto;

import top.movie.recommendation.portalmodule.model.User;

public record AuthUser(
        Integer id,
        String username,
        String nickname,
        String email,
        Integer sex,
        Integer age,
        String avatar,
        String city,
        String personalSignature,
        String selfIntroduction
) {

    public static AuthUser from(User user) {
        return new AuthUser(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getEmail(),
                user.getSex(),
                user.getAge(),
                user.getAvatar(),
                user.getCity(),
                user.getPersonalSignature(),
                user.getSelfIntroduction()
        );
    }
}
