package edu.csu.campusloop.controller;

import edu.csu.campusloop.service.FileQrService;
import jakarta.validation.constraints.Positive;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FileQrController {
    private final FileQrService qr;

    public FileQrController(FileQrService qr) {
        this.qr = qr;
    }

    @GetMapping("/api/order/qrcode")
    public ResponseEntity<Resource> order(@RequestParam @Positive Integer orderId) {
        return qr.order(orderId).response();
    }

    @GetMapping("/api/swap/qrcode")
    public ResponseEntity<Resource> swap(@RequestParam @Positive Integer groupId) {
        return qr.swap(groupId).response();
    }
}
