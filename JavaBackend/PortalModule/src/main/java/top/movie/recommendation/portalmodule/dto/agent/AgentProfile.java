package top.movie.recommendation.portalmodule.dto.agent;

import top.movie.recommendation.portalmodule.model.Agent;

public record AgentProfile(
        Integer id,
        String username,
        String nickname,
        Integer age,
        Integer gender,
        String occupation,
        String interestsJson,
        String favoriteGenres,
        String dislikedGenres,
        String email
) {

    public static AgentProfile from(Agent agent) {
        return new AgentProfile(
                agent.getId(),
                agent.getUsername(),
                agent.getNickname(),
                agent.getAge(),
                agent.getGender(),
                agent.getOccupation(),
                agent.getInterestsJson(),
                agent.getFavoriteGenres(),
                agent.getDislikedGenres(),
                agent.getEmail()
        );
    }
}
