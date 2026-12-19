package edu.csu.campusloop.service;

import edu.csu.campusloop.service.FileStorageService.Download;

public interface FileQrService {
    Download order(Integer orderId);
    Download swap(Integer groupId);
}
