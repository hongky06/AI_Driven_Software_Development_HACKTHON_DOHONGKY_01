import { useEffect, useRef, useState } from "react";
import { addTickets, cancelOrder, createOrder, fetchEvents, fetchHealth, fetchOrders, fetchSalesReport, payOrder } from "./api/ordersApi";

const INITIAL_FORM = {
  eventId: "1",
  customerName: "",
  ticketType: "STANDARD",
  quantity: "1",
};

const STATUS_LABELS = {
  PENDING: "Chờ thanh toán",
  PAID: "Đã thanh toán",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [events, setEvents] = useState([]);
  const [orders, setOrders] = useState([]);
  const [paging, setPaging] = useState({ page: 1, totalPages: 0, totalItems: 0 });
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", ticketType: "", page: 1, size: 10 });
  const [banner, setBanner] = useState(null);
  const [addInputs, setAddInputs] = useState({});
  const [payCodes, setPayCodes] = useState({});
  const [reportRange, setReportRange] = useState({ from: "", to: "" });
  const [report, setReport] = useState(null);
  const filtersRef = useRef(filters);
  const refreshRequestRef = useRef(0);

  async function refreshList(nextFilters = filtersRef.current) {
    const requestId = ++refreshRequestRef.current;
    try {
      const [healthData, ordersData] = await Promise.all([fetchHealth(), fetchOrders(nextFilters)]);
      if (requestId !== refreshRequestRef.current) return;
      if (ordersData.totalPages > 0 && nextFilters.page > ordersData.totalPages) {
        const adjusted = { ...nextFilters, page: ordersData.totalPages };
        filtersRef.current = adjusted;
        setFilters(adjusted);
        const adjustedOrders = await fetchOrders(adjusted);
        if (requestId !== refreshRequestRef.current) return;
        setToday(healthData.today);
        setOrders(adjustedOrders.orders);
        setPaging({ page: adjustedOrders.page, totalPages: adjustedOrders.totalPages, totalItems: adjustedOrders.totalItems });
        return;
      }
      setToday(healthData.today);
      setOrders(ordersData.orders);
      setPaging({ page: ordersData.page, totalPages: ordersData.totalPages, totalItems: ordersData.totalItems });
    } catch (err) {
      if (requestId === refreshRequestRef.current) {
        setBanner({ type: "err", text: err.message });
      }
    }
  }

  useEffect(() => {
    refreshList();
    fetchEvents()
      .then((data) => setEvents(data.events))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createOrder({ ...form, eventId: Number(form.eventId), quantity: Number(form.quantity) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.order.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCancel(orderId) {
    try {
      const data = await cancelOrder(orderId);
      setBanner({ type: "ok", text: `Đã huỷ đơn #${data.order.id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleAddTickets(orderId) {
    const addedTickets = Number(addInputs[orderId] || 1);
    try {
      const data = await addTickets(orderId, addedTickets);
      setBanner({ type: "ok", text: `Đã thêm ${addedTickets} vé cho đơn #${orderId}; phí ${money(data.fee)}` });
      setAddInputs({ ...addInputs, [orderId]: "1" });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handlePay(orderId) {
    try {
      const data = await payOrder(orderId, payCodes[orderId] || "");
      setBanner({ type: "ok", text: `Đã thanh toán đơn #${data.order.id}: ${money(data.order.finalAmount)}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleReport(event) {
    event.preventDefault();
    try {
      setReport(await fetchSalesReport(reportRange.from, reportRange.to));
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filtersRef.current, [field]: value, page: field === "page" ? value : 1 };
    filtersRef.current = next;
    setFilters(next);
    refreshList(next);
  }

  return (
    <div>
      <h1>EventTix</h1>
      <div className="meta">Quản lý đơn vé sự kiện · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn vé</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.eventId} onChange={(e) => setForm({ ...form, eventId: e.target.value })}>
            {events.map((item) => (
              <option key={item.id} value={item.id}>
                {item.name} ({item.eventDate})
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span />
          <select value={form.ticketType} onChange={(e) => setForm({ ...form, ticketType: e.target.value })}>
            <option value="STANDARD">STANDARD</option>
            <option value="VIP">VIP</option>
          </select>
          <label>
            Số vé <input type="number" min="1" max="6" value={form.quantity} onChange={(e) => setForm({ ...form, quantity: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.ticketType} onChange={(e) => changeFilter("ticketType", e.target.value)}>
            <option value="">Tất cả loại vé</option>
            <option value="STANDARD">STANDARD</option>
            <option value="VIP">VIP</option>
          </select>
          <label>
            Số đơn mỗi trang{" "}
            <select value={filters.size} onChange={(e) => changeFilter("size", Number(e.target.value))}>
              <option value={5}>5</option>
              <option value={10}>10</option>
              <option value={20}>20</option>
            </select>
          </label>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Sự kiện</th><th>Ngày</th><th>Khách</th><th>Loại vé</th><th>Số vé</th><th>Tạm tính</th><th>Trạng thái</th><th>Thanh toán</th><th>Thêm vé / lịch sử</th><th>Huỷ</th>
            </tr>
          </thead>
          <tbody>
            {orders.length === 0 ? (
              <tr>
                <td colSpan="11" style={{ textAlign: "center", color: "#64748b" }}>Không có đơn nào</td>
              </tr>
            ) : (
              orders.map((order) => (
                <tr key={order.id}>
                  <td>{order.id}</td>
                  <td>{order.event?.name}</td>
                  <td>{order.event?.eventDate}</td>
                  <td>{order.customerName}</td>
                  <td>{order.ticketType}</td>
                  <td>{order.quantity}</td>
                  <td>{money(order.ticketAmount + order.addedFee)}</td>
                  <td>{STATUS_LABELS[order.status] || order.status}</td>
                  <td>
                    <div style={{ display: "flex", gap: "6px", alignItems: "center" }}>
                      <input
                        placeholder="Mã giảm"
                        value={payCodes[order.id] || ""}
                        onChange={(e) => setPayCodes({ ...payCodes, [order.id]: e.target.value })}
                        style={{ width: "90px" }}
                        disabled={order.status !== "PENDING"}
                      />
                      <button
                        type="button"
                        disabled={order.status !== "PENDING"}
                        onClick={() => handlePay(order.id)}
                      >
                        Thanh toán
                      </button>
                    </div>
                    {order.status === "PAID" && (
                      <div style={{ marginTop: "6px" }}>
                        Giảm {money(order.discount)} · Còn {money(order.finalAmount)}
                      </div>
                    )}
                  </td>
                  <td>
                    <div style={{ display: "flex", gap: "6px", alignItems: "center" }}>
                      <input
                        type="number"
                        min="1"
                        max="6"
                        value={addInputs[order.id] || "1"}
                        onChange={(e) => setAddInputs({ ...addInputs, [order.id]: e.target.value })}
                        style={{ width: "58px" }}
                        disabled={order.status !== "PENDING" || order.addCount >= 2}
                      />
                      <button
                        type="button"
                        disabled={order.status !== "PENDING" || order.addCount >= 2}
                        onClick={() => handleAddTickets(order.id)}
                      >
                        Thêm vé
                      </button>
                    </div>
                    {order.history?.length > 0 && (
                      <details style={{ marginTop: "6px" }}>
                        <summary>Lịch sử ({order.history.length})</summary>
                        {order.history.map((item) => (
                          <div key={item.id}>
                            {item.quantityBefore} → {item.quantityAfter} vé; +{item.addedTickets}; phí {money(item.fee)}; {item.addedDate}
                          </div>
                        ))}
                      </details>
                    )}
                  </td>
                  <td>
                    <button
                      type="button"
                      className="danger"
                      disabled={order.status !== "PENDING" && !(order.status === "PAID" && order.event?.rescheduled)}
                      onClick={() => handleCancel(order.id)}
                    >
                      Huỷ
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
        <div className="filter-row pager">
          <button className="secondary" disabled={paging.page <= 1} onClick={() => changeFilter("page", paging.page - 1)}>
            Trang trước
          </button>
          <span>
            Trang {paging.page}/{paging.totalPages} · {paging.totalItems} đơn
          </span>
          <button className="secondary" disabled={paging.page >= paging.totalPages} onClick={() => changeFilter("page", paging.page + 1)}>
            Trang sau
          </button>
        </div>
      </div>

      <div className="card">
        <h3>Báo cáo bán vé theo ngày thanh toán</h3>
        <form className="filter-row" onSubmit={handleReport}>
          <label>
            Từ <input type="date" value={reportRange.from} onChange={(e) => setReportRange({ ...reportRange, from: e.target.value })} />
          </label>
          <label>
            Đến <input type="date" value={reportRange.to} onChange={(e) => setReportRange({ ...reportRange, to: e.target.value })} />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {report && (
          <div>
            <strong>{report.paidOrders}</strong> đơn đã thanh toán ·
            {" "}<strong>{report.discountOrders}</strong> đơn dùng mã ·
            {" "}<strong>{report.discountRatePercent}%</strong> tỷ lệ dùng mã ·
            {" "}Doanh thu <strong>{money(report.revenue)}</strong>
          </div>
        )}
      </div>
    </div>
  );
}
