package top.movie.recommendation.portalmodule.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import top.movie.recommendation.portalmodule.dto.SearchResultItem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SearchService {
    private static final Logger log = LoggerFactory.getLogger(SearchService.class);
    private static final int MAX_RESULTS_PER_TYPE = 20;
    private static final Pattern DOUBAN_ID_PATTERN = Pattern.compile("/subject/(\\d+)/?");
    private static final Pattern YEAR_PATTERN = Pattern.compile("(\\d{4})");

    private final ObjectMapper objectMapper;

    private volatile boolean loaded;
    private List<SearchResultItem> movieItems = List.of();
    private List<SearchResultItem> actorItems = List.of();
    private List<SearchResultItem> roleItems = List.of();

    public SearchService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String normalizeType(String type) {
        if (type == null || type.isBlank()) {
            return "all";
        }
        String normalized = type.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "movie", "actor", "role", "all" -> normalized;
            default -> "all";
        };
    }

    public List<SearchResultItem> search(String query, String type) {
        ensureLoaded();
        String keyword = query == null ? "" : query.trim();
        if (keyword.isEmpty()) {
            return List.of();
        }

        String normalizedType = normalizeType(type);
        String normalizedKeyword = keyword.toLowerCase(Locale.ROOT);

        List<SearchResultItem> results = new ArrayList<>();
        if ("all".equals(normalizedType) || "movie".equals(normalizedType)) {
            results.addAll(filter(movieItems, normalizedKeyword));
        }
        if ("all".equals(normalizedType) || "actor".equals(normalizedType)) {
            results.addAll(filter(actorItems, normalizedKeyword));
        }
        if ("all".equals(normalizedType) || "role".equals(normalizedType)) {
            results.addAll(filter(roleItems, normalizedKeyword));
        }
        return results;
    }

    private List<SearchResultItem> filter(List<SearchResultItem> items, String keyword) {
        List<SearchResultItem> results = new ArrayList<>();
        for (SearchResultItem item : items) {
            String haystack = String.join(" ",
                    safe(item.title()),
                    safe(item.subtitle()),
                    safe(item.description())
            ).toLowerCase(Locale.ROOT);
            if (haystack.contains(keyword)) {
                results.add(item);
            }
            if (results.size() >= MAX_RESULTS_PER_TYPE) {
                break;
            }
        }
        return results;
    }

    private void ensureLoaded() {
        if (loaded) {
            return;
        }
        synchronized (this) {
            if (loaded) {
                return;
            }
            movieItems = loadMovies();
            actorItems = loadActors(movieItems);
            roleItems = loadRoles();
            loaded = true;
            log.info("Search data loaded: movies={}, actors={}, roles={}",
                    movieItems.size(), actorItems.size(), roleItems.size());
        }
    }

    private List<SearchResultItem> loadMovies() {
        Optional<Path> path = resolveDataPath("PythonBackend/douban_stories.json");
        if (path.isEmpty()) {
            log.warn("Movie search data not found: PythonBackend/douban_stories.json");
            return List.of();
        }

        try {
            JsonNode root = objectMapper.readTree(Files.newBufferedReader(path.get(), StandardCharsets.UTF_8));
            if (!root.isArray()) {
                return List.of();
            }

            List<SearchResultItem> items = new ArrayList<>();
            for (JsonNode node : root) {
                String title = text(node, "title");
                if (title.isBlank()) {
                    continue;
                }
                String url = text(node, "url");
                String id = doubanId(url).orElse("movie-" + stableId(title));
                String mainType = text(node, "main_type");
                JsonNode attributes = node.path("attributes");
                String year = firstYear(title + " " + text(attributes, "上映日期") + " " + text(attributes, "首播"));
                String genres = joinNodeValues(attributes.path("类型"), " / ");
                String country = text(attributes, "制片国家/地区");
                String subtitle = compactJoin(" / ", year, mainType, genres, country);
                String description = abbreviate(text(node, "synopsis"), 180);

                items.add(new SearchResultItem(
                        id,
                        "movie",
                        title,
                        subtitle,
                        description,
                        "/movie/" + id
                ));
            }
            return items;
        } catch (IOException e) {
            log.warn("Failed to read movie search data from {}", path.get(), e);
            return List.of();
        }
    }

    private List<SearchResultItem> loadActors(List<SearchResultItem> movies) {
        Map<String, ActorAggregate> actors = new LinkedHashMap<>();

        putActor(actors, "蒂莫西·柴勒梅德", "美国演员 / 沙丘2 / 旺卡",
                "凭借《请以你的名字呼唤我》《沙丘》等作品被观众熟知。", "paul");
        putActor(actors, "小罗伯特·唐尼", "美国演员 / 制片人",
                "凭借《钢铁侠》系列和《奥本海默》等作品获得广泛关注。", "downey");
        putActor(actors, "杨紫琼", "马来西亚演员 / 制片人",
                "以《卧虎藏龙》《瞬息全宇宙》等作品闻名。", "michelle");

        Optional<Path> path = resolveDataPath("PythonBackend/douban_stories.json");
        if (path.isEmpty()) {
            return toActorItems(actors);
        }

        try {
            JsonNode root = objectMapper.readTree(Files.newBufferedReader(path.get(), StandardCharsets.UTF_8));
            if (!root.isArray()) {
                return toActorItems(actors);
            }
            for (JsonNode movie : root) {
                String movieTitle = text(movie, "title");
                for (JsonNode celebrity : movie.path("celebrities")) {
                    String name = text(celebrity, "name");
                    if (name.isBlank()) {
                        continue;
                    }
                    String role = text(celebrity, "role");
                    ActorAggregate actor = actors.computeIfAbsent(name,
                            key -> new ActorAggregate("actor-" + stableId(key), key));
                    actor.addWork(compactJoin(" / ", role, movieTitle));
                }
            }
        } catch (IOException e) {
            log.warn("Failed to read actor data from movie JSON {}", path.get(), e);
        }

        return toActorItems(actors);
    }

    private List<SearchResultItem> loadRoles() {
        Optional<Path> path = resolveDataPath("PythonBackend/anime_characters_poetic.json");
        if (path.isEmpty()) {
            log.warn("Role search data not found: PythonBackend/anime_characters_poetic.json");
            return List.of();
        }

        try {
            JsonNode root = objectMapper.readTree(Files.newBufferedReader(path.get(), StandardCharsets.UTF_8));
            if (!root.isArray()) {
                return List.of();
            }

            List<SearchResultItem> items = new ArrayList<>();
            for (JsonNode anime : root) {
                String sourceTitle = text(anime, "title");
                for (JsonNode character : anime.path("anibase_characters")) {
                    String name = text(character, "name");
                    if (name.isBlank()) {
                        continue;
                    }
                    String attributes = text(character, "attributes");
                    String content = text(character, "content");
                    String id = "role-" + stableId(sourceTitle + ":" + name);
                    String subtitle = compactJoin(" / ", sourceTitle, firstLine(attributes));
                    String description = abbreviate(content.isBlank() ? attributes : content, 180);

                    items.add(new SearchResultItem(
                            id,
                            "role",
                            name,
                            subtitle,
                            description,
                            "/role/" + id
                    ));
                }
            }
            return items;
        } catch (IOException e) {
            log.warn("Failed to read role search data from {}", path.get(), e);
            return List.of();
        }
    }

    private Optional<Path> resolveDataPath(String relativePath) {
        Path current = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        while (current != null) {
            Path candidate = current.resolve(relativePath).normalize();
            if (Files.isRegularFile(candidate)) {
                return Optional.of(candidate);
            }
            current = current.getParent();
        }
        return Optional.empty();
    }

    private Optional<String> doubanId(String url) {
        Matcher matcher = DOUBAN_ID_PATTERN.matcher(safe(url));
        if (matcher.find()) {
            return Optional.of(matcher.group(1));
        }
        return Optional.empty();
    }

    private String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return "";
        }
        JsonNode value = node.path(field);
        if (value.isArray()) {
            return joinNodeValues(value, " / ");
        }
        if (value.isObject() || value.isMissingNode() || value.isNull()) {
            return "";
        }
        return value.asText("").trim();
    }

    private String joinNodeValues(JsonNode node, String separator) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return "";
        }
        if (!node.isArray()) {
            return node.asText("").trim();
        }
        List<String> parts = new ArrayList<>();
        for (JsonNode value : node) {
            String text = value.asText("").trim();
            if (!text.isBlank()) {
                parts.add(text);
            }
        }
        return String.join(separator, parts);
    }

    private String firstYear(String text) {
        Matcher matcher = YEAR_PATTERN.matcher(safe(text));
        return matcher.find() ? matcher.group(1) : "";
    }

    private String firstLine(String text) {
        String safeText = safe(text).trim();
        if (safeText.isEmpty()) {
            return "";
        }
        int lineBreak = safeText.indexOf('\n');
        return lineBreak >= 0 ? safeText.substring(0, lineBreak).trim() : safeText;
    }

    private String abbreviate(String text, int maxLength) {
        String normalized = safe(text).replaceAll("\\s+", " ").trim();
        if (normalized.length() <= maxLength) {
            return normalized;
        }
        return normalized.substring(0, maxLength) + "...";
    }

    private String compactJoin(String separator, String... values) {
        List<String> parts = new ArrayList<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                parts.add(value.trim());
            }
        }
        return String.join(separator, parts);
    }

    private String stableId(String value) {
        return Integer.toUnsignedString(safe(value).hashCode());
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private void putActor(Map<String, ActorAggregate> actors, String name, String subtitle, String description, String id) {
        ActorAggregate actor = new ActorAggregate(id, name);
        actor.subtitle = subtitle;
        actor.description = description;
        actors.put(name, actor);
    }

    private List<SearchResultItem> toActorItems(Map<String, ActorAggregate> actors) {
        List<SearchResultItem> items = new ArrayList<>();
        for (ActorAggregate actor : actors.values()) {
            String subtitle = actor.subtitle == null || actor.subtitle.isBlank()
                    ? compactJoin(" / ", actor.works.stream().limit(3).toArray(String[]::new))
                    : actor.subtitle;
            String description = actor.description == null || actor.description.isBlank()
                    ? "参与作品：" + compactJoin("、", actor.works.stream().limit(5).toArray(String[]::new))
                    : actor.description;
            items.add(new SearchResultItem(
                    actor.id,
                    "actor",
                    actor.name,
                    subtitle,
                    abbreviate(description, 180),
                    "/actor/" + actor.id
            ));
        }
        return items;
    }

    private static final class ActorAggregate {
        private final String id;
        private final String name;
        private final List<String> works = new ArrayList<>();
        private String subtitle;
        private String description;

        private ActorAggregate(String id, String name) {
            this.id = id;
            this.name = name;
        }

        private void addWork(String work) {
            if (work != null && !work.isBlank() && !works.contains(work)) {
                works.add(work);
            }
        }
    }
}
