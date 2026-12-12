package top.movie.recommendation.portalmodule.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import top.movie.recommendation.portalmodule.dto.FavoriteIdsRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemUpdateRequest;
import top.movie.recommendation.portalmodule.dto.UserPreferenceRequest;
import top.movie.recommendation.portalmodule.dto.UserSettingsRequest;
import top.movie.recommendation.portalmodule.exception.BusinessException;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.ActorMapper;
import top.movie.recommendation.portalmodule.mapper.AnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.MovieMapper;
import top.movie.recommendation.portalmodule.mapper.UserCosplayRoleMapper;
import top.movie.recommendation.portalmodule.mapper.UserCustomAnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.UserCustomMovieMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteActorMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteAnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteLanguageMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteMovieMapper;
import top.movie.recommendation.portalmodule.mapper.UserMapper;
import top.movie.recommendation.portalmodule.mapper.UserMovieListItemMapper;
import top.movie.recommendation.portalmodule.mapper.UserMovieListMapper;
import top.movie.recommendation.portalmodule.model.Movie;
import top.movie.recommendation.portalmodule.model.User;
import top.movie.recommendation.portalmodule.model.UserCustomAnimeCharacter;
import top.movie.recommendation.portalmodule.model.UserMovieList;
import top.movie.recommendation.portalmodule.model.UserMovieListItem;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock private UserSessionService sessions;
    @Mock private PasswordEncoder passwords;
    @Mock private UserMapper users;
    @Mock private MovieMapper movies;
    @Mock private AnimeCharacterMapper roles;
    @Mock private ActorMapper actors;
    @Mock private UserFavoriteActorMapper favoriteActors;
    @Mock private UserFavoriteAnimeCharacterMapper favoriteRoles;
    @Mock private UserFavoriteMovieMapper favoriteMovies;
    @Mock private UserFavoriteLanguageMapper languages;
    @Mock private UserCosplayRoleMapper cosplayRoles;
    @Mock private UserCustomAnimeCharacterMapper customRoles;
    @Mock private UserCustomMovieMapper customMovies;
    @Mock private UserMovieListMapper lists;
    @Mock private UserMovieListItemMapper items;

    private UserService service;
    private final User user = new User();

    @BeforeEach
    void setUp() {
        user.setId(7);
        var preferences = new UserPreferenceService(movies, roles, actors, favoriteMovies, favoriteRoles,
                favoriteActors, languages, cosplayRoles, customRoles, customMovies);
        var movieLists = new UserMovieListService(movies, lists, items);
        service = new UserService(users, passwords, sessions, preferences, movieLists);
    }

    @Test
    void checksSessionBeforeTouchingPreferencesOrMovieListSchema() {
        when(sessions.resolveActiveUser("invalid")).thenThrow(PortalExceptions.unauthorized("请先登录"));

        assertThatThrownBy(() -> service.updatePreferences("invalid", null)).hasMessage("请先登录");
        assertThatThrownBy(() -> service.listMovieList("invalid")).hasMessage("请先登录");
        verifyNoInteractions(lists, items, favoriteMovies, favoriteActors, favoriteRoles);
    }

    @Test
    void singleFavoriteReplacementKeepsFirstOccurrenceAndTouchesOnlyRequestedCategory() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);
        when(movies.findExistingIds(List.of(8, 3))).thenReturn(List.of(3, 8));

        service.updateFavoriteMovies("auth", new FavoriteIdsRequest(Arrays.asList(8, null, 3, 8)));
        service.updateFavoriteActors("auth", new FavoriteIdsRequest(null));

        InOrder order = inOrder(favoriteMovies);
        order.verify(favoriteMovies).deleteByUserId(7);
        order.verify(favoriteMovies).insertBatch(7, List.of(8, 3));
        verify(favoriteActors).deleteByUserId(7);
        verifyNoMoreInteractions(favoriteActors, favoriteMovies);
        verifyNoInteractions(actors, roles, favoriteRoles, languages, cosplayRoles, customRoles, customMovies);
    }

    @Test
    void settingsPatchDistinguishesMissingFieldsFromExplicitBlanks() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);
        user.setUsername("before");
        user.setCity("existing city");
        var request = new UserSettingsRequest(" after ", "  ", null, null, null, null, null, " ",
                null, null, null, null, false);

        var result = service.updateSettings("auth", request);

        verify(users).countActiveByUsername("after");
        verify(users, never()).countActiveByEmail(any());
        assertThat(result.username()).isEqualTo("after");
        assertThat(result.nickname()).isEqualTo("after");
        assertThat(result.city()).isEqualTo("existing city");
        assertThat(result.personalSignature()).isEmpty();
        assertThat(result.useForRecommendation()).isFalse();
    }

    @Test
    void bulkUpdateClearsAllThreeCategoriesBeforeInsertingAnyFavorite() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);
        when(actors.findExistingIds(List.of(3))).thenReturn(List.of(3));
        when(roles.findExistingIds(List.of(5))).thenReturn(List.of(5));
        when(movies.findExistingIds(List.of(7))).thenReturn(List.of(7));
        var request = new UserPreferenceRequest(List.of(3), List.of(5), List.of(7), null, null, null, null);

        service.updatePreferences("auth", request);

        InOrder order = inOrder(favoriteActors, favoriteRoles, favoriteMovies);
        order.verify(favoriteActors).deleteByUserId(7);
        order.verify(favoriteRoles).deleteByUserId(7);
        order.verify(favoriteMovies).deleteByUserId(7);
        order.verify(favoriteActors).insertBatch(7, List.of(3));
        order.verify(favoriteRoles).insertBatch(7, List.of(5));
        order.verify(favoriteMovies).insertBatch(7, List.of(7));
    }

    @Test
    void missingMovieRejectsEntirePreferenceUpdateBeforeAnyDeletes() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);
        when(actors.findExistingIds(List.of(3))).thenReturn(List.of(3));
        when(roles.findExistingIds(List.of(5))).thenReturn(List.of(5));
        when(movies.findExistingIds(List.of(7, 9))).thenReturn(List.of(7));
        var request = new UserPreferenceRequest(List.of(3), List.of(5), List.of(7, 9), null, null, null, null);

        assertThatThrownBy(() -> service.updatePreferences("auth", request))
                .isInstanceOf(BusinessException.class).hasMessage("部分电影不存在");
        verifyNoInteractions(favoriteActors, favoriteMovies, favoriteRoles, languages, cosplayRoles,
                customRoles, customMovies);
    }

    @Test
    void customPreferencesTrimSkipIncompleteEntriesAndKeepFirstCaseInsensitiveMatch() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);
        var request = new UserPreferenceRequest(null, null, null,
                Arrays.asList(null, new UserPreferenceRequest.LanguageItem(" ", null),
                        new UserPreferenceRequest.LanguageItem(" En ", " first "),
                        new UserPreferenceRequest.LanguageItem("en", "second")),
                List.of(new UserPreferenceRequest.CosplayRoleItem("Z", " ", null)),
                List.of(new UserPreferenceRequest.CustomRoleItem(" Hero ", " Book ", null,
                                Arrays.asList(" A ", null, "", "B"), null),
                        new UserPreferenceRequest.CustomRoleItem("hero", "book", "ignored", null, null)),
                List.of(new UserPreferenceRequest.CustomMovieItem(" Film ", null, null, null, null, null, "2020", null),
                        new UserPreferenceRequest.CustomMovieItem("Film", null, null, null, null, null, "2021", null)));

        service.updatePreferences("auth", request);

        verify(languages).insertBatch(eq(7), argThat(batch -> batch.size() == 1
                && batch.get(0).getName().equals("En") && batch.get(0).getImageUrl().equals("first")));
        verify(cosplayRoles).deleteByUserId(7);
        verify(cosplayRoles, never()).insertBatch(any(), any());
        verify(customRoles).insertBatch(eq(7), argThat(batch -> batch.size() == 1
                && batch.get(0).getTraits().equals("A,B") && batch.get(0).getSummary().isEmpty()));
        verify(customMovies).insertBatch(eq(7), argThat(batch -> batch.size() == 2
                && batch.get(0).getTitle().equals("Film") && batch.get(1).getYear().equals("2021")));
    }

    @Test
    void publicProfileGroupsItemsByListAndSkipsMissingMoviesWithoutReordering() {
        when(users.findActiveById(7)).thenReturn(user);
        var role = new UserCustomAnimeCharacter();
        role.setTraits(" A，, B ");
        when(customRoles.findByUserId(7)).thenReturn(List.of(role));
        var empty = new UserMovieList();
        empty.setId(5);
        var list = new UserMovieList();
        list.setId(2);
        when(lists.findByUserId(7)).thenReturn(List.of(empty, list));
        when(items.findByUserId(7)).thenReturn(List.of(item(2, 8), item(2, 11), item(2, 3)));
        when(movies.findByIds(List.of(8, 11, 3))).thenReturn(List.of(movie(3), movie(8)));

        var profile = service.publicProfile(7);

        assertThat(profile.preferences().customRoles().get(0).traits()).containsExactly("A", "B");
        assertThat(profile.movieLists()).extracting(entry -> entry.id()).containsExactly(5, 2);
        assertThat(profile.movieLists().get(0).items()).isEmpty();
        assertThat(profile.movieLists().get(1).items()).extracting(entry -> entry.movie().getId()).containsExactly(8, 3);
        verifyNoInteractions(sessions);
    }

    @Test
    void cannotAddToOrDeleteAnotherUsersList() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);
        var request = new UserMovieListItemRequest(42, 8, null);

        assertThatThrownBy(() -> service.addMovieListItem("auth", request)).hasMessage("片单不存在");
        assertThatThrownBy(() -> service.deleteMovieList("auth", 42)).hasMessage("片单不存在");
        verifyNoInteractions(movies);
        verify(items, never()).insert(any());
        verify(items, never()).deleteByListId(any());
        verify(lists, never()).deleteById(any(), any());
    }

    @Test
    void addingMovieReturnsGeneratedItemIdAndRejectsDuplicate() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);
        when(lists.findByIdAndUserId(42, 7)).thenReturn(new UserMovieList());
        when(movies.findById(8)).thenReturn(movie(8));
        when(items.countByListAndMovie(42, 8)).thenReturn(0, 1);
        when(items.insert(any())).thenAnswer(invocation -> {
            invocation.<UserMovieListItem>getArgument(0).setId(101);
            return 1;
        });
        var request = new UserMovieListItemRequest(42, 8, " note ");

        var created = service.addMovieListItem("auth", request);

        assertThat(created.id()).isEqualTo(101);
        assertThat(created.note()).isEqualTo("note");
        assertThat(created.listId()).isEqualTo(42);
        assertThat(created.movie().getId()).isEqualTo(8);
        assertThatThrownBy(() -> service.addMovieListItem("auth", request)).hasMessage("片单内已包含该影视");
        verify(items).insert(any());
    }

    @Test
    void itemChangesAreScopedToTheCurrentUserAndReportMissingRows() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);

        assertThatThrownBy(() -> service.updateMovieListItem("auth", 9, new UserMovieListItemUpdateRequest(" note ")))
                .hasMessage("片单记录不存在");
        assertThatThrownBy(() -> service.deleteMovieListItem("auth", 9)).hasMessage("片单记录不存在");
        verify(items).updateNote(9, 7, "note");
        verify(items).deleteById(9, 7);
    }

    @Test
    void legacySchemaIsMigratedOnlyOnceBeforeReadingLists() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);
        when(items.hasLegacyUserIdColumn()).thenReturn(1);

        service.listMovieList("auth");
        service.listMovieList("auth");

        InOrder order = inOrder(lists, items);
        order.verify(lists).createMovieListTableIfMissing();
        order.verify(items).addListIdColumn();
        order.verify(items).seedDefaultListsFromLegacyItems();
        order.verify(items).backfillListIdFromLegacyUserId();
        order.verify(items).makeLegacyUserIdColumnNullable();
        order.verify(items).createListMovieUniqueIndex();
        order.verify(lists).findByUserId(7);
        verify(lists).hasMovieListTable();
        verifyNoInteractions(movies);
    }

    @Test
    void deactivationClearsPreferencesAndMovieListItemsBeforeSoftDeletingUser() {
        when(sessions.resolveActiveUser("auth")).thenReturn(user);

        service.deactivateUser("auth");

        InOrder order = inOrder(favoriteMovies, favoriteActors, favoriteRoles, languages, cosplayRoles,
                customRoles, customMovies, items, lists, users);
        order.verify(favoriteMovies).deleteByUserId(7);
        order.verify(favoriteActors).deleteByUserId(7);
        order.verify(favoriteRoles).deleteByUserId(7);
        order.verify(languages).deleteByUserId(7);
        order.verify(cosplayRoles).deleteByUserId(7);
        order.verify(customRoles).deleteByUserId(7);
        order.verify(customMovies).deleteByUserId(7);
        order.verify(items).deleteByUserId(7);
        order.verify(lists).deleteByUserId(7);
        order.verify(users).updateProfile(user);
        assertThat(user.getIsDeleted()).isTrue();
    }

    private static UserMovieListItem item(int listId, int movieId) {
        var item = new UserMovieListItem();
        item.setListId(listId);
        item.setMovieId(movieId);
        return item;
    }

    private static Movie movie(int id) {
        var movie = new Movie();
        movie.setId(id);
        return movie;
    }
}
