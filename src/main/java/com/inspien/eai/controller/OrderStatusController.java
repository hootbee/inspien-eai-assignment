package com.inspien.eai.controller;

import com.inspien.eai.dto.StatusResponse;
import com.inspien.eai.service.OrderStatusService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Requirement 4: GET /orders/status               every order's progress, with counts per stage
 *                GET /orders/status?orderId=A001  one order
 */
@RestController
@RequiredArgsConstructor
public class OrderStatusController {

    private final OrderStatusService statusService;

    @GetMapping("/orders/status")
    public StatusResponse status(@RequestParam(required = false) String orderId) {
        return statusService.getOrderStatus(orderId == null || orderId.isBlank() ? null : orderId);
    }
}
