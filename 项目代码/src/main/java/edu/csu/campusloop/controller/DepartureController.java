package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.DepartureCloseDto;
import edu.csu.campusloop.dto.DepartureIdDto;
import edu.csu.campusloop.dto.DepartureSaveDto;
import edu.csu.campusloop.query.DepartureQuery;
import edu.csu.campusloop.service.DepartureService;
import edu.csu.campusloop.vo.DepartureSummary;
import edu.csu.campusloop.vo.DepartureView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/departure")
@RequireRole(Role.STUDENT)
public class DepartureController {
    private final DepartureService departures;

    public DepartureController(DepartureService departures) {
        this.departures = departures;
    }

    /** API-101：创建或编辑清单，并逐件授权到期转捐。 */
    @PostMapping("/save")
    public Result<DepartureSummary> save(@Valid @RequestBody DepartureSaveDto input) {
        return departures.save(input);
    }

    /** API-102：本人清单分页。 */
    @GetMapping("/my")
    public Result<Page<DepartureSummary>> my(DepartureQuery query) {
        return departures.my(query);
    }

    /** API-103：清单详情。 */
    @GetMapping("/detail")
    public Result<DepartureView> detail(@Valid DepartureIdDto input) {
        return departures.detail(input);
    }

    /** API-104：关闭清单，停止后续自动转捐。 */
    @PostMapping("/close")
    public Result<DepartureSummary> close(@Valid @RequestBody DepartureCloseDto input) {
        return departures.close(input);
    }
}
