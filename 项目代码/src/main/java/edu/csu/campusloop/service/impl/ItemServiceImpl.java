package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.ImageValidator;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.ItemIdDto;
import edu.csu.campusloop.dto.ItemOffShelfDto;
import edu.csu.campusloop.dto.ItemPublishDto;
import edu.csu.campusloop.dto.ItemUpdateDto;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.mapper.CourseMapper;
import edu.csu.campusloop.mapper.FavoriteMapper;
import edu.csu.campusloop.mapper.ItemImageMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.ItemTemplateMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.query.ItemMyQuery;
import edu.csu.campusloop.query.ItemSearchQuery;
import edu.csu.campusloop.service.ItemService;
import edu.csu.campusloop.service.TagSignalService;
import edu.csu.campusloop.vo.ItemDetail;
import edu.csu.campusloop.vo.ItemPublishView;
import edu.csu.campusloop.vo.ItemStatusView;
import edu.csu.campusloop.vo.ItemSummary;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ItemServiceImpl implements ItemService {
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");
    private static final int PENDING = Statuses.Item.PENDING.code();
    private final ItemMapper items;
    private final ItemImageMapper images;
    private final ItemImageService itemImages;
    private final ItemStateService states;
    private final ImageValidator validator;
    private final OwnershipGuard ownership;
    private final UserMapper users;
    private final CategoryMapper categories;
    private final CourseMapper courses;
    private final ItemTemplateMapper templates;
    private final SysDictMapper dictionary;
    private final FavoriteMapper favorites;
    private final TagSignalService tagSignals;

    public ItemServiceImpl(ItemMapper items, ItemImageMapper images, ItemImageService itemImages, ItemStateService states,
                           ImageValidator validator, OwnershipGuard ownership, UserMapper users,
                           CategoryMapper categories, CourseMapper courses, ItemTemplateMapper templates,
                           SysDictMapper dictionary, FavoriteMapper favorites, TagSignalService tagSignals) {
        this.items = items;
        this.images = images;
        this.itemImages = itemImages;
        this.states = states;
        this.validator = validator;
        this.ownership = ownership;
        this.users = users;
        this.categories = categories;
        this.courses = courses;
        this.templates = templates;
        this.dictionary = dictionary;
        this.favorites = favorites;
        this.tagSignals = tagSignals;
    }

    @Override
    @Idempotent(api = "API-004", readCommitted = true)
    @AuditLog(operation = "item.publish", bizType = "item")
    @Transactional(rollbackFor = Exception.class)
    public Result<ItemPublishView> publish(ItemPublishDto input) {
        var user = ownership.requireVerifiedStudent();
        states.requirePublishQuota(user.userId());
        validator.validateCount(0, count(input.images()));
        var credit = users.creditBalance(user.userId());
        BizException.isTrue(credit != null && credit >= 60, ResultCode.CREDIT_RESTRICTED);
        var item = checked(input, user.userId());
        BizException.isTrue(items.insert(item) == 1, ResultCode.SYSTEM_ERROR);
        itemImages.persist(item.id, List.of(), List.of(), input.images());
        AuditContext.change(item.id, null, PENDING, null);
        return Result.ok(new ItemPublishView(item.id, PENDING));
    }

    @Override
    @Idempotent(api = "API-005", readCommitted = true)
    @AuditLog(operation = "item.update", bizType = "item")
    @Transactional(rollbackFor = Exception.class)
    public Result<ItemPublishView> update(ItemUpdateDto input) {
        var publisher = ownership.requireVerifiedStudent();
        users.findPublisherForUpdate(publisher.userId());
        var previous = states.owned(input.itemId());
        states.requireEditable(previous);
        states.requireResubmitQuota(previous);
        var current = images.findActive(previous.id);
        // API-005 约定 keepImageIds 为选填：缺省表示保留当前全部图片，只有显式传空数组才表示不保留。
        var kept = input.keepImageIds() == null
                ? current.stream().map(image -> image.id).toList()
                : input.keepImageIds();
        // 浏览器在未选文件时仍会提交一个空文件段，先剔除再计数与落盘。
        var uploads = realFiles(input.images());
        validator.validateCount(kept.size(), uploads.size());
        itemImages.validateRetention(current, kept);
        var item = checked(new ItemPublishDto(input.title(), input.categoryId(), input.courseId(), input.specKey(),
                input.conditionLevel(), input.tradeMode(), input.campus(), uploads, input.expectItem(),
                input.price(), input.tradePlace(), input.description(), input.templateId()), previous.ownerId);
        item.id = previous.id;

        states.resubmit(previous, item);
        itemImages.persist(previous.id, kept, current, uploads);
        AuditContext.change(previous.id, previous.status, PENDING, null);
        return Result.ok(new ItemPublishView(previous.id, PENDING));
    }

    @Override
    @Idempotent(api = "API-006")
    @AuditLog(operation = "item.offShelf", bizType = "item")
    @Transactional(rollbackFor = Exception.class)
    public Result<ItemStatusView> offShelf(ItemOffShelfDto input) {
        var item = states.owned(input.itemId());
        states.offShelf(item, input.reason());
        int next = Statuses.Item.OFF_SHELF.code();
        AuditContext.change(item.id, item.status, next, null);
        return Result.ok(new ItemStatusView(item.id, next));
    }

    @Override
    @Idempotent(api = "API-007")
    @AuditLog(operation = "item.delete", bizType = "item")
    @Transactional(rollbackFor = Exception.class)
    public Result<Boolean> delete(ItemIdDto input) {
        var item = states.owned(input.itemId());
        states.delete(item);
        AuditContext.change(item.id, 0, 1, null);
        return Result.ok(true);
    }

    @Override
    public Result<ItemDetail> detail(ItemIdDto input) {
        var item = items.findById(input.itemId());
        BizException.isTrue(item != null, ResultCode.NOT_FOUND);
        var caller = UserContext.current();
        BizException.isTrue(item.status == Statuses.Item.LIVE.code() ||
                caller != null && (caller.role() == Role.ADMIN || caller.userId().equals(item.ownerId)),
                ResultCode.NOT_FOUND);
        var owner = users.findById(item.ownerId);
        BizException.isTrue(owner != null, ResultCode.NOT_FOUND);
        var active = images.findActive(item.id);
        var paths = active.stream().map(image -> image.filePath).toList();
        var imageIds = active.stream().map(image -> image.id).toList();
        var favorite = caller == null ? null : favorites.findByUserAndItem(caller.userId(), item.id);
        boolean favorited = favorite != null && Integer.valueOf(1).equals(favorite.status);
        String rejection = item.status == Statuses.Item.REJECTED.code() ? item.auditRemark : null;
        boolean publisherVerified = owner.verifyStatus != null && owner.verifyStatus == Statuses.Verify.APPROVED.code();
        return Result.ok(new ItemDetail(item.id, item.title, item.categoryId, item.courseId, item.specKey,
                item.conditionLevel, conditionLabel(item.conditionLevel), item.tradeMode, item.price, item.expectItem, item.campus, item.tradePlace,
                item.description, paths, imageIds, favorited, item.status, owner.publicAlias, creditLevel(owner.creditScore), rejection,
                caller != null && caller.userId().equals(item.ownerId), owner.campus, publisherVerified,
                items.countPublicByOwner(item.ownerId)));
    }

    @Override
    public Result<ItemDetail> viewDetail(ItemIdDto input) {
        Result<ItemDetail> loaded = detail(input);
        ItemDetail detail = loaded.data();
        if (Integer.valueOf(Statuses.Item.LIVE.code()).equals(detail.status()) && !detail.mine()
                && items.incrementViewCount(detail.itemId()) == 1) {
            var caller = UserContext.current();
            if (caller != null) {
                tagSignals.onView(caller.userId(), detail.itemId());
            }
        }
        return loaded;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<ItemDetail> detailForEdit(ItemIdDto input) {
        var item = states.owned(input.itemId());
        states.requireEditable(item);
        return detail(input);
    }

    @Override
    public Result<Page<ItemSummary>> my(ItemMyQuery query) {
        Integer ownerId = UserContext.require().userId();
        Integer status = query.getStatus();
        BizException.isTrue(status == null || status >= PENDING && status <= Statuses.Item.REJECTED.code(),
                ResultCode.PARAM_ERROR);
        return Result.ok(PageUtils.load(items.countMine(ownerId, status), query,
                () -> summaries(items.findMine(ownerId, status, PageUtils.offset(query), PageUtils.pageSize(query)))));
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<ItemSummary>> search(ItemSearchQuery query) {
        BizException.isTrue(query.getPriceMin() == null || query.getPriceMin().signum() >= 0, ResultCode.PARAM_ERROR);
        BizException.isTrue(query.getPriceMax() == null || query.getPriceMax().signum() >= 0, ResultCode.PARAM_ERROR);
        BizException.isTrue(query.getPriceMin() == null || query.getPriceMax() == null ||
                query.getPriceMin().compareTo(query.getPriceMax()) <= 0, ResultCode.PARAM_ERROR);
        return Result.ok(PageUtils.load(items.countPublic(query), query,
                () -> summaries(items.findPublic(query, PageUtils.offset(query), PageUtils.pageSize(query)))));
    }

    private List<ItemSummary> summaries(List<Item> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        var covers = images.findCovers(rows.stream().map(item -> item.id).toList()).stream()
                .collect(Collectors.toMap(image -> image.itemId, image -> image.filePath));
        var labels = conditionLabels();
        return rows.stream().map(row -> new ItemSummary(row.id, row.title, covers.get(row.id), row.conditionLevel,
                labels.getOrDefault(row.conditionLevel, row.conditionLevel), row.tradeMode, row.price, row.expectItem, row.campus, row.status,
                row.createdAt)).toList();
    }

    /**
     * E05 成色徽标文案：一次取全部成色字典（含停用项）建映射，避免逐条回查。
     * 取值刻意不过滤 status——字典停用只影响新发布能否选到，历史物品必须仍能展示原成色。
     * 映射里取不到时回落到码值本身，保证前端永远有可显示文案。
     */
    private java.util.Map<String, String> conditionLabels() {
        var labels = new java.util.HashMap<String, String>();
        for (var row : dictionary.listByType("condition")) {
            labels.put(row.dictCode, row.label == null || row.label.isBlank() ? row.dictCode : row.label);
        }
        return labels;
    }

    private String conditionLabel(String code) {
        String label = conditionLabels().get(code);
        return label == null ? code : label;
    }

    private Item checked(ItemPublishDto input, Integer ownerId) {
        var category = categories.findById(input.categoryId());
        BizException.isTrue(category != null && category.status == Statuses.Category.ENABLED.code(), ResultCode.PARAM_ERROR);
        if (input.courseId() != null) {
            var course = courses.findById(input.courseId());
            BizException.isTrue(course != null && course.status == Statuses.Course.ENABLED.code(), ResultCode.PARAM_ERROR);
        }
        if (input.templateId() != null) {
            var template = templates.findById(input.templateId());
            BizException.isTrue(template != null && template.status == Statuses.Template.ENABLED.code(), ResultCode.PARAM_ERROR);
        }
        BizException.isTrue(dictionary.findEnabled("condition", input.conditionLevel()) != null &&
                dictionary.findEnabled("campus", input.campus()) != null, ResultCode.PARAM_ERROR);

        String expect = optional(input.expectItem());
        BigDecimal price = input.price();
        switch (input.tradeMode()) {
            case "exchange" -> {
                BizException.isTrue(expect != null, ResultCode.PARAM_ERROR);
                BizException.isTrue(price == null, ResultCode.INVALID_AMOUNT);
            }
            case "consign" -> {
                BizException.isTrue(expect == null, ResultCode.PARAM_ERROR);
                BizException.isTrue(price != null && price.signum() > 0 && price.scale() <= 2 &&
                        price.compareTo(MAX_PRICE) <= 0, ResultCode.INVALID_AMOUNT);
            }
            default -> throw new BizException(ResultCode.PARAM_ERROR);
        }
        var item = new Item();
        item.ownerId = ownerId;
        item.categoryId = input.categoryId();
        item.courseId = input.courseId();
        item.templateId = input.templateId();
        item.title = input.title().strip();
        BizException.isTrue(item.title.length() >= 4, ResultCode.PARAM_ERROR);
        item.specKey = input.specKey().strip();
        item.conditionLevel = input.conditionLevel();
        item.tradeMode = input.tradeMode();
        item.expectItem = expect;
        item.price = price;
        item.campus = input.campus();
        item.tradePlace = optional(input.tradePlace());
        item.description = optional(input.description());
        item.status = PENDING;
        return item;
    }

    private static int count(List<?> items) {
        return items == null ? 0 : items.size();
    }

    private static List<MultipartFile> realFiles(List<MultipartFile> files) {
        return files == null ? List.of()
                : files.stream().filter(file -> file != null && !file.isEmpty()).toList();
    }

    private static String optional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String creditLevel(Integer score) {
        Objects.requireNonNull(score);
        if (score >= 120) return "excellent";
        if (score >= 90) return "good";
        if (score >= 60) return "normal";
        return "limited";
    }
}
