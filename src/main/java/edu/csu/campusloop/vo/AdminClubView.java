package edu.csu.campusloop.vo;

/**
 * F12 社团维护列表用的视图。
 * 与 ClubPublicView 的差别是多带 contactHint：编辑表单需要回填，公开接口不需要暴露。
 */
public record AdminClubView(
    Integer id,
    String name,
    String campus,
    String acceptScope,
    String contactHint,
    Integer status
) {
}
