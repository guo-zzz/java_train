package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.DonationApplyDto;
import edu.csu.campusloop.dto.DonationAuditDto;
import edu.csu.campusloop.dto.DonationCancelDto;
import edu.csu.campusloop.dto.DonationReceiveDto;
import edu.csu.campusloop.query.DonationListQuery;
import edu.csu.campusloop.service.DonationService;
import edu.csu.campusloop.vo.DonationAuditView;
import edu.csu.campusloop.vo.DonationSummary;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/donation")
public class DonationController {
    private final DonationService donations;

    public DonationController(DonationService donations) {
        this.donations = donations;
    }

    /** API-020：学生提交快捐申请，申请先建单再锁定物品。 */
    @PostMapping("/apply")
    @RequireRole(Role.STUDENT)
    public Result<DonationSummary> apply(@Valid @RequestBody DonationApplyDto input) {
        return donations.apply(input);
    }

    /** API-021：学生看本人捐赠，社团看本社团，管理员看全部；role 不参与越权判断。 */
    @GetMapping("/list")
    public Result<Page<DonationSummary>> list(DonationListQuery query) {
        return donations.list(query);
    }

    /** API-022：本社团审核，通过转待收货，拒收释放物品占用。 */
    @PostMapping("/audit")
    @RequireRole({Role.CLUB, Role.ADMIN})
    public Result<DonationAuditView> audit(@Valid @RequestBody DonationAuditDto input) {
        return donations.audit(input);
    }

    /** API-073：实际收货入库，入库后才进入凭证生成。 */
    @PostMapping("/receive")
    @RequireRole({Role.CLUB, Role.ADMIN})
    public Result<DonationSummary> receive(@Valid @RequestBody DonationReceiveDto input) {
        return donations.receive(input);
    }

    /** API-074：捐赠人撤销尚未入库的申请。 */
    @PostMapping("/cancel")
    @RequireRole({Role.STUDENT, Role.ADMIN})
    public Result<DonationSummary> cancel(@Valid @RequestBody DonationCancelDto input) {
        return donations.cancel(input);
    }
}
