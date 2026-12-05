package edu.csu.campusloop.vo;

import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;

public record QrView(Resource image, MediaType contentType) {
}
