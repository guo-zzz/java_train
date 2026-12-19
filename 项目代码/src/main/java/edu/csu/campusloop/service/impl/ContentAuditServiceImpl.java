package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.dto.ItemAuditDto;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.ItemImageMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.query.AuditQuery;
import edu.csu.campusloop.service.ContentAuditService;
import edu.csu.campusloop.vo.BatchFailure;
import edu.csu.campusloop.vo.ItemAuditView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContentAuditServiceImpl implements ContentAuditService {
    private final ItemMapper items;
    private final UserMapper users;
    private final ItemImageMapper images;
    private final ItemAuditTxService tx;

    public ContentAuditServiceImpl(ItemMapper items, UserMapper users, ItemImageMapper images, ItemAuditTxService tx) {
        this.items = items;
        this.users = users;
        this.images = images;
        this.tx = tx;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<ItemAuditView>> itemPending(AuditQuery query) {
        Integer categoryId = query.getCategoryId();
        BizException.isTrue(categoryId == null || categoryId > 0, ResultCode.PARAM_ERROR);
        return Result.ok(PageUtils.load(items.countPending(categoryId), query,
                () -> views(items.findPending(categoryId, PageUtils.offset(query), PageUtils.pageSize(query)))));
    }

    @Override
    public Result<List<BatchFailure>> itemAudit(ItemAuditDto input) {
        var ids = new LinkedHashSet<>(input.ids());
        BizException.isTrue(!ids.isEmpty() && ids.size() <= 100, ResultCode.PARAM_ERROR);
        boolean pass = Boolean.TRUE.equals(input.pass());
        String remark = input.remark() == null ? null : input.remark().strip();
        // 驳回必须留下依据，这一条是整批的前置条件，不逐条判断。
        BizException.isTrue(pass || (remark != null && !remark.isEmpty()), ResultCode.PARAM_ERROR);

        var results = new ArrayList<BatchFailure>(ids.size());
        int succeeded = 0;
        for (Integer id : ids) {
            BatchFailure outcome;
            try {
                outcome = tx.auditOne(id, pass, remark);
            } catch (BizException failure) {
                outcome = new BatchFailure(id, failure.resultCode().code(), failure.getMessage());
            } catch (RuntimeException failure) {
                outcome = new BatchFailure(id, ResultCode.SYSTEM_ERROR.code(), ResultCode.SYSTEM_ERROR.message());
            }
            if (outcome.code() == ResultCode.SUCCESS.code()) {
                succeeded++;
            }
            results.add(outcome);
        }
        return new Result<>(ResultCode.SUCCESS.code(),
                "已处理 " + results.size() + " 条，成功 " + succeeded + " 条", results);
    }

    private List<ItemAuditView> views(List<Item> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        var ids = rows.stream().map(row -> row.id).toList();
        var pictures = images.findActiveByItemIds(ids).stream()
                .collect(Collectors.groupingBy(image -> image.itemId, LinkedHashMap::new,
                        Collectors.mapping(image -> image.filePath, Collectors.toList())));
        var aliases = new HashMap<Integer, String>();
        return rows.stream().map(row -> {
            String alias = aliases.computeIfAbsent(row.ownerId, ownerId -> {
                var owner = users.findById(ownerId);
                return owner == null ? null : owner.publicAlias;
            });
            return new ItemAuditView(row.id, row.title, alias, row.status,
                    pictures.getOrDefault(row.id, List.of()), row.description, row.createdAt);
        }).toList();
    }
}
