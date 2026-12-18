package com.eventtix.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "ticket_add_history")
public class TicketAddHistory {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "order_id", nullable = false)
  private TicketOrder order;

  @Column(name = "quantity_before", nullable = false)
  private int quantityBefore;

  @Column(name = "quantity_after", nullable = false)
  private int quantityAfter;

  @Column(name = "added_tickets", nullable = false)
  private int addedTickets;

  @Column(nullable = false)
  private int fee;

  @Column(name = "added_date", nullable = false)
  private LocalDate addedDate;

  public Long getId() { return id; }
  public TicketOrder getOrder() { return order; }
  public void setOrder(TicketOrder order) { this.order = order; }
  public int getQuantityBefore() { return quantityBefore; }
  public void setQuantityBefore(int quantityBefore) { this.quantityBefore = quantityBefore; }
  public int getQuantityAfter() { return quantityAfter; }
  public void setQuantityAfter(int quantityAfter) { this.quantityAfter = quantityAfter; }
  public int getAddedTickets() { return addedTickets; }
  public void setAddedTickets(int addedTickets) { this.addedTickets = addedTickets; }
  public int getFee() { return fee; }
  public void setFee(int fee) { this.fee = fee; }
  public LocalDate getAddedDate() { return addedDate; }
  public void setAddedDate(LocalDate addedDate) { this.addedDate = addedDate; }
}
