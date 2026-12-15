package edu.csu.campusloop.vo;

public record DepartureItemView(
    Integer id,
    ItemSummary item,
    Boolean authorized,
    Integer status,
    Integer clubId,
    String clubName
) {
}
