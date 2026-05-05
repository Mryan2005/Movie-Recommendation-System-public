package top.movie.recommendation.adminmoduel.service;

import org.springframework.stereotype.Service;
import top.movie.recommendation.adminmoduel.entity.AnimeCharacter;
import top.movie.recommendation.adminmoduel.mapper.AnimeCharacterMapper;

import java.util.List;

@Service
public class AdminAnimeCharacterService {
    private final AnimeCharacterMapper animeCharacterMapper;

    public AdminAnimeCharacterService(AnimeCharacterMapper animeCharacterMapper) {
        this.animeCharacterMapper = animeCharacterMapper;
    }

    public List<AnimeCharacter> getCharacters() {
        return animeCharacterMapper.findAll();
    }

    public AnimeCharacter getCharacter(Integer id) {
        if (id == null) {
            return null;
        }
        return animeCharacterMapper.findById(id);
    }

    public boolean createCharacter(AnimeCharacter character) {
        if (character == null) {
            return false;
        }
        return animeCharacterMapper.insertAnimeCharacter(character) > 0;
    }

    public boolean updateCharacter(AnimeCharacter character) {
        if (character == null || character.getId() == null) {
            return false;
        }
        return animeCharacterMapper.updateAnimeCharacter(character) > 0;
    }

    public boolean deleteCharacter(Integer id) {
        if (id == null) {
            return false;
        }
        return animeCharacterMapper.deleteById(id) > 0;
    }
}
