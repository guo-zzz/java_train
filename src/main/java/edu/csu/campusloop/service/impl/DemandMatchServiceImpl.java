package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.mapper.DemandMatchMapper;
import edu.csu.campusloop.query.MatchQuery;
import edu.csu.campusloop.service.DemandMatchService;
import edu.csu.campusloop.vo.MatchView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DemandMatchServiceImpl implements DemandMatchService {
    private final DemandMatchMapper matches;
    private final DemandMapper demands;

    public DemandMatchServiceImpl(DemandMatchMapper matches, DemandMapper demands) {
        this.matches = matches;
        this.demands = demands;
    }

    /** API-092：登录后只能查看本人发起的需求或本人作为供给人的匹配记录。 */
    @Override
    @Transactional(readOnly = true)
    public Result<Page<MatchView>> matches(MatchQuery query) {
        BizException.isTrue(query != null, ResultCode.PARAM_ERROR);
        String scope = query.getScope();
        BizException.isTrue(scope == null || "mine".equals(scope) || "supplier".equals(scope),
                ResultCode.PARAM_ERROR);
        Integer demandId = query.getDemandId();
        BizException.isTrue(demandId == null || demandId > 0, ResultCode.PARAM_ERROR);
        BizException.isTrue(demandId != null || scope != null, ResultCode.PARAM_ERROR);

        var user = UserContext.require();
        Integer ownerId = null;
        Integer supplierId = null;
        if (demandId != null) {
            var demand = demands.findById(demandId);
            BizException.isTrue(demand != null, ResultCode.NOT_FOUND);
            boolean isOwner = user.userId().equals(demand.userId);
            if (!isOwner) {
                boolean isSupplier = matches.countMatches(demandId, null, user.userId()) > 0;
                BizException.isTrue(isSupplier, ResultCode.FORBIDDEN);
            }
            if ("mine".equals(scope)) {
                ownerId = user.userId();
            } else if ("supplier".equals(scope)) {
                supplierId = user.userId();
            } else if (!isOwner) {
                supplierId = user.userId();
            }
        } else if ("mine".equals(scope)) {
            ownerId = user.userId();
        } else {
            supplierId = user.userId();
        }

        final Integer ownerFilter = ownerId;
        final Integer supplierFilter = supplierId;
        long total = matches.countMatches(demandId, ownerFilter, supplierFilter);
        return Result.ok(PageUtils.load(total, query, () -> matches.findMatches(demandId, ownerFilter,
                supplierFilter, PageUtils.offset(query), PageUtils.pageSize(query))));
    }
}
