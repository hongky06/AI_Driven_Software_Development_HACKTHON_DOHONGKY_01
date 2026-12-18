package com.eventtix.repository;

import com.eventtix.model.TicketAddHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketAddHistoryRepository extends JpaRepository<TicketAddHistory, Long> {
  List<TicketAddHistory> findByOrderIdOrderByIdAsc(Long orderId);
}
