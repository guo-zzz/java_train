package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ItemImage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ItemImageMapper {
    ItemImage findById(@Param("id") Integer id);
    int insert(ItemImage row);

    java.util.List<ItemImage> findActive(@Param("itemId") Integer itemId);
    java.util.List<ItemImage> findActiveByItemIds(@Param("itemIds") java.util.List<Integer> itemIds);
    java.util.List<ItemImage> findCovers(@Param("itemIds") java.util.List<Integer> itemIds);
    int parkActive(@Param("itemId") Integer itemId);
    int restoreSort(@Param("itemId") Integer itemId, @Param("id") Integer id, @Param("sortNo") int sortNo);
    int archiveParked(@Param("itemId") Integer itemId);
}
