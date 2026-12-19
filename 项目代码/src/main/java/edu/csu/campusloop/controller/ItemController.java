package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.FavoriteDto;
import edu.csu.campusloop.dto.ItemIdDto;
import edu.csu.campusloop.dto.ItemOffShelfDto;
import edu.csu.campusloop.dto.ItemPublishDto;
import edu.csu.campusloop.dto.ItemUpdateDto;
import edu.csu.campusloop.query.ItemMyQuery;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.vo.FavoriteItemView;
import edu.csu.campusloop.query.ItemSearchQuery;
import edu.csu.campusloop.query.ItemHotQuery;
import edu.csu.campusloop.service.FavoriteService;
import edu.csu.campusloop.service.ItemService;
import edu.csu.campusloop.service.RecommendService;
import edu.csu.campusloop.vo.FavoriteView;
import edu.csu.campusloop.vo.ItemDetail;
import edu.csu.campusloop.vo.ItemPublishView;
import edu.csu.campusloop.vo.ItemStatusView;
import edu.csu.campusloop.vo.ItemSummary;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/item")
public class ItemController {
    private final ItemService items;
    private final FavoriteService favorites;
    private final RecommendService recommendations;

    public ItemController(ItemService items, FavoriteService favorites, RecommendService recommendations) {
        this.items = items;
        this.favorites = favorites;
        this.recommendations = recommendations;
    }

    @PostMapping(value = "/publish", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<ItemPublishView> publish(@Valid ItemPublishDto input) {
        return items.publish(input);
    }

    @PostMapping(value = "/update", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<ItemPublishView> update(@Valid ItemUpdateDto input) {
        return items.update(input);
    }

    @PostMapping("/delete")
    public Result<Boolean> delete(@Valid @RequestBody ItemIdDto input) {
        return items.delete(input);
    }

    @PostMapping("/offShelf")
    public Result<ItemStatusView> offShelf(@Valid @RequestBody ItemOffShelfDto input) {
        return items.offShelf(input);
    }

    @GetMapping("/detail")
    public Result<ItemDetail> detail(@Valid ItemIdDto input) {
        return items.viewDetail(input);
    }

    @GetMapping("/search")
    public Result<Page<ItemSummary>> search(ItemSearchQuery query) {
        return items.search(query);
    }

    /** API-031：同校区物品热门榜。 */
    @GetMapping("/hot")
    public Result<List<ItemSummary>> hot(@Valid ItemHotQuery query) {
        return recommendations.hot(query);
    }

    @GetMapping("/my")
    @RequireRole(Role.STUDENT)
    public Result<Page<ItemSummary>> my(ItemMyQuery input) {
        return items.my(input);
    }

    @GetMapping("/favorites")
    public Result<Page<FavoriteItemView>> favorites(PageQuery input) {
        return favorites.mine(input);
    }

    /** API-067：收藏 / 取消收藏。 */
    @PostMapping("/favorite")
    public Result<FavoriteView> favorite(@Valid @RequestBody FavoriteDto input) {
        return favorites.setFavorite(input);
    }
}
