package top.movie.recommendation.adminmoduel.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import top.movie.recommendation.adminmoduel.entity.AnimeCharacter;
import top.movie.recommendation.adminmoduel.service.AdminAnimeCharacterService;

@Controller
@RequestMapping("/admin/characters")
public class AdminCharacterPageController extends AdminCatalogPageController<AnimeCharacter> {
    public AdminCharacterPageController(AdminPageContext context, AdminAnimeCharacterService service) {
        super(context, new AdminCrudPage("characters", "character", "角色"),
                new Queries<>(service::getCharacters, service::getTotalCount, service::searchCharacters,
                        service::getSearchCount, service::getCharacter),
                new Actions<>(AnimeCharacter::new, service::createCharacter, service::updateCharacter,
                        service::deleteCharacter, service::deleteCharacters, service::importCsv));
    }

    @Override
    void setId(AnimeCharacter item, Integer id) {
        item.setId(id);
    }
}
