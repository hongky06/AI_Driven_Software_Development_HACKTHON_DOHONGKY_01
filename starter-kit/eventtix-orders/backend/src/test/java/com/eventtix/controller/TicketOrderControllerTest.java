package com.eventtix.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventtix.exception.GlobalExceptionHandler;
import com.eventtix.model.Event;
import com.eventtix.model.OrderStatus;
import com.eventtix.model.TicketOrder;
import com.eventtix.model.TicketType;
import com.eventtix.repository.EventRepository;
import com.eventtix.repository.TicketOrderRepository;
import com.eventtix.service.TicketOrderService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TicketOrderController.class)
@Import({TicketOrderService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "eventtix.today=2026-12-19")
class TicketOrderControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockBean private TicketOrderRepository orderRepository;
  @MockBean private EventRepository eventRepository;

  private Event eventIn3Days;
  private Event eventIn2Days;
  private List<TicketOrder> sampleOrders;

  @BeforeEach
  void setUp() {
    eventIn3Days = makeEvent(1L, "Hanoi Indie Night", LocalDate.of(2026, 12, 22), 20, 6);
    eventIn2Days = makeEvent(4L, "Comedy Open Mic", LocalDate.of(2026, 12, 21), 12, 4);

    sampleOrders = new ArrayList<>();
    for (long i = 1; i <= 22; i++) {
      TicketType type = (i == 10 || i == 14 || i == 15 || i == 17) ? TicketType.VIP : TicketType.STANDARD;
      OrderStatus orderStatus =
          (i == 10 || i == 14 || i == 15 || i == 17 || i == 3)
              ? OrderStatus.PAID
              : (i == 12 || i == 18 || i == 22 ? OrderStatus.CANCELLED : OrderStatus.PENDING);
      Event ev = (i == 5) ? eventIn2Days : eventIn3Days;
      sampleOrders.add(makeOrder(i, ev, "Customer " + i, type, 2, orderStatus));
    }

    when(orderRepository.findAllByOrderByIdAsc()).thenReturn(sampleOrders);
  }

  private Event makeEvent(
      Long id, String name, LocalDate date, int standardCapacity, int vipCapacity) {
    Event ev = new Event();
    ev.setId(id);
    ev.setName(name);
    ev.setEventDate(date);
    ev.setStartTime("19:30");
    ev.setStandardPrice(300000);
    ev.setVipPrice(700000);
    ev.setStandardCapacity(standardCapacity);
    ev.setVipCapacity(vipCapacity);
    ev.setRescheduled(false);
    return ev;
  }

  private TicketOrder makeOrder(
      Long id, Event event, String customer, TicketType type, int qty, OrderStatus orderStatus) {
    TicketOrder order = new TicketOrder();
    order.setId(id);
    order.setEvent(event);
    order.setCustomerName(customer);
    order.setTicketType(type);
    order.setQuantity(qty);
    order.setTicketAmount(qty * event.priceFor(type));
    order.setStatus(orderStatus);
    return order;
  }

  @Test
  void listOrdersLastPageReturnsRemainingItemsAndCeilingTotalPages() throws Exception {
    mockMvc
        .perform(get("/api/orders").param("page", "5").param("size", "5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(5))
        .andExpect(jsonPath("$.size").value(5))
        .andExpect(jsonPath("$.totalItems").value(22))
        .andExpect(jsonPath("$.totalPages").value(5))
        .andExpect(jsonPath("$.orders", hasSize(2)))
        .andExpect(jsonPath("$.orders[0].id").value(21))
        .andExpect(jsonPath("$.orders[1].id").value(22));
  }

  @Test
  void listOrdersDefaultSizeRoundsTotalPagesUp() throws Exception {
    mockMvc
        .perform(get("/api/orders").param("page", "1").param("size", "10"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalItems").value(22))
        .andExpect(jsonPath("$.totalPages").value(3))
        .andExpect(jsonPath("$.orders", hasSize(10)));
  }

  @Test
  void listOrdersPageBeyondTotalPagesReturnsEmptyListWith200() throws Exception {
    mockMvc
        .perform(get("/api/orders").param("page", "6").param("size", "5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(6))
        .andExpect(jsonPath("$.totalItems").value(22))
        .andExpect(jsonPath("$.totalPages").value(5))
        .andExpect(jsonPath("$.orders", hasSize(0)));
  }

  @Test
  void listOrdersRejectsInvalidPageAndSizeWith400() throws Exception {
    mockMvc.perform(get("/api/orders").param("page", "0")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/orders").param("page", "-1")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/orders").param("page", "abc")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/orders").param("page", "1.5")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/orders").param("page", "")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/orders").param("size", "0")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/orders").param("size", "51")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/orders").param("size", "xyz")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/orders").param("size", "2.5")).andExpect(status().isBadRequest());
  }

  @Test
  void listOrdersFiltersByTicketTypeAndStatusWithPagination() throws Exception {
    mockMvc
        .perform(
            get("/api/orders")
                .param("ticketType", "VIP")
                .param("status", "PAID")
                .param("page", "1")
                .param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalItems").value(4))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.orders", hasSize(2)))
        .andExpect(jsonPath("$.orders[0].id").value(10))
        .andExpect(jsonPath("$.orders[1].id").value(14));

    mockMvc
        .perform(
            get("/api/orders")
                .param("ticketType", "VIP")
                .param("status", "PAID")
                .param("page", "2")
                .param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orders", hasSize(2)))
        .andExpect(jsonPath("$.orders[0].id").value(15))
        .andExpect(jsonPath("$.orders[1].id").value(17));
  }

  @Test
  void listOrdersRejectsInvalidTicketTypeWith400() throws Exception {
    mockMvc
        .perform(get("/api/orders").param("ticketType", "GOLD"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    mockMvc
        .perform(get("/api/orders").param("ticketType", "vip"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void cancelOrderSucceedsWhenPendingAndAtLeast3DaysBeforeEvent() throws Exception {
    TicketOrder pendingOrder = sampleOrders.get(0); // id 1, PENDING, event 12-22 (3 days)
    when(orderRepository.findById(1L)).thenReturn(Optional.of(pendingOrder));
    when(orderRepository.save(any(TicketOrder.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    mockMvc
        .perform(post("/api/orders/1/cancel"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.order.id").value(1))
        .andExpect(jsonPath("$.order.status").value("CANCELLED"));

    verify(orderRepository).save(pendingOrder);
    verify(orderRepository, never()).delete(any());
  }

  @Test
  void cancelOrderReturns409WhenLessThan3DaysBeforeEvent() throws Exception {
    TicketOrder tooLateOrder = sampleOrders.get(4); // id 5, PENDING, event 12-21 (2 days)
    when(orderRepository.findById(5L)).thenReturn(Optional.of(tooLateOrder));

    mockMvc
        .perform(post("/api/orders/5/cancel"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").exists());
  }

  @Test
  void cancelOrderReturns409WhenPaidOrAlreadyCancelled() throws Exception {
    TicketOrder paidOrder = sampleOrders.get(2); // id 3, PAID
    TicketOrder cancelledOrder = sampleOrders.get(11); // id 12, CANCELLED
    when(orderRepository.findById(3L)).thenReturn(Optional.of(paidOrder));
    when(orderRepository.findById(12L)).thenReturn(Optional.of(cancelledOrder));

    mockMvc.perform(post("/api/orders/3/cancel")).andExpect(status().isConflict());
    mockMvc.perform(post("/api/orders/12/cancel")).andExpect(status().isConflict());
  }

  @Test
  void cancelOrderReturns404WhenOrderNotFound() throws Exception {
    when(orderRepository.findById(999L)).thenReturn(Optional.empty());

    mockMvc
        .perform(post("/api/orders/999/cancel"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").exists());
  }

  @Test
  void cancelledOrderDoesNotHoldSeats() throws Exception {
    Event tightEvent = makeEvent(10L, "Tight Show", LocalDate.of(2026, 12, 25), 5, 2);
    TicketOrder heldOrder = makeOrder(50L, tightEvent, "Alice", TicketType.STANDARD, 4, OrderStatus.PENDING);

    when(eventRepository.findById(10L)).thenReturn(Optional.of(tightEvent));
    when(orderRepository.findById(50L)).thenReturn(Optional.of(heldOrder));
    when(orderRepository.save(any(TicketOrder.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    // Only PENDING/PAID orders are returned by findByEventIdAndTicketTypeAndStatusIn
    when(orderRepository.findByEventIdAndTicketTypeAndStatusIn(
            10L, TicketType.STANDARD, List.of(OrderStatus.PENDING, OrderStatus.PAID)))
        .thenReturn(List.of(heldOrder))
        .thenReturn(List.of());

    // Initially 4 held, requesting 3 exceeds capacity 5 -> 409
    mockMvc
        .perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"eventId\":10,\"customerName\":\"Bob\",\"ticketType\":\"STANDARD\",\"quantity\":3}"))
        .andExpect(status().isConflict());

    // Cancel order 50
    mockMvc
        .perform(post("/api/orders/50/cancel"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.order.status").value("CANCELLED"));

    // Now 0 held, requesting 3 succeeds -> 201
    mockMvc
        .perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"eventId\":10,\"customerName\":\"Bob\",\"ticketType\":\"STANDARD\",\"quantity\":3}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.order.status").value("PENDING"));
  }
}
