package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.DemandIdDto;
import edu.csu.campusloop.dto.DemandPublishDto;
import edu.csu.campusloop.dto.DemandRespondDto;
import edu.csu.campusloop.dto.DemandUpdateDto;
import edu.csu.campusloop.dto.DemandWithdrawDto;
import edu.csu.campusloop.query.DemandQuery;
import edu.csu.campusloop.query.HotQuery;
import edu.csu.campusloop.query.MatchQuery;
import edu.csu.campusloop.service.DemandMatchService;
import edu.csu.campusloop.service.DemandService;
import edu.csu.campusloop.vo.DemandSummary;
import edu.csu.campusloop.vo.DemandView;
import edu.csu.campusloop.vo.HotDemandView;
import edu.csu.campusloop.vo.MatchView;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/demand")
public class DemandController {
    private final DemandService demands;
    private final DemandMatchService demandMatches;

    public DemandController(DemandService demands, DemandMatchService demandMatches) {
        this.demands = demands;
        this.demandMatches = demandMatches;
    }

    /** API-085：发布求物，保存为待审。 */
    @PostMapping("/publish")
    public Result<DemandSummary> publish(@Valid @RequestBody DemandPublishDto input) {
        return demands.publish(input);
    }

    /** API-086：本人更新求物，修改后退回待审。 */
    @PostMapping("/update")
    public Result<DemandSummary> update(@Valid @RequestBody DemandUpdateDto input) {
        return demands.update(input);
    }

    /** API-087：本人撤回求物并通知有效响应的供给人。 */
    @PostMapping("/withdraw")
    public Result<DemandSummary> withdraw(@Valid @RequestBody DemandWithdrawDto input) {
        return demands.withdraw(input);
    }

    /** API-088：公开广场或我的需求分页。 */
    @GetMapping("/list")
    public Result<Page<DemandSummary>> list(DemandQuery query) {
        return demands.list(query);
    }

    /** API-089：需求详情。 */
    @GetMapping("/detail")
    public Result<DemandView> detail(@Valid DemandIdDto input) {
        return demands.detail(input);
    }

    /** API-090：按校区、分类与规格汇总的热门求购。 */
    @GetMapping("/hot")
    public Result<List<HotDemandView>> hot(@Valid HotQuery query) {
        return demands.hot(query);
    }

    /** API-091：对需求发起“我有这件”的主动响应。 */
    @PostMapping("/respond")
    public Result<MatchView> respond(@Valid @RequestBody DemandRespondDto input) {
        return demands.respond(input);
    }

    /** API-092：本人相关匹配记录分页。 */
    @GetMapping("/matches")
    public Result<Page<MatchView>> matches(@Valid MatchQuery query) {
        return demandMatches.matches(query);
    }
}
