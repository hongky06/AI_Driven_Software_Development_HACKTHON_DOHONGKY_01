# Quy ước dự án dành cho agent

- Đọc đặc tả trong `docs/functional-spec.md` trước khi sửa; thực hiện theo thứ tự và
  cách kiểm ở `docs/implementation-plan.md`.
- Giữ cấu trúc hiện tại: Spring Boot/JPA ở `eventtix-orders/backend`,
  React/Vite ở `eventtix-orders/frontend`, schema khởi tạo ở `eventtix-orders/database/init.sql`.
- Không viết cứng ID đơn/sự kiện, ngày, số lượng, giá hoặc dữ liệu mẫu trong logic.
  Dùng dữ liệu từ MySQL; dùng `eventtix.today` làm ngày nghiệp vụ để có thể kiểm thử.
- Không xoá đơn/hồ sơ lịch sử khi huỷ. Dùng `ApiException` với đúng HTTP status theo đặc tả;
  kiểm tra đầu vào trước khi thay đổi dữ liệu.
- Các thay đổi nhiều bảng phải đặt trong transaction. Giữ các thao tác cập nhật trạng thái,
  số vé, phí và lịch sử nhất quán.
- Giữ tương thích với schema `init.sql`, quan hệ JPA và kiểu enum hiện có. Không thêm
  dependency nếu không cần thiết.
- Thay đổi API phải cập nhật call site React và thông báo lỗi phù hợp; không làm hỏng
  lọc, phân trang hoặc chức năng đơn hàng hiện có.
- Không sửa `sample-agent.diff`, `.env`, thư mục build, `node_modules` hoặc output sinh tự động.
- Kiểm tra tối thiểu: `./gradlew test` trong backend bằng JDK 17; `npm run build`
  trong frontend. Với nghiệp vụ mới, thêm kiểm thử cho trường hợp thành công và biên/lỗi.
