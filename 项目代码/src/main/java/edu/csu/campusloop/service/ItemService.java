package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ItemIdDto;
import edu.csu.campusloop.dto.ItemOffShelfDto;
import edu.csu.campusloop.dto.ItemPublishDto;
import edu.csu.campusloop.dto.ItemUpdateDto;
import edu.csu.campusloop.query.ItemMyQuery;
import edu.csu.campusloop.query.ItemSearchQuery;
import edu.csu.campusloop.vo.ItemDetail;
import edu.csu.campusloop.vo.ItemPublishView;
import edu.csu.campusloop.vo.ItemStatusView;
import edu.csu.campusloop.vo.ItemSummary;

public interface ItemService {
    Result<ItemPublishView> publish(ItemPublishDto input);
    Result<ItemPublishView> update(ItemUpdateDto input);
    Result<ItemStatusView> offShelf(ItemOffShelfDto input);
    Result<Boolean> delete(ItemIdDto input);
    Result<ItemDetail> detail(ItemIdDto input);
    /** 对外详情入口：成功查看 LIVE 的非本人物品时顺带累计浏览并尝试记录推荐信号。 */
    Result<ItemDetail> viewDetail(ItemIdDto input);
    /** 编辑页专用：本人且状态可编辑才返回详情，否则 1003/1006/2005。 */
    Result<ItemDetail> detailForEdit(ItemIdDto input);
    Result<Page<ItemSummary>> search(ItemSearchQuery query);
    Result<Page<ItemSummary>> my(ItemMyQuery input);
}
