package com.inspien.eai.controller;

import com.inspien.eai.dto.StatusResponse;
import com.inspien.eai.service.OrderStatusService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class OrderStatusController {

    private final OrderStatusService statusService;

    @GetMapping("/orders/status")
    public StatusResponse status(@RequestParam(required = false) String orderId) {
        return statusService.getOrderStatus(orderId == null || orderId.isBlank() ? null : orderId);
    }
}
