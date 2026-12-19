package edu.csu.campusloop.service;

import edu.csu.campusloop.query.LedgerQuery;
import edu.csu.campusloop.query.LogQuery;
import edu.csu.campusloop.query.StatsQuery;
import edu.csu.campusloop.service.FileStorageService.Download;

public interface FileExportService {
    Download stats(StatsQuery input);
    Download logs(LogQuery input);
    Download ledger(LedgerQuery input);
}
