package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.common.SessionManager;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.ItemIdDto;
import edu.csu.campusloop.query.AdminUserQuery;
import edu.csu.campusloop.query.AuditQuery;
import edu.csu.campusloop.query.CatalogListQuery;
import edu.csu.campusloop.query.ItemMyQuery;
import edu.csu.campusloop.query.ItemSearchQuery;
import edu.csu.campusloop.query.LogQuery;
import edu.csu.campusloop.query.NotifyQuery;
import edu.csu.campusloop.query.ReportListQuery;
import edu.csu.campusloop.query.TemplateListQuery;
import edu.csu.campusloop.service.ContentAuditService;
import edu.csu.campusloop.service.AccountAdminService;
import edu.csu.campusloop.service.ClubService;
import edu.csu.campusloop.service.CourseService;
import edu.csu.campusloop.service.DictService;
import edu.csu.campusloop.service.ItemService;
import edu.csu.campusloop.service.NotificationService;
import edu.csu.campusloop.service.ProfileService;
import edu.csu.campusloop.service.ReportService;
import edu.csu.campusloop.service.RecommendService;
import edu.csu.campusloop.service.TemplateService;
import edu.csu.campusloop.service.UiPageService;
import edu.csu.campusloop.vo.OperLogView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class HomeController {
    private record Module(String title, String summary, String empty, boolean privatePage) {}

    private static final Map<String, Module> MODULES = Map.of(
            "skill", new Module("技能大厅", "技能互助", "暂无技能", false),
            "demand", new Module("求物广场", "发布求物需求，与有闲置的同学联系。", "暂无公开求物", false),
            "chat", new Module("匿名会话", "按会话代号交流，认证状态显示在代号旁。", "暂无会话", true),
            "swap", new Module("三人换物", "连接三方的闲置与需求，完成循环交换。", "暂无换物小组", true),
            "departure", new Module("离校清单", "集中整理离校前需要流转的物品。", "暂无离校清单", true),
            "activity", new Module("校园活动", "查看校园内的循环流转与公益活动。", "暂无公开活动", false));
    private static final ZoneId CAMPUS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 与 DictServiceImpl 的类型白名单保持一致，避免页面把非法类型传进服务层。 */
    private static final Set<String> DICT_TYPES =
            Set.of("condition", "campus", "place", "credit_rule", "credit_level");

    private final SessionManager sessions;
    private final ItemService items;
    private final NotificationService notifications;
    private final UiPageService pages;
    private final TemplateService templates;
    private final ProfileService profiles;
    private final ContentAuditService audits;
    private final DictService dictionaries;
    private final ReportService reports;
    private final OperLogService logs;
    private final AccountAdminService accounts;
    private final CourseService courses;
    private final ClubService clubs;
    private final RecommendService recommendations;

    public HomeController(SessionManager sessions, ItemService items, NotificationService notifications,
                          UiPageService pages, TemplateService templates, ProfileService profiles,
                          ContentAuditService audits, DictService dictionaries, ReportService reports,
                          OperLogService logs, AccountAdminService accounts, CourseService courses,
                          ClubService clubs, RecommendService recommendations) {
        this.sessions = sessions;
        this.items = items;
        this.notifications = notifications;
        this.pages = pages;
        this.templates = templates;
        this.profiles = profiles;
        this.audits = audits;
        this.dictionaries = dictionaries;
        this.reports = reports;
        this.logs = logs;
        this.accounts = accounts;
        this.courses = courses;
        this.clubs = clubs;
        this.recommendations = recommendations;
    }

    @ModelAttribute
    void sessionModel(Model model, HttpServletRequest request, HttpServletResponse response) {
        model.addAttribute("ctx", request.getContextPath());
        response.setHeader("Cache-Control", "no-store");
        if (request.getRequestURI().startsWith(request.getContextPath() + "/pages/media/")) {
            return;
        }
        model.addAttribute("csrfToken", sessions.csrfToken(request));
        var user = UserContext.current();
        model.addAttribute("signedIn", user != null);
        if (user != null) {
            model.addAttribute("role", user.role().code());
            model.addAttribute("verifyStatus", user.verifyStatus());
            model.addAttribute("verified", Integer.valueOf(Statuses.Verify.APPROVED.code()).equals(user.verifyStatus()));
            model.addAttribute("tradeVerified", Statuses.Verify.permitsStudentActivity(user.verifyStatus()));
            model.addAttribute("canPublish", user.role() == Role.STUDENT
                    && Statuses.Verify.permitsStudentActivity(user.verifyStatus()));
        }
    }

    @GetMapping({"/", "/home", "/pages/items"})
    public String catalog(@ModelAttribute("filters") ItemSearchQuery query, HttpServletRequest request, Model model) {
        boolean home = !request.getRequestURI().equals(request.getContextPath() + "/pages/items");
        model.addAttribute("home", home);
        model.addAttribute("campuses", pages.campuses());
        model.addAttribute("conditions", pages.conditions());
        model.addAttribute("categories", pages.categories(true));
        model.addAttribute("results", pageWithinBounds(query, () -> items.search(query).data()));
        return view(model, "catalog", home ? "校园闲置互助流转平台" : "物品广场");
    }

    @GetMapping("/pages/items/{id}")
    public String detail(@PathVariable int id, Model model) {
        try {
            var detail = items.viewDetail(new ItemIdDto(id)).data();
            model.addAttribute("item", detail);
            model.addAttribute("similarItems", recommendations.similar(id));
            model.addAttribute("itemStatuses", ITEM_STATUSES);
            model.addAttribute("campuses", pages.campuses());
            model.addAttribute("conditions", pages.conditions());
        } catch (BizException failure) {
            if (failure.resultCode() != ResultCode.NOT_FOUND) {
                throw failure;
            }
            model.addAttribute("emptyTitle", "该物品已下线或不可访问");
        }
        return view(model, "detail", "物品详情");
    }

    @GetMapping("/pages/media/items/{id}/{position}")
    public ResponseEntity<Resource> itemImage(@PathVariable int id, @PathVariable int position) {
        return pages.itemImage(id, position).response();
    }

    @GetMapping("/pages/media/avatars/{id}")
    public ResponseEntity<Resource> avatarImage(@PathVariable int id) {
        return pages.avatarImage(id).response();
    }

    @GetMapping("/pages/login")
    public String login(@RequestParam(defaultValue = "") String next, Model model) {
        model.addAttribute("campuses", pages.campuses());
        if (next.matches("/pages/(publish|trade|profile|messages|dashboard|ledger|donation|admin/audit|admin/config|admin/report|admin/log|admin/account|items/[0-9]+|modules/(skill|demand|chat|swap|departure|activity))")) {
            model.addAttribute("afterLogin", next);
        }
        return view(model, "login", "登录");
    }

    @GetMapping("/pages/publish")
    public String publish(Model model) {
        if (canEditItems(model, "/pages/publish")) {
            model.addAttribute("categories", pages.categories(false));
            model.addAttribute("campuses", pages.campuses());
            model.addAttribute("conditions", pages.conditions());
            model.addAttribute("courses", pages.courses());
            model.addAttribute("templates", templates.list(new TemplateListQuery()).data().list());
        }
        return view(model, "publish", "发布闲置");
    }

    @GetMapping("/pages/profile")
    public String profile(ItemMyQuery query, Model model) {
        if (allowed(model, null, "/pages/profile")) {
            model.addAttribute("profile", pages.profile());
            model.addAttribute("me", profiles.profile().data());
            model.addAttribute("campuses", pages.campuses());
            model.addAttribute("itemStatuses", ITEM_STATUSES);
            model.addAttribute("results", pageWithinBounds(query, () -> items.my(query).data()));
        }
        return view(model, "profile", "个人中心");
    }

    @GetMapping("/pages/items/{id}/edit")
    public String editItem(@PathVariable int id, Model model) {
        if (canEditItems(model, "/pages/items/" + id + "/edit")) {
            try {
                model.addAttribute("editItem", items.detailForEdit(new ItemIdDto(id)).data());
                model.addAttribute("categories", pages.categories(false));
                model.addAttribute("campuses", pages.campuses());
                model.addAttribute("conditions", pages.conditions());
                model.addAttribute("courses", pages.courses());
                model.addAttribute("activePage", "profile");
            } catch (BizException failure) {
                var code = failure.resultCode();
                if (code != ResultCode.NOT_FOUND && code != ResultCode.FORBIDDEN && code != ResultCode.INVALID_STATE) {
                    throw failure;
                }
                model.addAttribute("emptyTitle", "该物品不可编辑");
            }
        }
        return view(model, "publish", "编辑闲置");
    }

    @GetMapping("/pages/messages")
    public String messages(NotifyQuery query, Model model) {
        if (allowed(model, null, "/pages/messages")) {
            model.addAttribute("results", pageWithinBounds(query, () -> notifications.list(query).data()));
        }
        return view(model, "messages", "消息中心");
    }

    @GetMapping("/pages/donation")
    public String donation(Model model) {
        if (allowed(model, null, "/pages/donation")) {
            model.addAttribute("clubs", pages.receivingClubs());
        }
        return view(model, "donation", "闲置快捐");
    }

    @GetMapping("/pages/dashboard")
    public String dashboard(Model model) {
        if (allowed(model, Role.ADMIN, "/pages/dashboard")) {
            model.addAttribute("campuses", pages.campuses());
            model.addAttribute("categories", pages.categories(false));
            dates(model);
        }
        return view(model, "dashboard", "数据看板");
    }

    @GetMapping("/pages/admin/audit")
    public String adminAudit(AuditQuery query, Model model) {
        if (allowed(model, Role.ADMIN, "/pages/admin/audit")) {
            model.addAttribute("campuses", pages.campuses());
            model.addAttribute("results", pageWithinBounds(query, () -> audits.itemPending(query).data()));
        }
        return view(model, "admin-audit", "内容审核后台");
    }

    @GetMapping("/pages/admin/config")
    public String adminConfig(@RequestParam(required = false) String type, Model model) {
        if (allowed(model, Role.ADMIN, "/pages/admin/config")) {
            String current = type != null && DICT_TYPES.contains(type) ? type : "condition";
            model.addAttribute("dictType", current);
            model.addAttribute("entries", dictionaries.get(current).data());
            model.addAttribute("categories", pages.categories(false));
            model.addAttribute("courses", pages.courses());
            // 模板维护页需要一次拉全量候选，模板总量远小于分页上限。
            var templateQuery = new TemplateListQuery();
            templateQuery.setPageSize(100);
            model.addAttribute("templates", templates.list(templateQuery).data().list());
            // 课程与社团总量都在百级以内，一次拉全量交给页面自行筛选，省掉翻页往返。
            model.addAttribute("courseRows", courses.list(new CatalogListQuery()).data());
            model.addAttribute("clubRows", clubs.list(new CatalogListQuery()).data());
            model.addAttribute("campuses", pages.campuses());
        }
        return view(model, "admin-config", "基础配置");
    }

    @GetMapping("/pages/admin/report")
    public String adminReport(ReportListQuery query, Model model) {
        if (allowed(model, Role.ADMIN, "/pages/admin/report")) {
            model.addAttribute("results", pageWithinBounds(query, () -> reports.list(query).data()));
            model.addAttribute("reportStatus", query.getStatus());
        }
        return view(model, "admin-report", "举报处理");
    }

    @GetMapping("/pages/admin/log")
    public String adminLog(LogQuery query, Model model) {
        if (allowed(model, Role.ADMIN, "/pages/admin/log")) {
            model.addAttribute("logQuery", query);
            // 表单回填与分页链接都要 yyyy-MM-dd HH:mm:ss，交给页面自己拼会丢掉秒导致回绑失败。
            model.addAttribute("logFrom", query.getFrom() == null ? "" : query.getFrom().format(LOG_TIME));
            model.addAttribute("logTo", query.getTo() == null ? "" : query.getTo().format(LOG_TIME));
            try {
                model.addAttribute("results", pageWithinBounds(query, () -> logs.query(query).data()));
            } catch (BizException failure) {
                // 区间填反属于用户输入问题，给回提示比抛到全局处理器留一个空白页更好。
                if (failure.resultCode() != ResultCode.PARAM_ERROR) {
                    throw failure;
                }
                model.addAttribute("logError", "结束时间不能早于开始时间，请调整区间后重试。");
                model.addAttribute("results", new Page<OperLogView>(0, List.of(), 0, 1, 12));
            }
        }
        return view(model, "admin-log", "操作日志");
    }

    @GetMapping("/pages/admin/account")
    public String adminAccount(@RequestParam(defaultValue = "pending") String scope, AdminUserQuery query,
                               Model model) {
        if (allowed(model, Role.ADMIN, "/pages/admin/account")) {
            // 「待复核」标签强制只看待复核，避免管理员把已通过的账号误当待办；「全部账号」才放开认证状态。
            String current = "all".equals(scope) ? "all" : "pending";
            if ("pending".equals(current)) {
                query.setVerifyStatus(Statuses.Verify.PENDING_REVIEW.code());
            }
            model.addAttribute("userScope", current);
            model.addAttribute("userQuery", query);
            model.addAttribute("campuses", pages.campuses());
            model.addAttribute("results", pageWithinBounds(query, () -> accounts.list(query).data()));
        }
        return view(model, "admin-account", "账号与认证");
    }

    @GetMapping("/pages/ledger")
    public String ledger(Model model) {
        if (allowed(model, Role.CLUB, "/pages/ledger")) {
            dates(model);
        }
        return view(model, "ledger", "捐赠台账");
    }

    @GetMapping("/pages/trade")
    public String trade(Model model) {
        var u = UserContext.current();
        boolean admin = u != null && u.role() == Role.ADMIN;
        if (allowed(model, admin ? Role.ADMIN : Role.STUDENT, "/pages/trade")) {
            model.addAttribute("tradeUser", profiles.profile().data());
            model.addAttribute("places", pages.tradePlaces(u.campus()));
        }
        return view(model, "trade", admin ? "积分申诉复核" : "我的流转");
    }

    @GetMapping("/pages/modules/{key}")
    public String module(@PathVariable String key, Model model) {
        var module = MODULES.get(key);
        if (module == null) {
            model.addAttribute("emptyTitle", "页面不存在");
            return view(model, "module", "未找到");
        }
        if (Set.of("skill", "chat", "demand").contains(key)) {
            if (!module.privatePage() || allowed(model, null, "/pages/modules/" + key)) {
                model.addAttribute("campuses", pages.campuses());
                model.addAttribute("categories", pages.categories(false));
                model.addAttribute("courses", pages.courses());
            }
            model.addAttribute("activePage", key);
            return view(model, "community", module.title());
        }
        if ("swap".equals(key)) {
            model.addAttribute("activePage", "swap");
            return trade(model);
        }
        if ("departure".equals(key)) {
            if (allowed(model, null, "/pages/modules/" + key)) {
                // 只把仍在接收的社团交给页面，暂停接收的社团选中后保存会被服务端拒绝。
                model.addAttribute("clubs", pages.receivingClubs());
                model.addAttribute("campuses", pages.campuses());
            }
            model.addAttribute("activePage", key);
            return view(model, "departure", module.title());
        }
        if ("activity".equals(key)) {
            // 校园活动公开可浏览；发布/编辑/结束/报名的角色限制由页面与接口分别处理。
            model.addAttribute("campuses", pages.campuses());
            model.addAttribute("activePage", key);
            return view(model, "activity", module.title());
        }
        if (!module.privatePage() || allowed(model, null, "/pages/modules/" + key)) {
            model.addAttribute("moduleSummary", module.summary());
            model.addAttribute("emptyTitle", module.empty());
        }
        model.addAttribute("activePage", key);
        return view(model, "module", module.title());
    }

    // 仅页面导航在末页清空后回退。JSON 的越界分页契约保持不变。
    private static <T> Page<T> pageWithinBounds(edu.csu.campusloop.query.PageQuery query,
                                                java.util.function.Supplier<Page<T>> fetch) {
        Page<T> result = fetch.get();
        if (result != null && result.page() > Math.max(1, result.pages())) {
            query.setPage(Math.max(1, result.pages()));
            return fetch.get();
        }
        return result;
    }

    private static void dates(Model model) {
        var today = LocalDate.now(CAMPUS_ZONE);
        model.addAttribute("dateFrom", today.minusDays(29));
        model.addAttribute("dateTo", today);
    }

    private static final List<String> ITEM_STATUSES =
            List.of("待审核", "在售", "已锁定", "已完成", "已下架", "审核未通过");

    private static boolean canEditItems(Model model, String next) {
        if (!allowed(model, Role.STUDENT, next)) return false;
        if (Statuses.Verify.permitsStudentActivity(UserContext.require().verifyStatus())) return true;
        model.addAttribute("accessCode", 1003);
        return false;
    }

    private static boolean allowed(Model model, Role role, String next) {
        var user = UserContext.current();
        if (user == null) {
            model.addAttribute("accessCode", 1002);
            model.addAttribute("loginNext", next);
            return false;
        }
        if (role != null && user.role() != role) {
            model.addAttribute("accessCode", 1003);
            return false;
        }
        return true;
    }

    private static String view(Model model, String page, String title) {
        model.addAttribute("page", page);
        model.addAttribute("pageTitle", title);
        if (!model.containsAttribute("activePage")) {
            model.addAttribute("activePage", page);
        }
        return "index";
    }
}
