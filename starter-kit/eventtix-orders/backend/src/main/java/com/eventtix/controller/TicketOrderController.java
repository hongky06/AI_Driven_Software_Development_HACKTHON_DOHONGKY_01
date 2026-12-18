package com.eventtix.controller;

import com.eventtix.dto.CreateOrderRequest;
import com.eventtix.dto.AddTicketsRequest;
import com.eventtix.dto.PayOrderRequest;
import com.eventtix.model.TicketOrder;
import com.eventtix.service.TicketOrderService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class TicketOrderController {
  private final TicketOrderService orderService;

  public TicketOrderController(TicketOrderService orderService) {
    this.orderService = orderService;
  }

  @GetMapping
  public Map<String, Object> listOrders(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String ticketType,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size) {
    return orderService.listOrders(status, ticketType, page, size);
  }

  @PostMapping
  public ResponseEntity<Map<String, TicketOrder>> createOrder(@RequestBody CreateOrderRequest request) {
    TicketOrder created = orderService.createOrder(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("order", created));
  }

  @PostMapping("/{id}/cancel")
  public ResponseEntity<Map<String, TicketOrder>> cancelOrder(@PathVariable Long id) {
    TicketOrder cancelled = orderService.cancelOrder(id);
    return ResponseEntity.ok(Map.of("order", cancelled));
  }

  @PostMapping("/{id}/add-tickets")
  public ResponseEntity<Map<String, Object>> addTickets(
      @PathVariable Long id, @RequestBody(required = false) AddTicketsRequest request) {
    return ResponseEntity.ok(orderService.addTickets(id, request));
  }

  @PostMapping("/{id}/pay")
  public ResponseEntity<Map<String, TicketOrder>> payOrder(
      @PathVariable Long id, @RequestBody(required = false) PayOrderRequest request) {
    TicketOrder paid = orderService.payOrder(id, request);
    return ResponseEntity.ok(Map.of("order", paid));
  }

  @GetMapping("/report")
  public Map<String, Object> salesReport(
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to) {
    return orderService.salesReport(from, to);
  }
}
