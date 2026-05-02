package top.movie.recommendation.portalmodule.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import top.movie.recommendation.portalmodule.dto.DetailFact;
import top.movie.recommendation.portalmodule.dto.DetailRelation;
import top.movie.recommendation.portalmodule.dto.SearchDetail;
import top.movie.recommendation.portalmodule.dto.SearchResultItem;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SearchService {
    private static final Logger log = LoggerFactory.getLogger(SearchService.class);
    private static final int MAX_RESULTS_PER_TYPE = 20;
    private static final Pattern DOUBAN_ID_PATTERN = Pattern.compile("/subject/(\\d+)/?");
    private static final Pattern PERSONAGE_ID_PATTERN = Pattern.compile("/personage/(\\d+)/?");
    private static final Pattern CHARACTER_ID_PATTERN = Pattern.compile("/character/([^/]+)/?");
    private static final Pattern YEAR_PATTERN = Pattern.compile("(\\d{4})");

    private final ObjectMapper objectMapper;

    private volatile boolean loaded;
    private List<SearchResultItem> movieItems = List.of();
    private List<SearchResultItem> actorItems = List.of();
    private List<SearchResultItem> roleItems = List.of();
    private Map<String, SearchDetail> movieDetails = Map.of();
    private Map<String, SearchDetail> actorDetails = Map.of();
    private Map<String, SearchDetail> roleDetails = Map.of();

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

    public SearchDetail getDetail(String type, String id) {
        ensureLoaded();
        String normalizedType = normalizeType(type);
        String normalizedId = id == null ? "" : id.trim();
        if (normalizedId.isEmpty()) {
            throw new SearchDetailNotFoundException();
        }

        SearchDetail detail = switch (normalizedType) {
            case "movie" -> movieDetails.get(normalizedId);
            case "actor" -> actorDetails.get(normalizedId);
            case "role" -> roleDetails.get(normalizedId);
            default -> null;
        };
        if (detail == null) {
            throw new SearchDetailNotFoundException();
        }
        return detail;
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
            JsonNode movieRoot = loadJsonArray("PythonBackend/douban_stories.json", "Movie search data");
            MovieBuild movieBuild = buildMovies(movieRoot);
            ActorBuild actorBuild = buildActors(movieRoot);
            RoleBuild roleBuild = buildRoles(
                    loadJsonArray("PythonBackend/anime_characters_poetic.json", "Role search data"),
                    movieBuild.movieRelationByTitle()
            );

            movieItems = movieBuild.items();
            actorItems = actorBuild.items();
            roleItems = roleBuild.items();
            movieDetails = movieBuild.details();
            actorDetails = actorBuild.details();
            roleDetails = roleBuild.details();
            loaded = true;
            log.info("Search data loaded: movies={}, actors={}, roles={}",
                    movieItems.size(), actorItems.size(), roleItems.size());
        }
    }

    private JsonNode loadJsonArray(String relativePath, String label) {
        Optional<Path> path = resolveDataPath(relativePath);
        if (path.isEmpty()) {
            throw new SearchDataUnavailableException(label + " not found: " + relativePath);
        }
        try (BufferedReader reader = Files.newBufferedReader(path.get(), StandardCharsets.UTF_8)) {
            JsonNode root = objectMapper.readTree(reader);
            if (!root.isArray()) {
                throw new SearchDataUnavailableException(label + " is not an array: " + path.get());
            }
            return root;
        } catch (IOException e) {
            throw new SearchDataUnavailableException("Failed to read " + label + " from " + path.get(), e);
        }
    }

    private MovieBuild buildMovies(JsonNode root) {
        List<SearchResultItem> items = new ArrayList<>();
        Map<String, SearchDetail> details = new LinkedHashMap<>();
        Map<String, DetailRelation> movieRelationByTitle = new LinkedHashMap<>();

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
            List<String> genres = nodeValues(attributes.path("类型"));
            String country = text(attributes, "制片国家/地区");
            String language = text(attributes, "语言");
            String releaseDate = firstNonBlank(text(attributes, "上映日期"), text(attributes, "首播"));
            String runtime = firstNonBlank(text(attributes, "片长"), text(attributes, "单集片长"));
            String subtitle = compactJoin(" / ", year, mainType, String.join(" / ", genres), country);
            String description = text(node, "synopsis");
            String imageUrl = text(node, "poster_image_url");
            String targetPath = "/movie/" + id;

            items.add(new SearchResultItem(
                    id,
                    "movie",
                    title,
                    subtitle,
                    abbreviate(description, 180),
                    imageUrl,
                    targetPath
            ));

            List<DetailRelation> relatedActors = new ArrayList<>();
            for (JsonNode celebrity : node.path("celebrities")) {
                String name = text(celebrity, "name");
                if (name.isBlank()) {
                    continue;
                }
                String role = text(celebrity, "role");
                String actorId = actorId(name, text(celebrity, "person_url"));
                relatedActors.add(new DetailRelation(
                        actorId,
                        "actor",
                        name,
                        role,
                        text(celebrity, "avatar_url"),
                        "/actor/" + actorId
                ));
            }

            List<DetailFact> facts = facts(
                    fact("导演", text(attributes, "导演")),
                    fact("编剧", text(attributes, "编剧")),
                    fact("类型", String.join(" / ", genres)),
                    fact("国家/地区", country),
                    fact("语言", language),
                    fact("上映/首播", releaseDate),
                    fact("季数", text(attributes, "季数")),
                    fact("集数", text(attributes, "集数")),
                    fact("片长", runtime),
                    fact("又名", text(attributes, "又名")),
                    fact("IMDb", text(attributes, "IMDb"))
            );

            SearchDetail detail = new SearchDetail(
                    id,
                    "movie",
                    title,
                    subtitle,
                    description,
                    imageUrl,
                    targetPath,
                    url,
                    genres,
                    facts,
                    List.of(),
                    relatedActors,
                    List.of()
            );
            details.put(id, detail);
            movieRelationByTitle.put(title, new DetailRelation(id, "movie", title, subtitle, imageUrl, targetPath));
        }
        return new MovieBuild(items, details, movieRelationByTitle);
    }

    private ActorBuild buildActors(JsonNode root) {
        Map<String, ActorAggregate> actors = new LinkedHashMap<>();
        for (JsonNode movie : root) {
            String movieTitle = text(movie, "title");
            if (movieTitle.isBlank()) {
                continue;
            }
            String movieUrl = text(movie, "url");
            String movieId = doubanId(movieUrl).orElse("movie-" + stableId(movieTitle));
            String movieImage = text(movie, "poster_image_url");
            JsonNode attributes = movie.path("attributes");
            String movieSubtitle = compactJoin(" / ",
                    firstYear(movieTitle + " " + text(attributes, "上映日期") + " " + text(attributes, "首播")),
                    text(movie, "main_type"),
                    joinNodeValues(attributes.path("类型"), " / "),
                    text(attributes, "制片国家/地区")
            );
            for (JsonNode celebrity : movie.path("celebrities")) {
                String name = text(celebrity, "name");
                if (name.isBlank()) {
                    continue;
                }
                String role = text(celebrity, "role");
                String personUrl = text(celebrity, "person_url");
                ActorAggregate actor = actors.computeIfAbsent(name,
                        key -> new ActorAggregate(actorId(key, personUrl), key, personUrl));
                actor.addRole(role);
                actor.addWork(compactJoin(" / ", role, movieTitle));
                actor.useImage(text(celebrity, "avatar_url"));
                actor.addMovie(new DetailRelation(
                        movieId,
                        "movie",
                        movieTitle,
                        compactJoin(" / ", role, movieSubtitle),
                        movieImage,
                        "/movie/" + movieId
                ));
            }
        }

        return toActorBuild(actors);
    }

    private RoleBuild buildRoles(JsonNode root, Map<String, DetailRelation> movieRelationByTitle) {
        List<SearchResultItem> items = new ArrayList<>();
        Map<String, SearchDetail> details = new LinkedHashMap<>();
        for (JsonNode anime : root) {
            String sourceTitle = text(anime, "title");
            for (JsonNode character : anime.path("anibase_characters")) {
                String name = text(character, "name");
                if (name.isBlank()) {
                    continue;
                }
                String attributes = text(character, "attributes");
                String content = text(character, "content");
                String characterUrl = text(character, "character_url");
                String id = characterId(characterUrl).orElse("role-" + stableId(sourceTitle + ":" + name));
                String subtitle = compactJoin(" / ", sourceTitle, firstLine(attributes));
                String description = content.isBlank() ? attributes : content;
                String imageUrl = text(character, "image_url");
                String targetPath = "/role/" + id;
                DetailRelation sourceMovie = movieRelationByTitle.get(sourceTitle);
                List<DetailRelation> relatedMovies = sourceMovie == null ? List.of() : List.of(sourceMovie);

                items.add(new SearchResultItem(
                        id,
                        "role",
                        name,
                        subtitle,
                        abbreviate(description, 180),
                        imageUrl,
                        targetPath
                ));

                details.put(id, new SearchDetail(
                        id,
                        "role",
                        name,
                        subtitle,
                        description,
                        imageUrl,
                        targetPath,
                        characterUrl,
                        List.of(),
                        attributeFacts(attributes, 12),
                        relatedMovies,
                        List.of(),
                        List.of()
                ));
            }
        }
        return new RoleBuild(items, details);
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

    private Optional<String> personageId(String url) {
        Matcher matcher = PERSONAGE_ID_PATTERN.matcher(safe(url));
        if (matcher.find()) {
            return Optional.of(matcher.group(1));
        }
        return Optional.empty();
    }

    private Optional<String> characterId(String url) {
        Matcher matcher = CHARACTER_ID_PATTERN.matcher(safe(url));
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

    private List<String> nodeValues(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return List.of();
        }
        if (!node.isArray()) {
            String text = node.asText("").trim();
            return text.isBlank() ? List.of() : List.of(text);
        }
        List<String> parts = new ArrayList<>();
        for (JsonNode value : node) {
            String text = value.asText("").trim();
            if (!text.isBlank()) {
                parts.add(text);
            }
        }
        return parts;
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

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    private String actorId(String name, String personUrl) {
        return personageId(personUrl).orElse("actor-" + stableId(name));
    }

    private String stableId(String value) {
        return Integer.toUnsignedString(safe(value).hashCode());
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private DetailFact fact(String label, String value) {
        if (label == null || label.isBlank() || value == null || value.isBlank()) {
            return null;
        }
        return new DetailFact(label.trim(), value.trim());
    }

    private List<DetailFact> facts(DetailFact... values) {
        List<DetailFact> facts = new ArrayList<>();
        for (DetailFact value : values) {
            if (value != null) {
                facts.add(value);
            }
        }
        return facts;
    }

    private List<DetailFact> attributeFacts(String attributes, int maxCount) {
        List<DetailFact> facts = new ArrayList<>();
        for (String line : safe(attributes).split("\\R")) {
            String value = line.trim();
            if (value.isBlank() || value.startsWith("找同好") || value.startsWith("我喜欢")) {
                continue;
            }
            int colon = value.indexOf('：');
            if (colon <= 0) {
                facts.add(new DetailFact("资料", value));
            } else {
                facts.add(new DetailFact(value.substring(0, colon).trim(), value.substring(colon + 1).trim()));
            }
            if (facts.size() >= maxCount) {
                break;
            }
        }
        return facts;
    }

    private ActorBuild toActorBuild(Map<String, ActorAggregate> actors) {
        List<SearchResultItem> items = new ArrayList<>();
        Map<String, SearchDetail> details = new LinkedHashMap<>();
        for (ActorAggregate actor : actors.values()) {
            String subtitle = compactJoin(" / ", actor.roles.stream().limit(3).toArray(String[]::new));
            String works = compactJoin("、", actor.works.stream().limit(6).toArray(String[]::new));
            String description = works.isBlank() ? "" : "参与作品：" + works;
            String targetPath = "/actor/" + actor.id;
            items.add(new SearchResultItem(
                    actor.id,
                    "actor",
                    actor.name,
                    subtitle,
                    abbreviate(description, 180),
                    actor.imageUrl,
                    targetPath
            ));
            details.put(actor.id, new SearchDetail(
                    actor.id,
                    "actor",
                    actor.name,
                    subtitle,
                    description,
                    actor.imageUrl,
                    targetPath,
                    actor.sourceUrl,
                    actor.roles.stream().toList(),
                    facts(
                            fact("参与身份", compactJoin(" / ", actor.roles.stream().toArray(String[]::new))),
                            fact("相关作品数", String.valueOf(actor.movies.size()))
                    ),
                    actor.movies.values().stream().toList(),
                    List.of(),
                    List.of()
            ));
        }
        return new ActorBuild(items, details);
    }

    private static final class ActorAggregate {
        private final String id;
        private final String name;
        private final String sourceUrl;
        private final Set<String> roles = new LinkedHashSet<>();
        private final Set<String> works = new LinkedHashSet<>();
        private final Map<String, DetailRelation> movies = new LinkedHashMap<>();
        private String imageUrl = "";

        private ActorAggregate(String id, String name, String sourceUrl) {
            this.id = id;
            this.name = name;
            this.sourceUrl = sourceUrl == null ? "" : sourceUrl;
        }

        private void addRole(String role) {
            if (role != null && !role.isBlank()) {
                roles.add(role.trim());
            }
        }

        private void addWork(String work) {
            if (work != null && !work.isBlank()) {
                works.add(work.trim());
            }
        }

        private void useImage(String imageUrl) {
            if (this.imageUrl.isBlank() && imageUrl != null && !imageUrl.isBlank()) {
                this.imageUrl = imageUrl.trim();
            }
        }

        private void addMovie(DetailRelation movie) {
            if (movie != null && movie.id() != null && !movie.id().isBlank()) {
                movies.putIfAbsent(movie.id(), movie);
            }
        }
    }

    private record MovieBuild(
            List<SearchResultItem> items,
            Map<String, SearchDetail> details,
            Map<String, DetailRelation> movieRelationByTitle
    ) {
    }

    private record ActorBuild(
            List<SearchResultItem> items,
            Map<String, SearchDetail> details
    ) {
    }

    private record RoleBuild(
            List<SearchResultItem> items,
            Map<String, SearchDetail> details
    ) {
    }

    public static class SearchDataUnavailableException extends RuntimeException {
        public SearchDataUnavailableException(String message) {
            super(message);
        }

        public SearchDataUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static class SearchDetailNotFoundException extends RuntimeException {
    }
}
