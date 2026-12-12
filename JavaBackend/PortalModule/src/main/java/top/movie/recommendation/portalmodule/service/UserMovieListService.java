package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemResponse;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemUpdateRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListResponse;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.MovieMapper;
import top.movie.recommendation.portalmodule.mapper.UserMovieListItemMapper;
import top.movie.recommendation.portalmodule.mapper.UserMovieListMapper;
import top.movie.recommendation.portalmodule.model.Movie;
import top.movie.recommendation.portalmodule.model.UserMovieList;
import top.movie.recommendation.portalmodule.model.UserMovieListItem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 片单读写只接收已解析的用户 ID。公开主页与登录用户共用同一套片单查询。 */
@Service
@RequiredArgsConstructor
class UserMovieListService {

    private final MovieMapper movieMapper;
    private final UserMovieListMapper userMovieListMapper;
    private final UserMovieListItemMapper userMovieListItemMapper;
    private final Object movieListSchemaLock = new Object();
    private volatile boolean movieListSchemaReady;

    List<UserMovieListResponse> findByUserId(Integer userId) {
        ensureMovieListSchemaReady();
        List<UserMovieList> lists = userMovieListMapper.findByUserId(userId);
        List<UserMovieListItem> items = userMovieListItemMapper.findByUserId(userId);
        Map<Integer, Movie> movies = moviesById(items);
        Map<Integer, List<UserMovieListItemResponse>> grouped = new LinkedHashMap<>();
        for (UserMovieListItem item : items) {
            Movie movie = movies.get(item.getMovieId());
            if (movie != null) {
                grouped.computeIfAbsent(item.getListId(), ignored -> new ArrayList<>())
                        .add(toResponse(item, movie));
            }
        }
        return lists.stream()
                .map(list -> new UserMovieListResponse(
                        list.getId(), list.getName(), grouped.getOrDefault(list.getId(), List.of())))
                .toList();
    }

    private Map<Integer, Movie> moviesById(List<UserMovieListItem> items) {
        List<Integer> movieIds = items.stream()
                .map(UserMovieListItem::getMovieId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (movieIds.isEmpty()) {
            return Map.of();
        }
        return movieMapper.findByIds(movieIds).stream()
                .collect(Collectors.toMap(Movie::getId, Function.identity()));
    }

    private UserMovieListItemResponse toResponse(UserMovieListItem item, Movie movie) {
        return new UserMovieListItemResponse(item.getId(), item.getListId(), movie, item.getNote());
    }

    UserMovieListResponse create(Integer userId, UserMovieListRequest request) {
        ensureMovieListSchemaReady();
        String name = normalizeListName(request == null ? null : request.name());
        if (userMovieListMapper.countByUserAndName(userId, name) > 0) {
            throw PortalExceptions.conflict("片单名称已存在");
        }
        UserMovieList list = new UserMovieList();
        list.setUserId(userId);
        list.setName(name);
        userMovieListMapper.insert(list);
        return new UserMovieListResponse(list.getId(), list.getName(), List.of());
    }

    void delete(Integer userId, Integer listId) {
        ensureMovieListSchemaReady();
        requireOwnedList(listId, userId);
        userMovieListItemMapper.deleteByListId(listId);
        userMovieListMapper.deleteById(listId, userId);
    }

    UserMovieListItemResponse addItem(Integer userId, UserMovieListItemRequest request) {
        ensureMovieListSchemaReady();
        if (request == null || request.listId() == null || request.movieId() == null) {
            throw PortalExceptions.badRequest("请选择要加入片单的影视");
        }
        requireOwnedList(request.listId(), userId);
        Movie movie = movieMapper.findById(request.movieId());
        if (movie == null) {
            throw PortalExceptions.badRequest("影视不存在");
        }
        if (userMovieListItemMapper.countByListAndMovie(request.listId(), request.movieId()) > 0) {
            throw PortalExceptions.conflict("片单内已包含该影视");
        }
        UserMovieListItem item = new UserMovieListItem();
        item.setListId(request.listId());
        item.setMovieId(request.movieId());
        item.setNote(Objects.toString(request.note(), "").trim());
        userMovieListItemMapper.insert(item);
        return toResponse(item, movie);
    }

    void updateItem(Integer userId, Integer itemId, UserMovieListItemUpdateRequest request) {
        ensureMovieListSchemaReady();
        String note = request == null ? "" : Objects.toString(request.note(), "").trim();
        if (itemId == null || userMovieListItemMapper.updateNote(itemId, userId, note) == 0) {
            throw PortalExceptions.badRequest("片单记录不存在");
        }
    }

    void deleteItem(Integer userId, Integer itemId) {
        ensureMovieListSchemaReady();
        if (itemId == null || userMovieListItemMapper.deleteById(itemId, userId) == 0) {
            throw PortalExceptions.badRequest("片单记录不存在");
        }
    }

    void deleteByUserId(Integer userId) {
        userMovieListItemMapper.deleteByUserId(userId);
        userMovieListMapper.deleteByUserId(userId);
    }

    private void requireOwnedList(Integer listId, Integer userId) {
        if (listId == null || userMovieListMapper.findByIdAndUserId(listId, userId) == null) {
            throw PortalExceptions.badRequest("片单不存在");
        }
    }

    private String normalizeListName(String name) {
        String normalized = Objects.toString(name, "").trim();
        if (normalized.isBlank()) {
            throw PortalExceptions.badRequest("片单名称不能为空");
        }
        if (normalized.length() > 100) {
            throw PortalExceptions.badRequest("片单名称长度不能超过 100");
        }
        return normalized;
    }

    /** 首次使用片单时按顺序升级旧表，全部步骤成功后才标记完成。 */
    private void ensureMovieListSchemaReady() {
        if (movieListSchemaReady) {
            return;
        }
        synchronized (movieListSchemaLock) {
            if (movieListSchemaReady) {
                return;
            }
            if (userMovieListMapper.hasMovieListTable() == 0) {
                userMovieListMapper.createMovieListTableIfMissing();
            }
            if (userMovieListItemMapper.hasListIdColumn() == 0) {
                userMovieListItemMapper.addListIdColumn();
            }
            if (userMovieListItemMapper.hasLegacyUserIdColumn() > 0) {
                userMovieListItemMapper.seedDefaultListsFromLegacyItems();
                userMovieListItemMapper.backfillListIdFromLegacyUserId();
                userMovieListItemMapper.makeLegacyUserIdColumnNullable();
            }
            if (userMovieListItemMapper.hasListMovieUniqueIndex() == 0) {
                userMovieListItemMapper.createListMovieUniqueIndex();
            }
            movieListSchemaReady = true;
        }
    }
}
