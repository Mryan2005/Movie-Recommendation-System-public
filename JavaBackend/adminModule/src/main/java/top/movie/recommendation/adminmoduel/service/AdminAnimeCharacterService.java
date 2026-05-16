package top.movie.recommendation.adminmoduel.service;

import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import top.movie.recommendation.adminmoduel.entity.AnimeCharacter;
import top.movie.recommendation.adminmoduel.mapper.AnimeCharacterMapper;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    public List<AnimeCharacter> getCharacters(int page, int size) {
        return animeCharacterMapper.findPage((page - 1) * size, size);
    }

    public int getTotalCount() {
        return animeCharacterMapper.countAll();
    }

    public List<AnimeCharacter> searchCharacters(String keyword, int page, int size) {
        return animeCharacterMapper.searchByName(keyword, (page - 1) * size, size);
    }

    public int getSearchCount(String keyword) {
        return animeCharacterMapper.countByName(keyword);
    }

    public int deleteCharacters(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        animeCharacterMapper.deleteRatingRefs(ids);
        animeCharacterMapper.deleteMovieRefs(ids);
        return animeCharacterMapper.deleteByIds(ids);
    }

    public int importCsv(MultipartFile file) throws IOException, CsvValidationException {
        List<AnimeCharacter> characters = new ArrayList<>();
        try (CSVReader reader = new CSVReader(new InputStreamReader(file.getInputStream(), "UTF-8"))) {
            String[] header = reader.readNext();
            if (header == null) {
                return 0;
            }
            Map<String, Integer> idx = buildHeaderIndex(header);
            String[] row;
            while ((row = reader.readNext()) != null) {
                AnimeCharacter c = new AnimeCharacter();
                c.setCharacterUrl(getVal(row, idx, "character_url"));
                c.setName(getVal(row, idx, "name"));
                c.setAttributes(getVal(row, idx, "attributes"));
                c.setContent(getVal(row, idx, "content"));
                c.setImageUrl(getVal(row, idx, "image_url"));
                if (!c.getName().isBlank()) {
                    characters.add(c);
                }
            }
        }
        int count = 0;
        for (AnimeCharacter c : characters) {
            if (animeCharacterMapper.insertAnimeCharacter(c) > 0) {
                count++;
            }
        }
        return count;
    }

    private Map<String, Integer> buildHeaderIndex(String[] header) {
        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < header.length; i++) {
            String h = header[i].trim();
            if (h.startsWith("﻿")) {
                h = h.substring(1);
            }
            idx.put(h.toLowerCase(), i);
        }
        return idx;
    }

    private String getVal(String[] row, Map<String, Integer> idx, String col) {
        Integer i = idx.get(col);
        if (i == null || i >= row.length) {
            return "";
        }
        String v = row[i];
        return (v == null || v.isBlank()) ? "" : v.trim();
    }
}
