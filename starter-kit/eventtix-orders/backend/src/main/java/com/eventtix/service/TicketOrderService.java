package com.eventtix.service;

import com.eventtix.dto.CreateOrderRequest;
import com.eventtix.dto.AddTicketsRequest;
import com.eventtix.dto.PayOrderRequest;
import com.eventtix.exception.ApiException;
import com.eventtix.model.Event;
import com.eventtix.model.OrderStatus;
import com.eventtix.model.TicketOrder;
import com.eventtix.model.TicketType;
import com.eventtix.repository.EventRepository;
import com.eventtix.repository.TicketOrderRepository;
import com.eventtix.model.TicketAddHistory;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketOrderService {
  public static final int MAX_TICKETS_PER_ORDER = 6;
  public static final int MIN_PAGE_SIZE = 1;
  public static final int MAX_PAGE_SIZE = 50;
  public static final int MIN_CANCEL_DAYS_BEFORE_EVENT = 3;
  private static final List<OrderStatus> HOLDING_STATUSES = List.of(OrderStatus.PENDING, OrderStatus.PAID);

  private final TicketOrderRepository orderRepository;
  private final EventRepository eventRepository;
  private final String configuredToday;

  public TicketOrderService(
      TicketOrderRepository orderRepository,
      EventRepository eventRepository,
      @Value("${eventtix.today:2026-12-19}") String configuredToday) {
    this.orderRepository = orderRepository;
    this.eventRepository = eventRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  private TicketType parseTicketType(String rawTicketType) {
    try {
      return TicketType.valueOf(rawTicketType);
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "ticketType must be STANDARD or VIP");
    }
  }

  public List<Event> listEvents() {
    return eventRepository.findAllByOrderByIdAsc();
  }

  private int parseIntParam(String rawValue, int defaultValue, String fieldName) {
    if (rawValue == null) {
      return defaultValue;
    }
    if (!rawValue.matches("-?[0-9]+")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be an integer");
    }
    try {
      return Integer.parseInt(rawValue);
    } catch (NumberFormatException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be an integer");
    }
  }

  public Map<String, Object> listOrders(
      String statusFilter, String ticketTypeFilter, String rawPage, String rawSize) {
    OrderStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = OrderStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    TicketType ticketType = null;
    if (ticketTypeFilter != null && !ticketTypeFilter.isEmpty()) {
      ticketType = parseTicketType(ticketTypeFilter);
    }

    int page = parseIntParam(rawPage, 1, "page");
    if (page < 1) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "page must be at least 1");
    }

    int size = parseIntParam(rawSize, 10, "size");
    if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
    }

    List<TicketOrder> orders = orderRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final OrderStatus targetStatus = status;
      orders = orders.stream().filter(o -> o.getStatus() == targetStatus).toList();
    }
    if (ticketType != null) {
      final TicketType targetTicketType = ticketType;
      orders = orders.stream().filter(o -> o.getTicketType() == targetTicketType).toList();
    }

    int totalItems = orders.size();
    int totalPages = totalItems == 0 ? 0 : (totalItems + size - 1) / size;
    long fromIndexLong = (long) (page - 1) * size;
    List<TicketOrder> pageItems;
    if (fromIndexLong >= totalItems) {
      pageItems = List.of();
    } else {
      int fromIndex = (int) fromIndexLong;
      int toIndex = Math.min(fromIndex + size, totalItems);
      pageItems = orders.subList(fromIndex, toIndex);
    }

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("orders", pageItems);
    result.put("page", page);
    result.put("size", size);
    result.put("totalItems", totalItems);
    result.put("totalPages", totalPages);
    return result;
  }

  /** Tickets held by PENDING and PAID orders of one event and one ticket type. */
  private int countHeldTickets(Long eventId, TicketType ticketType) {
    return orderRepository.findByEventIdAndTicketTypeAndStatusIn(eventId, ticketType, HOLDING_STATUSES).stream()
        .mapToInt(TicketOrder::getQuantity)
        .sum();
  }

  public TicketOrder createOrder(CreateOrderRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getEventId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "eventId is required");
    }
    TicketType ticketType = parseTicketType(request.getTicketType());
    Integer quantity = request.getQuantity();
    if (quantity == null || quantity < 1 || quantity > MAX_TICKETS_PER_ORDER) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "quantity must be a whole number from 1 to 6");
    }
    Event event = eventRepository.findById(request.getEventId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Event not found"));
    if (event.getEventDate().isBefore(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "The event is already over");
    }
    if (countHeldTickets(event.getId(), ticketType) + quantity > event.capacityFor(ticketType)) {
      throw new ApiException(HttpStatus.CONFLICT, "Not enough " + ticketType + " seats left for this event");
    }

    TicketOrder order = new TicketOrder();
    order.setEvent(event);
    order.setCustomerName(request.getCustomerName().trim());
    order.setTicketType(ticketType);
    order.setQuantity(quantity);
    order.setTicketAmount(quantity * event.priceFor(ticketType));
    order.setStatus(OrderStatus.PENDING);
    return orderRepository.save(order);
  }

  /** Cancels a PENDING order at least 3 days before the event date. */
  @Transactional
  public TicketOrder cancelOrder(Long orderId) {
    TicketOrder order = orderRepository.findById(orderId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));

    long daysUntilEvent = ChronoUnit.DAYS.between(getToday(), order.getEvent().getEventDate());
    if (daysUntilEvent < MIN_CANCEL_DAYS_BEFORE_EVENT) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Orders can only be cancelled at least " + MIN_CANCEL_DAYS_BEFORE_EVENT + " days before the event");
    }

    if (order.getStatus() == OrderStatus.CANCELLED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING or eligible PAID orders can be cancelled");
    }
    if (order.getStatus() == OrderStatus.PAID) {
      if (!order.getEvent().isRescheduled()) {
        throw new ApiException(HttpStatus.CONFLICT, "Paid orders can only be cancelled for rescheduled events");
      }
      order.setRefundAmount(order.getFinalAmount());
    } else if (order.getStatus() != OrderStatus.PENDING) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING or eligible PAID orders can be cancelled");
    }

    order.setStatus(OrderStatus.CANCELLED);
    return orderRepository.save(order);
  }

  @Transactional
  public Map<String, Object> addTickets(Long orderId, AddTicketsRequest request) {
    if (request == null || request.getAddedTickets() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "addedTickets is required");
    }

    int addedTickets = request.getAddedTickets();
    if (addedTickets < 1 || addedTickets > 6) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "addedTickets must be a whole number from 1 to 6");
    }

    TicketOrder order = orderRepository.findById(orderId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));

    if (order.getStatus() != OrderStatus.PENDING) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING orders can receive added tickets");
    }
    if (order.getAddCount() >= 2) {
      throw new ApiException(HttpStatus.CONFLICT, "An order can receive added tickets at most 2 times");
    }
    if (!order.getEvent().getEventDate().isAfter(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Tickets cannot be added after or on the event date");
    }

    int currentlyHeld = countHeldTickets(order.getEvent().getId(), order.getTicketType());
    if (currentlyHeld + addedTickets > order.getEvent().capacityFor(order.getTicketType())) {
      throw new ApiException(HttpStatus.CONFLICT, "Not enough seats left for this ticket type");
    }

    int unitPrice = order.getEvent().priceFor(order.getTicketType());
    int fee = 0;
    for (int index = 1; index <= addedTickets; index++) {
      fee += index <= 2 ? unitPrice : (unitPrice * 85) / 100;
    }

    int quantityBefore = order.getQuantity();
    int quantityAfter = quantityBefore + addedTickets;

    order.setQuantity(quantityAfter);
    order.setAddCount(order.getAddCount() + 1);
    order.setAddedFee(order.getAddedFee() + fee);

    TicketAddHistory history = new TicketAddHistory();
    history.setOrder(order);
    history.setQuantityBefore(quantityBefore);
    history.setQuantityAfter(quantityAfter);
    history.setAddedTickets(addedTickets);
    history.setFee(fee);
    history.setAddedDate(getToday());

    order.getHistory().add(history);
    TicketOrder saved = orderRepository.save(order);

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("order", saved);
    result.put("fee", fee);
    result.put("history", saved.getHistory());
    return result;
  }

  @Transactional
  public TicketOrder payOrder(Long orderId, PayOrderRequest request) {
    TicketOrder order = orderRepository.findById(orderId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));

    if (order.getStatus() != OrderStatus.PENDING) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING orders can be paid");
    }
    if (order.getEvent().getEventDate().isBefore(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "The event has already passed");
    }

    int subtotal = order.getTicketAmount() + order.getAddedFee();
    String rawCode = request == null ? null : request.getDiscountCode();
    String code = rawCode == null || rawCode.trim().isEmpty() ? null : rawCode;
    int discount = 0;

    if (code != null) {
      if (!"TIX10".equals(code)) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid discount code");
      }
      if (order.getQuantity() < 2) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "TIX10 requires at least 2 tickets");
      }
      discount = Math.min(subtotal / 10, 150000);
    }

    order.setDiscountCode(code);
    order.setDiscount(discount);
    order.setFinalAmount(subtotal - discount);
    order.setStatus(OrderStatus.PAID);
    order.setPaidDate(getToday());
    return orderRepository.save(order);
  }

  public Map<String, Object> salesReport(String rawFrom, String rawTo) {
    if (rawFrom == null || rawFrom.isBlank() || rawTo == null || rawTo.isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from and to are required");
    }

    LocalDate from;
    LocalDate to;
    try {
      from = LocalDate.parse(rawFrom);
      to = LocalDate.parse(rawTo);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from and to must be valid dates");
    }
    if (from.isAfter(to)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from must not be after to");
    }

    List<TicketOrder> paidInRange = orderRepository.findAllByOrderByIdAsc().stream()
        .filter(order -> order.getStatus() == OrderStatus.PAID)
        .filter(order -> order.getPaidDate() != null)
        .filter(order -> !order.getPaidDate().isBefore(from) && !order.getPaidDate().isAfter(to))
        .toList();

    int paidCount = paidInRange.size();
    int discountCount = (int) paidInRange.stream().filter(order -> order.getDiscount() > 0).count();
    int discountPercent = paidCount == 0
        ? 0
        : (int) Math.round(discountCount * 100.0 / paidCount);
    int revenue = paidInRange.stream().mapToInt(TicketOrder::getFinalAmount).sum();

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("paidOrders", paidCount);
    result.put("discountOrders", discountCount);
    result.put("discountRatePercent", discountPercent);
    result.put("revenue", revenue);
    result.put("paidOrderCount", paidCount);
    result.put("discountedOrderCount", discountCount);
    result.put("discountUsagePercent", discountPercent);
    return result;
  }
}
