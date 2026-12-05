package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.mapper.DonationLedgerRow;
import edu.csu.campusloop.mapper.DonationMapper;
import edu.csu.campusloop.mapper.OperLogMapper;
import edu.csu.campusloop.mapper.StatDailyMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.query.LedgerQuery;
import edu.csu.campusloop.query.LogQuery;
import edu.csu.campusloop.query.StatsQuery;
import edu.csu.campusloop.service.FileExportService;
import edu.csu.campusloop.service.FileStorageService;
import edu.csu.campusloop.service.FileStorageService.Download;
import edu.csu.campusloop.service.FileStorageService.FileKind;
import edu.csu.campusloop.util.TimeUtil;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class FileExportServiceImpl implements FileExportService {
    private static final int PAGE_SIZE = 200;
    private static final MediaType XLSX =
            MediaType.valueOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    private final FileStorageService storage;
    private final OwnershipGuard ownership;
    private final StatDailyMapper stats;
    private final OperLogMapper logs;
    private final DonationMapper donations;
    private final SysDictMapper dictionary;
    private final ExportAuditService audit;

    public FileExportServiceImpl(FileStorageService storage, OwnershipGuard ownership, StatDailyMapper stats,
                                 OperLogMapper logs, DonationMapper donations, SysDictMapper dictionary,
                                 ExportAuditService audit) {
        this.storage = storage;
        this.ownership = ownership;
        this.stats = stats;
        this.logs = logs;
        this.donations = donations;
        this.dictionary = dictionary;
        this.audit = audit;
    }

    @Override
    public Download stats(StatsQuery query) {
        ownership.requireAdmin();
        dateRange(query.from(), query.to());
        String campus = query.campus() == null || query.campus().isBlank() ? "ALL" : query.campus();
        BizException.isTrue("ALL".equals(campus) || dictionary.findEnabled("campus", campus) != null, ResultCode.PARAM_ERROR);
        outsideTransaction();
        audit.statistics();
        int upper = stats.exportUpperId();
        return write("stats", "日统计", new String[]{"日期", "校区", "维度", "维度值", "有效发布", "已完成", "实际入库",
                        "确认违约", "有效求物", "已响应", "首次响应总秒数", "有效预约", "预约后完成"},
                after -> stats.exportRows(query.from(), query.to(), campus, after, upper, PAGE_SIZE),
                row -> row.id,
                row -> new Object[]{row.statDate, row.campus, row.dimension, row.dimensionKey, row.publishCount,
                        row.completeCount, row.donationCount, row.breachCount, row.demandCount, row.respondedCount,
                        row.responseSecondsSum, row.appointmentCount, row.appointmentCompleteCount});
    }

    @Override
    public Download logs(LogQuery query) {
        ownership.requireAdmin();
        BizException.isTrue(query.getFrom() == null || query.getTo() == null || !query.getFrom().isAfter(query.getTo()),
                ResultCode.PARAM_ERROR);
        BizException.isTrue(query.getOperatorId() == null || query.getOperatorId() > 0, ResultCode.PARAM_ERROR);
        outsideTransaction();
        int upper = logs.exportUpperId();
        audit.logs();
        return write("operation-log", "操作日志", new String[]{"日志编号", "操作人编号", "角色", "操作", "业务类型", "业务编号",
                        "请求号", "摘要", "耗时（毫秒）", "结果码", "时间"},
                after -> logs.exportRows(query, after, upper, PAGE_SIZE), row -> row.id,
                row -> new Object[]{row.id, row.operatorId, row.operatorRole, row.operation, row.bizType, row.bizId,
                        row.requestId, row.summary, row.elapsedMs, row.resultCode, row.createdAt});
    }

    @Override
    public Download ledger(LedgerQuery query) {
        var user = UserContext.require();
        BizException.isTrue(user.role() == Role.ADMIN || user.role() == Role.CLUB, ResultCode.FORBIDDEN);
        Integer requested = query.clubId();
        Integer club = user.role() == Role.CLUB ? user.clubId() : requested;
        if (user.role() == Role.CLUB) {
            ownership.requireClub(requested == null ? club : requested);
        }
        dateRange(query.from(), query.to());
        outsideTransaction();
        audit.ledger();
        int upper = donations.exportUpperId();
        return write("donation-ledger", "捐赠台账", new String[]{"申请编号", "物品", "接收社团", "凭证编号", "台账号", "入库时间"},
                after -> donations.exportRows(query.from().atStartOfDay(), query.to().plusDays(1).atStartOfDay(),
                        club, after, upper, PAGE_SIZE),
                DonationLedgerRow::id,
                row -> new Object[]{row.id(), row.itemTitle(), row.clubName(), row.certificateNo(),
                        row.warehouseRef(), row.receivedAt()});
    }

    private <T> Download write(String filename, String sheetName, String[] headings, Function<Integer, List<T>> rows,
                               ToIntFunction<T> cursor, Function<T, Object[]> cells) {
        try {
            var file = storage.storeGenerated(output -> {
                try (var workbook = new SXSSFWorkbook(PAGE_SIZE)) {
                    var sheet = workbook.createSheet(sheetName);
                    sheet.createFreezePane(0, 1);
                    writeRow(sheet.createRow(0), headings);
                    int index = 1;
                    int after = 0;
                    List<T> batch;
                    do {
                        batch = rows.apply(after);
                        for (T row : batch) {
                            if (index > SpreadsheetVersion.EXCEL2007.getLastRowIndex()) {
                                throw new BizException(ResultCode.FILE_GEN_FAIL);
                            }
                            writeRow(sheet.createRow(index++), cells.apply(row));
                            after = cursor.applyAsInt(row);
                        }
                    } while (batch.size() == PAGE_SIZE);
                    workbook.write(output);
                }
            }, FileKind.EXPORT);
            return new Download(storage.load(file.relativePath()), filename + ".xlsx", XLSX, false);
        } catch (RuntimeException failure) {
            throw new BizException(ResultCode.FILE_GEN_FAIL);
        }
    }

    private static void writeRow(Row target, Object[] values) {
        for (int index = 0; index < values.length; index++) {
            Object value = values[index];
            if (value == null) {
                continue;
            }
            var cell = target.createCell(index);
            if (value instanceof Number number && number.longValue() < 9_007_199_254_740_992L &&
                    number.longValue() > -9_007_199_254_740_992L) {
                cell.setCellValue(number.doubleValue());
            } else {
                cell.setCellValue(value instanceof LocalDateTime time ? TimeUtil.format(time) : value.toString());
            }
        }
    }

    private static void dateRange(LocalDate start, LocalDate end) {
        BizException.isTrue(start != null && end != null && !start.isAfter(end), ResultCode.PARAM_ERROR);
    }

    private static void outsideTransaction() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Exports require committed business data");
        }
    }
}
