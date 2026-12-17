package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.DonationApplyDto;
import edu.csu.campusloop.dto.DonationAuditDto;
import edu.csu.campusloop.dto.DonationCancelDto;
import edu.csu.campusloop.dto.DonationReceiveDto;
import edu.csu.campusloop.entity.Donation;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.ClubMapper;
import edu.csu.campusloop.mapper.DepartureItemMapper;
import edu.csu.campusloop.mapper.DonationMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.query.DonationListQuery;
import edu.csu.campusloop.service.DonationService;
import edu.csu.campusloop.util.HashUtil;
import edu.csu.campusloop.util.IdGen;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.DonationAuditView;
import edu.csu.campusloop.vo.DonationSummary;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonationServiceImpl implements DonationService {
    private static final DateTimeFormatter WAREHOUSE_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final DonationMapper donations;
    private final ItemMapper items;
    private final ClubMapper clubs;
    private final UserMapper users;
    private final DepartureItemMapper departureItems;
    private final ItemStateService itemStates;
    private final ClubScopePolicy scopePolicy;
    private final OwnershipGuard ownership;
    private final NotifyOutboxService outbox;

    public DonationServiceImpl(DonationMapper donations, ItemMapper items, ClubMapper clubs, UserMapper users,
                               DepartureItemMapper departureItems, ItemStateService itemStates,
                               ClubScopePolicy scopePolicy,
                               OwnershipGuard ownership, NotifyOutboxService outbox) {
        this.donations = donations;
        this.items = items;
        this.clubs = clubs;
        this.users = users;
        this.departureItems = departureItems;
        this.itemStates = itemStates;
        this.scopePolicy = scopePolicy;
        this.ownership = ownership;
        this.outbox = outbox;
    }

    /** API-020：提交快捐申请。先建申请，再按申请主键条件占用物品。 */
    @Override
    @Idempotent(api = "API-020")
    @Transactional(rollbackFor = Exception.class)
    public Result<DonationSummary> apply(DonationApplyDto input) {
        var user = ownership.requireVerifiedStudent();
        var item = items.findById(input.itemId());
        BizException.isTrue(item != null, ResultCode.NOT_FOUND);
        // API-020 把「不属于本人、非在售、已被占用」统一收敛为 2008，避免暴露他人物品的占用信息。
        BizException.isTrue(user.userId().equals(item.ownerId) && item.status == Statuses.Item.LIVE.code()
                && item.lockType == null && item.lockRefId == null, ResultCode.DONATION_ITEM_UNAVAILABLE);
        var club = clubs.findById(input.clubId());
        BizException.isTrue(club != null, ResultCode.NOT_FOUND);
        BizException.isTrue(club.status == Statuses.Club.RECEIVING.code(), ResultCode.CLUB_UNAVAILABLE);
        // 接收范围与社团当前说明、启用的分类策略逐项核对；配置缺失或说明已变更时不得受理。
        scopePolicy.requireAccepts(club, item.categoryId);

        var donation = new Donation();
        donation.itemId = item.id;
        donation.donorId = user.userId();
        donation.clubId = club.id;
        donation.purpose = "闲置物品快捐";
        donation.status = Statuses.Donation.PENDING.code();
        donation.activeItemId = item.id;
        donation.certificateStatus = Statuses.Certificate.NOT_READY.code();
        try {
            BizException.isTrue(donations.insert(donation) == 1, ResultCode.SYSTEM_ERROR);
        } catch (DuplicateKeyException occupied) {
            // uk_active_item 兜住同一物品的并发申请；与随后条件锁物失败同样按 2004 处理。
            throw new BizException(ResultCode.ITEM_LOCKED);
        }
        // 建单必须早于锁物：lock_ref_id 要指向刚取得的申请主键，失败时整个事务连同申请一起回滚。
        itemStates.reserve(item.id, user.userId(), ItemStateService.LockSource.DONATION, donation.id);

        for (Integer member : users.activeClubUsers(club.id)) {
            outbox.enqueue("donation:apply:" + donation.id + ":" + member, member, "audit", "donation", donation.id,
                    new NotifyOutboxService.Payload("收到待审快捐", "有一件快捐申请等待社团审核。"));
        }
        return Result.ok(donations.findSummary(donation.id));
    }

    /** API-021：学生看本人、社团看本社团、管理员看全部；查询参数 role 不参与权限判断。 */
    @Override
    @Transactional(readOnly = true)
    public Result<Page<DonationSummary>> list(DonationListQuery query) {
        var user = UserContext.require();
        Integer status = query.getStatus();
        BizException.isTrue(status == null || status >= Statuses.Donation.PENDING.code()
                && status <= Statuses.Donation.CANCELLED.code(), ResultCode.PARAM_ERROR);
        Integer donorId = user.role() == Role.STUDENT ? user.userId() : null;
        Integer clubId = user.role() == Role.CLUB ? user.clubId() : null;
        BizException.isTrue(user.role() != Role.CLUB || clubId != null, ResultCode.FORBIDDEN);
        BizException.isTrue(query.getFrom() == null || query.getTo() == null
                || !query.getFrom().isAfter(query.getTo()), ResultCode.PARAM_ERROR);
        long total = donations.countList(donorId, clubId, query);
        return Result.ok(PageUtils.load(total, query,
                () -> donations.findList(donorId, clubId, query, PageUtils.offset(query), PageUtils.pageSize(query))));
    }

    /** API-022：本社团审核。通过只推进到待收货；拒收释放占用并让物品恢复可流转。 */
    @Override
    @Idempotent(api = "API-022")
    @AuditLog(operation = "donation.audit", bizType = "donation")
    @Transactional(rollbackFor = Exception.class)
    public Result<DonationAuditView> audit(DonationAuditDto input) {
        var user = UserContext.require();
        var donation = donations.findForUpdate(input.donationId());
        BizException.isTrue(donation != null, ResultCode.NOT_FOUND);
        requireReceiverClubOrAdmin(donation, user);
        BizException.isTrue(donation.status == Statuses.Donation.PENDING.code(), ResultCode.INVALID_STATE);
        boolean pass = Boolean.TRUE.equals(input.pass());
        String remark = optional(input.remark());
        BizException.isTrue(pass || remark != null, ResultCode.PARAM_ERROR);

        int before = Statuses.Donation.PENDING.code();
        int after;
        if (pass) {
            // 审核只确认资格，不生成凭证号，也不改动物品占用。
            requireStillLocked(donation);
            BizException.isTrue(donations.approve(donation.id, user.userId(), remark) == 1,
                    ResultCode.INVALID_STATE);
            after = Statuses.Donation.RECEIVING.code();
        } else {
            // 先按锁归属释放物品，再关闭申请；任一步失败都回滚，不会留下既拒收又锁物的状态。
            itemStates.resolve(Set.of(donation.itemId), ItemStateService.LockSource.DONATION, donation.id,
                    Statuses.Item.LIVE);
            BizException.isTrue(donations.reject(donation.id, user.userId(), remark) == 1,
                    ResultCode.INVALID_STATE);
            if (donation.departureItemId != null) {
                BizException.isTrue(departureItems.resolveDonation(donation.departureItemId,
                        Statuses.DepartureItem.DONATION_REJECTED.code()) == 1, ResultCode.INVALID_STATE);
            }
            after = Statuses.Donation.REJECTED.code();
            boolean fromDeparture = donation.departureItemId != null;
            outbox.enqueue("donation:reject:" + donation.id + ":" + donation.donorId, donation.donorId,
                    fromDeparture ? "departure" : "audit", "donation", donation.id,
                    new NotifyOutboxService.Payload(fromDeparture ? "离校转捐被拒收，请本人另行处理" : "快捐申请被拒收",
                            fromDeparture ? "离校清单中的物品未通过社团审核，已解除转捐占用，请本人查看清单并另行处理。"
                                    : "快捐申请未通过审核，物品已恢复，请另行处理。"));
        }
        AuditContext.change(donation.id, before, after, null);
        return Result.ok(new DonationAuditView(donation.id, after, remark));
    }

    /** API-073：实际收货入库。物品完成、申请登记入库与凭证元数据在同一事务提交。 */
    @Override
    @Idempotent(api = "API-073")
    @AuditLog(operation = "donation.receive", bizType = "donation")
    @Transactional(rollbackFor = Exception.class)
    public Result<DonationSummary> receive(DonationReceiveDto input) {
        var user = UserContext.require();
        var donation = donations.findForUpdate(input.donationId());
        BizException.isTrue(donation != null, ResultCode.NOT_FOUND);
        requireReceiverClubOrAdmin(donation, user);
        if (donation.status == Statuses.Donation.RECEIVED.code()) {
            // 不同幂等键的重复收货也按已入库事实返回同一结果，绝不再生成第二个凭证号。
            return Result.ok(donations.findSummary(donation.id));
        }
        BizException.isTrue(donation.status == Statuses.Donation.RECEIVING.code(), ResultCode.INVALID_STATE);
        LocalDateTime receivedAt = input.receivedAt() == null ? TimeUtil.now() : input.receivedAt();
        BizException.isTrue(!receivedAt.isAfter(TimeUtil.now()), ResultCode.PARAM_ERROR);
        String remark = optional(input.remark());

        String certificateNo = IdGen.certificateNo();
        String certificateHash = HashUtil.sha256(IdGen.token());
        String warehouseRef = "WH-" + donation.id + "-" + receivedAt.format(WAREHOUSE_TIME);
        // 只有真正入库后才推进物品和离校明细；PDF 生成随后由定时任务在事务外完成。
        itemStates.resolve(Set.of(donation.itemId), ItemStateService.LockSource.DONATION, donation.id,
                Statuses.Item.COMPLETE);
        BizException.isTrue(donations.receive(donation.id, user.userId(), receivedAt, warehouseRef,
                certificateNo, certificateHash, remark) == 1, ResultCode.INVALID_STATE);
        if (donation.departureItemId != null) {
            BizException.isTrue(departureItems.resolveDonation(donation.departureItemId,
                    Statuses.DepartureItem.TRADED.code()) == 1, ResultCode.INVALID_STATE);
        }
        AuditContext.change(donation.id, Statuses.Donation.RECEIVING.code(), Statuses.Donation.RECEIVED.code(),
                null, warehouseRef);
        // 入库通知以设计约定的业务事件键去重；通知投递失败不回滚已成立的入库事实。
        outbox.enqueue("donation:" + donation.id + ":received", donation.donorId, "audit", "donation",
                donation.id, new NotifyOutboxService.Payload("捐赠已入库", "您的捐赠已实际入库，凭证生成中。"));
        return Result.ok(donations.findSummary(donation.id));
    }

    /** API-074：捐赠人（或管理员）撤销尚未入库的申请，释放物品占用。 */
    @Override
    @Idempotent(api = "API-074")
    @AuditLog(operation = "donation.cancel", bizType = "donation", critical = false)
    @Transactional(rollbackFor = Exception.class)
    public Result<DonationSummary> cancel(DonationCancelDto input) {
        var user = UserContext.require();
        var donation = donations.findForUpdate(input.donationId());
        BizException.isTrue(donation != null, ResultCode.NOT_FOUND);
        BizException.isTrue(user.role() == Role.ADMIN || user.userId().equals(donation.donorId),
                ResultCode.FORBIDDEN);
        BizException.isTrue(donation.status == Statuses.Donation.PENDING.code()
                || donation.status == Statuses.Donation.RECEIVING.code(), ResultCode.INVALID_STATE);
        String reason = optional(input.reason());

        itemStates.resolve(Set.of(donation.itemId), ItemStateService.LockSource.DONATION, donation.id,
                Statuses.Item.LIVE);
        BizException.isTrue(donations.cancel(donation.id, reason) == 1, ResultCode.INVALID_STATE);
        if (donation.departureItemId != null) {
            // 已转入离校清单的明细不能回到待处理，按「拒收待本人处理」留痕并释放清单占用。
            BizException.isTrue(departureItems.resolveDonation(donation.departureItemId,
                    Statuses.DepartureItem.DONATION_REJECTED.code()) == 1, ResultCode.INVALID_STATE);
        }
        AuditContext.change(donation.id, donation.status, Statuses.Donation.CANCELLED.code(), null, reason);
        return Result.ok(donations.findSummary(donation.id));
    }

    private void requireReceiverClubOrAdmin(Donation donation, UserContext.Principal user) {
        if (user.role() == Role.ADMIN) {
            return;
        }
        BizException.isTrue(user.role() == Role.CLUB, ResultCode.FORBIDDEN);
        ownership.requireClub(donation.clubId);
    }

    private void requireStillLocked(Donation donation) {
        Item item = items.findForUpdate(donation.itemId);
        BizException.isTrue(item != null && item.status == Statuses.Item.LOCKED.code()
                && ItemStateService.LockSource.DONATION.name().equalsIgnoreCase(item.lockType)
                && donation.id.equals(item.lockRefId), ResultCode.INVALID_STATE);
    }

    private static String optional(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
