package edu.csu.campusloop.vo;

public record HealthView(Status status) {

    public enum Status {
        UP, DOWN
    }
}
