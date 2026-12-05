package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.entity.ItemImage;
import edu.csu.campusloop.mapper.ItemImageMapper;
import edu.csu.campusloop.service.FileStorageService;
import java.util.HashSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ItemImageService {
    private final FileStorageService storage;
    private final ItemImageMapper images;

    public ItemImageService(FileStorageService storage, ItemImageMapper images) {
        this.storage = storage;
        this.images = images;
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void persist(Integer itemId, List<Integer> retainedIds, List<ItemImage> current,
                        List<MultipartFile> uploads) {
        var additions = storage.storeItemImages(uploads, retainedIds.size());
        if (!current.isEmpty()) {
            // Move existing sort numbers away from the active range before assigning the new order.
            BizException.isTrue(images.parkActive(itemId) == current.size(), ResultCode.INVALID_STATE);
        }
        int sort = 0;
        for (Integer retainedId : retainedIds) {
            BizException.isTrue(images.restoreSort(itemId, retainedId, sort++) == 1, ResultCode.INVALID_STATE);
        }
        if (current.size() > retainedIds.size()) {
            BizException.isTrue(images.archiveParked(itemId) == current.size() - retainedIds.size(), ResultCode.INVALID_STATE);
        }
        for (var file : additions) {
            var row = new ItemImage();
            row.itemId = itemId;
            row.filePath = file.relativePath();
            row.sortNo = sort++;
            BizException.isTrue(images.insert(row) == 1, ResultCode.SYSTEM_ERROR);
        }
    }

    public void validateRetention(List<ItemImage> current, List<Integer> retainedIds) {
        var distinct = new HashSet<>(retainedIds);
        BizException.isTrue(distinct.size() == retainedIds.size(), ResultCode.PARAM_ERROR);
        current.forEach(image -> distinct.remove(image.id));
        BizException.isTrue(distinct.isEmpty(), ResultCode.PARAM_ERROR);
    }
}
