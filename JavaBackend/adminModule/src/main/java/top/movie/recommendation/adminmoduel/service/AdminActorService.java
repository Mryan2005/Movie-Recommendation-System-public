package top.movie.recommendation.adminmoduel.service;

import org.springframework.stereotype.Service;
import top.movie.recommendation.adminmoduel.entity.Actor;
import top.movie.recommendation.adminmoduel.mapper.ActorMapper;

import java.util.List;

@Service
public class AdminActorService {
    private final ActorMapper actorMapper;

    public AdminActorService(ActorMapper actorMapper) {
        this.actorMapper = actorMapper;
    }

    public List<Actor> getActors() {
        return actorMapper.findAll();
    }

    public Actor getActor(Integer id) {
        if (id == null) {
            return null;
        }
        return actorMapper.findById(id);
    }

    public boolean createActor(Actor actor) {
        if (actor == null) {
            return false;
        }
        return actorMapper.insertActor(actor) > 0;
    }

    public boolean updateActor(Actor actor) {
        if (actor == null || actor.getId() == null) {
            return false;
        }
        return actorMapper.updateActor(actor) > 0;
    }

    public boolean deleteActor(Integer id) {
        if (id == null) {
            return false;
        }
        return actorMapper.deleteById(id) > 0;
    }
}
