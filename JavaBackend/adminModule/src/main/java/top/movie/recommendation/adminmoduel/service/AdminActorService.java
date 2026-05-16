package top.movie.recommendation.adminmoduel.service;

import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import top.movie.recommendation.adminmoduel.entity.Actor;
import top.movie.recommendation.adminmoduel.mapper.ActorMapper;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    public List<Actor> getActors(int page, int size) {
        return actorMapper.findPage((page - 1) * size, size);
    }

    public int getTotalCount() {
        return actorMapper.countAll();
    }

    public List<Actor> searchActors(String keyword, int page, int size) {
        return actorMapper.searchByName(keyword, (page - 1) * size, size);
    }

    public int getSearchCount(String keyword) {
        return actorMapper.countByName(keyword);
    }

    public int deleteActors(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        actorMapper.deleteRatingRefs(ids);
        actorMapper.deleteMovieRefs(ids);
        return actorMapper.deleteByIds(ids);
    }

    public int importCsv(MultipartFile file) throws IOException, CsvValidationException {
        List<Actor> actors = new ArrayList<>();
        try (CSVReader reader = new CSVReader(new InputStreamReader(file.getInputStream(), "UTF-8"))) {
            String[] header = reader.readNext();
            if (header == null) {
                return 0;
            }
            Map<String, Integer> idx = buildHeaderIndex(header);
            String[] row;
            while ((row = reader.readNext()) != null) {
                Actor actor = new Actor();
                actor.setName(getVal(row, idx, "name"));
                actor.setIntroduction(getVal(row, idx, "introduction"));
                actor.setImageUrl(getVal(row, idx, "image_url"));
                if (!actor.getName().isBlank()) {
                    actors.add(actor);
                }
            }
        }
        int count = 0;
        for (Actor actor : actors) {
            if (actorMapper.insertActor(actor) > 0) {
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
