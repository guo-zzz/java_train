package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.mapper.DemandMatchMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class DemandMatching {
    private final DemandMapper demands;
    private final DemandMatchMapper matches;
    private final TradeSupport support;
    private final edu.csu.campusloop.common.CacheService cache;

    public DemandMatching(DemandMapper demands, DemandMatchMapper matches, TradeSupport support,
                          edu.csu.campusloop.common.CacheService cache) {
        this.cache = cache;
        this.demands = demands;
        this.matches = matches;
        this.support = support;
    }

    public void onItem(int id) { match(null, id, null); }
    public void onDemand(int id) {
        match(id, null, null);
        DemandServiceImpl.invalidateAfterCommit(cache, demands.findById(id));
    }

    // 两笔审核各自提交前可能互不可见。定时按唯一键补齐漏掉的匹配。
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void reconcile(int limit) {
        match(null, null, limit);
    }

    private void match(Integer demandId, Integer itemId, Integer limit) {
        for (var row : matches.candidates(demandId, itemId, limit)) {
            if (row.id == null) {
                row.source = Statuses.MatchSource.SYSTEM.code();
                row.status = Statuses.DemandMatch.NOTIFIED.code();
                row.matchReason = "同校区同规格匹配";
                try {
                    matches.insert(row);
                } catch (DuplicateKeyException alreadyMatched) {
                    continue;
                }
            } else if (matches.renew(row.id) == 0) {
                continue;
            }
            var d = demands.findById(row.demandId);
            support.notice("demand", d.id, d.userId, "match-" + row.id, "有新的物品符合求物条件");
        }
    }
}
