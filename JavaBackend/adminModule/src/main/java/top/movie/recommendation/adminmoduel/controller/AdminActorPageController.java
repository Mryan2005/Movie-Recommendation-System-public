package top.movie.recommendation.adminmoduel.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import top.movie.recommendation.adminmoduel.entity.Actor;
import top.movie.recommendation.adminmoduel.service.AdminActorService;

@Controller
@RequestMapping("/admin/actors")
public class AdminActorPageController extends AdminCatalogPageController<Actor> {
    public AdminActorPageController(AdminPageContext context, AdminActorService service) {
        super(context, new AdminCrudPage("actors", "actor", "演员"),
                new Queries<>(service::getActors, service::getTotalCount, service::searchActors,
                        service::getSearchCount, service::getActor),
                new Actions<>(Actor::new, service::createActor, service::updateActor,
                        service::deleteActor, service::deleteActors, service::importCsv));
    }

    @Override
    void setId(Actor item, Integer id) {
        item.setId(id);
    }
}
