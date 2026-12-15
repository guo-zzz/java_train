package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.DepartureCloseDto;
import edu.csu.campusloop.dto.DepartureIdDto;
import edu.csu.campusloop.dto.DepartureSaveDto;
import edu.csu.campusloop.entity.DepartureItem;
import edu.csu.campusloop.entity.DepartureList;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.ClubMapper;
import edu.csu.campusloop.mapper.DepartureItemMapper;
import edu.csu.campusloop.mapper.DepartureListMapper;
import edu.csu.campusloop.mapper.ItemImageMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.query.DepartureQuery;
import edu.csu.campusloop.service.DepartureService;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.DepartureItemView;
import edu.csu.campusloop.vo.DepartureSummary;
import edu.csu.campusloop.vo.DepartureView;
import edu.csu.campusloop.vo.ItemSummary;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DepartureServiceImpl implements DepartureService {
    private static final Logger LOG = LoggerFactory.getLogger(DepartureServiceImpl.class);
    private static final int AUTHORIZED = 1;
    private static final int NOT_AUTHORIZED = 0;

    private final DepartureListMapper lists;
    private final DepartureItemMapper details;
    private final ItemMapper items;
    private final ItemImageMapper images;
    private final ClubMapper clubs;
    private final OwnershipGuard ownership;

    public DepartureServiceImpl(DepartureListMapper lists, DepartureItemMapper details, ItemMapper items,
                                ItemImageMapper images, ClubMapper clubs, OwnershipGuard ownership) {
        this.lists = lists;
        this.details = details;
        this.items = items;
        this.images = images;
        this.clubs = clubs;
        this.ownership = ownership;
    }

    /** API-101：创建或编辑清单，并逐件授权到期转捐。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<DepartureSummary> save(DepartureSaveDto input) {
        var user = ownership.requireVerifiedStudent();
        // 截止时间是「到期复查」的触发点，过期的清单建出来就会立即被任务处理，没有意义。
        BizException.isTrue(TimeUtil.inFuture(input.deadline()), ResultCode.PARAM_ERROR);
        boolean authorized = Boolean.TRUE.equals(input.authorized());
        // 表注释写明「授权时必填」：授权转捐必须同时指定接收社团。
        BizException.isTrue(!authorized || input.clubId() != null, ResultCode.PARAM_ERROR);
        if (input.clubId() != null) {
            var club = clubs.findById(input.clubId());
            BizException.isTrue(club != null, ResultCode.NOT_FOUND);
            BizException.isTrue(club.status == Statuses.Club.RECEIVING.code(), ResultCode.CLUB_UNAVAILABLE);
        }
        List<Integer> itemIds = input.itemIds().stream().distinct().toList();
        var row = new DepartureList();
        row.userId = user.userId();
        row.name = input.name().strip();
        row.deadline = input.deadline();
        row.clubId = input.clubId();
        if (input.listId() == null) {
            row.status = Statuses.Departure.OPEN.code();
            BizException.isTrue(lists.insert(row) == 1, ResultCode.SYSTEM_ERROR);
            for (Integer itemId : itemIds) {
                attach(row.id, itemId, authorized, user.userId());
            }
            return Result.ok(lists.findSummary(row.id));
        }
        var current = lists.findForUpdate(input.listId());
        BizException.isTrue(current != null, ResultCode.NOT_FOUND);
        BizException.isTrue(user.userId().equals(current.userId), ResultCode.FORBIDDEN);
        // 到期已处理或已关闭的清单不再接受编辑：明细要么已进捐赠，要么占用已释放。
        BizException.isTrue(current.status == Statuses.Departure.OPEN.code(), ResultCode.INVALID_STATE);
        row.id = current.id;
        BizException.isTrue(lists.updateBasic(row) == 1, ResultCode.INVALID_STATE);
        sync(row.id, itemIds, authorized, user.userId());
        return Result.ok(lists.findSummary(row.id));
    }

    /** API-102：本人清单分页。 */
    @Override
    @Transactional(readOnly = true)
    public Result<Page<DepartureSummary>> my(DepartureQuery query) {
        var user = UserContext.require();
        Integer status = query.getStatus();
        BizException.isTrue(status == null || status >= Statuses.Departure.OPEN.code()
                && status <= Statuses.Departure.CLOSED.code(), ResultCode.PARAM_ERROR);
        return Result.ok(PageUtils.load(lists.countMine(user.userId(), status), query,
                () -> lists.findMine(user.userId(), status, PageUtils.offset(query), PageUtils.pageSize(query))));
    }

    /** API-103：清单详情，含逐件明细。 */
    @Override
    @Transactional(readOnly = true)
    public Result<DepartureView> detail(DepartureIdDto input) {
        var user = UserContext.require();
        var list = lists.findById(input.listId());
        BizException.isTrue(list != null, ResultCode.NOT_FOUND);
        BizException.isTrue(user.userId().equals(list.userId), ResultCode.FORBIDDEN);
        var rows = details.findByListId(list.id).stream()
                .filter(row -> row.isDeleted == null || row.isDeleted == 0).toList();
        var itemIds = rows.stream().map(row -> row.itemId).distinct().toList();
        Map<Integer, Item> found = itemIds.isEmpty() ? Map.of() : items.findByIds(itemIds).stream()
                .collect(Collectors.toMap(item -> item.id, item -> item));
        Map<Integer, String> covers = itemIds.isEmpty() ? Map.of() : images.findCovers(itemIds).stream()
                .collect(Collectors.toMap(image -> image.itemId, image -> image.filePath));
        var views = rows.stream().map(row -> new DepartureItemView(row.id,
                summaryOf(found.get(row.itemId), covers.get(row.itemId)),
                row.authorized != null && row.authorized == AUTHORIZED, row.status)).toList();
        int authorized = (int) views.stream().filter(DepartureItemView::authorized).count();
        return Result.ok(new DepartureView(list.id, list.name, list.deadline, list.status, list.clubId,
                views.size(), authorized, views));
    }

    /** API-104：关闭清单，停止后续自动转捐并释放未生成申请的明细。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @AuditLog(operation = "departure.close", bizType = "departure")
    public Result<DepartureSummary> close(DepartureCloseDto input) {
        var user = UserContext.require();
        var list = lists.findForUpdate(input.listId());
        BizException.isTrue(list != null, ResultCode.NOT_FOUND);
        BizException.isTrue(user.userId().equals(list.userId), ResultCode.FORBIDDEN);
        BizException.isTrue(list.status == Statuses.Departure.OPEN.code(), ResultCode.INVALID_STATE);
        BizException.isTrue(lists.close(list.id) == 1, ResultCode.INVALID_STATE);
        // 只释放「还没生成快捐申请」的明细；已转待审或被拒收的保持占用，等申请自身终结。
        details.releaseUnlinked(list.id);
        String closeReason = input.reason() == null || input.reason().isBlank() ? null : input.reason().strip();
        AuditContext.change(list.id, Statuses.Departure.OPEN.code(), Statuses.Departure.CLOSED.code(), null,
                closeReason);
        if (closeReason != null) {
            // 关闭原因随审计摘要写入 oper_log（summary.detail），应用日志同样保留一份便于排查。
            LOG.info("Departure list {} closed by user {}: {}", list.id, user.userId(), closeReason);
        }
        return Result.ok(lists.findSummary(list.id));
    }

    private void attach(Integer listId, Integer itemId, boolean authorized, Integer ownerId) {
        checkAttachable(itemId, ownerId);
        var row = new DepartureItem();
        row.listId = listId;
        row.itemId = itemId;
        row.authorized = authorized ? AUTHORIZED : NOT_AUTHORIZED;
        row.activeItemId = itemId;
        row.status = Statuses.DepartureItem.PENDING.code();
        try {
            BizException.isTrue(details.insert(row) == 1, ResultCode.SYSTEM_ERROR);
        } catch (DuplicateKeyException occupied) {
            // uk_departure_active 兜住并发：同一件物品同时进两份有效清单只允许一份成功。
            throw new BizException(ResultCode.INVALID_STATE);
        }
    }

    private void checkAttachable(Integer itemId, Integer ownerId) {
        var item = items.findById(itemId);
        BizException.isTrue(item != null, ResultCode.NOT_FOUND);
        // API-101 失败分支：物品不属于本人或已在其他有效清单，均按 2005 处理。
        BizException.isTrue(ownerId.equals(item.ownerId), ResultCode.INVALID_STATE);
        // 只有可流转的物品才可能被转捐，其余状态加进清单也不可能通过到期复查。
        BizException.isTrue(item.status == Statuses.Item.LIVE.code(), ResultCode.INVALID_STATE);
        BizException.isTrue(details.findActiveByItem(itemId) == null, ResultCode.INVALID_STATE);
    }

    private void sync(Integer listId, List<Integer> itemIds, boolean authorized, Integer ownerId) {
        var existing = details.findByListId(listId);
        Map<Integer, DepartureItem> byItem = new HashMap<>();
        for (var detail : existing) {
            byItem.putIfAbsent(detail.itemId, detail);
        }
        var wanted = new LinkedHashSet<>(itemIds);
        for (var detail : existing) {
            boolean alive = detail.isDeleted == null || detail.isDeleted == 0;
            if (!alive) {
                continue;
            }
            if (wanted.contains(detail.itemId)) {
                continue;
            }
            // 已流转、已转待审、被拒收的明细是既成事实，不允许从清单里抹掉。
            BizException.isTrue(detail.status != null && detail.status == Statuses.DepartureItem.PENDING.code(),
                    ResultCode.INVALID_STATE);
            BizException.isTrue(details.softDelete(listId, detail.itemId) == 1, ResultCode.INVALID_STATE);
        }
        for (Integer itemId : itemIds) {
            var detail = byItem.get(itemId);
            if (detail == null) {
                attach(listId, itemId, authorized, ownerId);
                continue;
            }
            if (detail.isDeleted != null && detail.isDeleted == 1) {
                // uk_list_item 不做逻辑删除豁免，重新加入只能复活原行。
                checkAttachable(itemId, ownerId);
                var reviving = new DepartureItem();
                reviving.listId = listId;
                reviving.itemId = itemId;
                reviving.authorized = authorized ? AUTHORIZED : NOT_AUTHORIZED;
                reviving.activeItemId = itemId;
                BizException.isTrue(details.revive(reviving) == 1, ResultCode.INVALID_STATE);
            }
        }
        details.updateAuthorized(listId, itemIds, authorized ? AUTHORIZED : NOT_AUTHORIZED);
    }

    private ItemSummary summaryOf(Item item, String cover) {
        // 物品被软删后明细仍留在清单里，此时只保留明细状态，物品摘要为 null。
        return item == null ? null : new ItemSummary(item.id, item.title, cover, item.conditionLevel,
                item.tradeMode, item.price, item.expectItem, item.campus, item.status, item.createdAt);
    }
}
