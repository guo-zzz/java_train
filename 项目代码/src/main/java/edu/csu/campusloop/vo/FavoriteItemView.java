package edu.csu.campusloop.vo;

/** 不可公开的物品只保留收藏目标编号和可用性，不返回编辑中的标题。 */
public record FavoriteItemView(Integer itemId, String title, Integer status) {}
