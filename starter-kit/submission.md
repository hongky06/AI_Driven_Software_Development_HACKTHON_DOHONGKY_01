# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 11
- **Họ và tên:**
- **Lớp:**
- **Link repository GitHub:**
- **Hệ điều hành:** (Windows / macOS)
- **Phiên bản Java, Node.js:**

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về hoàn vé khi sự kiện đổi giờ (mục 4.3):

```text
- Quy ước cho agent: starter-kit/AGENTS.md
- Đặc tả nghiệp vụ và trường hợp biên: starter-kit/docs/functional-spec.md
- Kế hoạch theo bước và cách kiểm: starter-kit/docs/implementation-plan.md
- Lưu ý: các tài liệu trên được bổ sung trong phiên hoàn thiện này; chúng không chứng minh
  rằng đã tồn tại trước lần giao việc ban đầu.
- Backend: starter-kit/eventtix-orders/backend/src/main/java/com/eventtix/
- API đơn vé: backend/src/main/java/com/eventtix/controller/TicketOrderController.java
- Quy tắc nghiệp vụ: backend/src/main/java/com/eventtix/service/TicketOrderService.java
- Lịch sử thêm vé: database/init.sql (bảng ticket_add_history)
- Giao diện: starter-kit/eventtix-orders/frontend/src/App.jsx
- Quyết định huỷ đơn PAID của sự kiện đổi giờ: có cho huỷ, hoàn refundAmount bằng finalAmount,
  khi còn ít nhất 3 ngày trước ngày sự kiện. Lý do: sự kiện đổi giờ có thể làm khách không còn
  khả năng tham dự, nên cho phép hoàn lại toàn bộ số tiền đã thanh toán nhưng vẫn giữ điều
  kiện huỷ sớm. Một ca kiểm: đơn PAID của sự kiện rescheduled=true còn ít nhất 3 ngày được huỷ
  và refundAmount bằng finalAmount; ít hơn 3 ngày hoặc sự kiện không đổi giờ thì 409.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Phân trang, lọc loại vé, huỷ đơn)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: trang cuối với `size=5`, `page=0`, loại vé sai, huỷ đơn còn dưới 3 ngày, huỷ đơn không tồn tại).

```shell
# Dùng database riêng, không ghi vào eventtix_db:
sed 's/eventtix_db/eventtix_validation_20261218/g' \
  starter-kit/eventtix-orders/database/init.sql | mysql -h 127.0.0.1 -u root

# Backend chạy bằng Gradle wrapper, JDK 17, TODAY cố định cho kiểm thử:
cd starter-kit/eventtix-orders/backend
JAVA_HOME=/opt/homebrew/Cellar/openjdk@17/17.0.21.1/libexec/openjdk.jdk/Contents/Home \
DB_URL='jdbc:mysql://127.0.0.1:3306/eventtix_validation_20261218?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC' \
DB_USERNAME=root DB_PASSWORD='' EVENTTIX_TODAY=2026-12-19 ./gradlew bootRun

# Đã gọi các API HTTP bên dưới trên localhost:8080 và kiểm tra status/body:
GET /api/orders?page=5&size=5
GET /api/orders?page=6&size=5
GET /api/orders?page=0
GET /api/orders?ticketType=GOLD
GET /api/orders?ticketType=VIP&status=PAID&page=1&size=10
POST /api/orders/1/cancel
POST /api/orders/5/cancel
POST /api/orders/999/cancel
```

```text
Trên MySQL thử nghiệm riêng (đã nạp 6 events, 22 orders):
- Trang cuối: HTTP 200, totalPages=5, IDs #21,#22. Trang 6: HTTP 200, orders=[].
- page=0, page rỗng, size=1.5, size=51, ticketType=GOLD: HTTP 400.
- VIP + PAID: HTTP 200, totalItems=4, IDs #10,#14,#15,#17.
- Huỷ #1 tại mốc đúng 3 ngày: HTTP 200, status=CANCELLED; SELECT xác nhận dòng #1
  vẫn còn trong MySQL. Huỷ #5 còn 2 ngày: HTTP 409. Huỷ #999: HTTP 404.

Kiểm thử bổ sung: `JAVA_HOME=<JDK 17> ./gradlew test` → BUILD SUCCESSFUL.
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Thêm vé và lịch sử)

Ghi các ca: thêm 1–2 vé, thêm từ 3 vé, vượt sức chứa, vừa đủ sức chứa, thêm vé lần 3, số vé thêm sai, sự kiện diễn ra hôm nay, xem lịch sử.

```shell
POST /api/orders/7/add-tickets {"addedTickets":4}
POST /api/orders/7/add-tickets {"addedTickets":1}
POST /api/orders/7/add-tickets {"addedTickets":1}  # lần thứ ba
POST /api/orders/8/add-tickets {"addedTickets":2}
POST /api/orders/8/add-tickets {"addedTickets":1}
POST /api/orders/2/add-tickets {"addedTickets":2}  # chạy hai lần
POST /api/orders/13/add-tickets {"addedTickets":1}
POST /api/orders/11/add-tickets {"addedTickets":1}
GET /api/orders?page=1&size=22                 # tải lại để kiểm tra history
POST /api/orders/8/cancel
POST /api/orders {"eventId":5,"customerName":"Validation Customer","ticketType":"VIP","quantity":4}
```

```text
HTTP 200: #7 thêm 4 vé, fee=1.850.000; thêm lần hai 1 vé, fee=500.000. Lần thêm thứ ba
trả 409. Khi đã giữ 5/6 chỗ VIP, #8 thêm 2 vé trả 409; thêm 1 vé vừa sức chứa trả 200,
fee=1.200.000. #2 thêm 2 vé hai lần, mỗi lần fee=1.400.000; quantity cuối=6 đúng sức chứa.
Thiếu addedTickets và addedTickets=0 trả 400. #3 PAID và #12 CANCELLED trả 409;
#999 trả 404; #13 (sự kiện hôm nay) và #11 (sự kiện đã qua) trả 409.

GET lại danh sách vẫn có history của #8 (số vé trước/sau, số vé thêm, fee, ngày);
MySQL xác nhận có 6 dòng trong ticket_add_history. Huỷ #8 rồi tạo 4 vé VIP cho event 5
trả 201; tạo thêm 1 vé VIP khi đã đủ 6/6 trả 409, xác nhận đơn huỷ không giữ chỗ.
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Thanh toán và báo cáo)

Ghi các ca: thanh toán không mã, dùng `TIX10`, giảm chạm mức tối đa, mã sai, `TIX10` cho đơn 1 vé, thanh toán đơn đã huỷ, huỷ đơn của sự kiện đổi giờ (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
POST /api/orders/20/pay {"discountCode":"TIX10"}
POST /api/orders/7/pay {"discountCode":"TIX10"}
POST /api/orders/19/pay {"discountCode":"tix10"}
POST /api/orders/13/pay {"discountCode":"TIX10"}
POST /api/orders/13/pay {}
POST /api/orders/4/pay {"discountCode":"TIX10"}
POST /api/orders/4/cancel
GET /api/orders/report?from=2026-12-19&to=2026-12-19
GET /api/orders/report?from=2026-02-30&to=2026-12-19
GET /api/orders/report?from=2026-12-20&to=2026-12-19
```

```text
Không mã, #13 (sự kiện diễn ra TODAY): HTTP 200, finalAmount=350.000. #20 có subtotal
800.000: TIX10 giảm 80.000, finalAmount=720.000. #7 sau thêm vé có subtotal 5.350.000:
giảm chạm trần 150.000, finalAmount=5.200.000. Mã sai và TIX10 cho #13 chỉ có 1 vé
trả 400. Thanh toán #3 PAID/#12 CANCELLED/lặp lại #20 trả 409; #999 trả 404; #11
của sự kiện đã qua trả 409.

#4 thuộc sự kiện rescheduled=true: thanh toán TIX10 trả finalAmount=2.550.000; huỷ trả
CANCELLED và refundAmount=2.550.000. PAID của sự kiện thường #7 huỷ trả 409.
Báo cáo ngày 2026-12-19: 3 đơn PAID, 2 dùng mã, 67%, doanh thu 6.270.000.
Thiếu from, ngày không hợp lệ và from > to đều trả 400.

Kiểm thử qua giao diện tại http://localhost:5173: tạo đơn #26, thêm 1 vé, tải lại trang
thấy lịch sử; thanh toán TIX10 hiển thị 1.650.000; báo cáo trước huỷ là 4 đơn, 3 dùng mã,
75%, doanh thu 7.920.000. Huỷ đơn đã PAID của sự kiện đổi giờ trên UI rồi tải lại: trạng
thái CANCELLED và lịch sử vẫn còn; báo cáo sau huỷ trở về 3 đơn, 2 dùng mã, 67%,
doanh thu 6.270.000. Browser Console trên origin localhost không có lỗi.
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | Logic phân trang trong `listOrders`: `Math.ceil(totalItems / size)`, `currentPage = Math.min(...)` và `parsePageNumber` coi chuỗi rỗng là mặc định | Với 22 đơn, `size=5`, phép chia nguyên khiến API báo 4 trang rồi ép `page=5` về trang 4, trả #16–#20 thay vì #21–#22. `?page=` cũng bị nhận như không truyền thay vì 400. | Làm tròn lên bằng phép tính số nguyên an toàn như `(totalItems + size - 1) / size`, không ép trang yêu cầu về trang cuối (trang quá cuối trả danh sách rỗng), chỉ dùng mặc định khi tham số vắng mặt và trả 400 nếu giá trị rỗng. |
| 2 | `TicketOrder order = orderRepository.findById(orderId).get();` trong `cancelOrder` | Huỷ đơn không tồn tại (ví dụ `POST /api/orders/999/cancel`) ném `NoSuchElementException`, dẫn tới 500 thay vì 404. | Dùng `orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"))` trước khi kiểm tra trạng thái. |
| 3 | `fee = ticketPrice * addedTickets; if (addedTickets > 2) fee -= ticketPrice * 15 / 100;` trong `addTickets` | Đơn #7 thêm 4 vé, giá STANDARD 500.000: agent tính 1.925.000 (chỉ giảm 75.000 một lần), trong khi đúng là 2×500.000 + 2×425.000 = 1.850.000. | Tính phí từng vé: 2 vé đầu đủ giá, mỗi vé từ vé thứ 3 tính 85% giá, rồi cộng các khoản lại. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
Workspace ban đầu không có Git metadata. Repository được khởi tạo khi bàn giao bằng một
commit snapshot của bài đã hoàn thiện; commit này không phải starter-kit nguyên bản và
không thể chứng minh lịch sử ≥3 commit tiến độ. Không dựng lịch sử giả.
Các bằng chứng API ở mục 2–4 chạy trên database thử nghiệm riêng; eventtix_db không đổi.

Đã chạy `npm run build` trong `eventtix-orders/frontend/`: Vite build thành công.
Đã chạy backend `./gradlew test` bằng JDK 17: BUILD SUCCESSFUL.
Git add loại trừ `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`
theo `eventtix-orders/.gitignore`.
```
