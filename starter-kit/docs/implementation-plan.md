# Kế hoạch thực hiện và kiểm chứng

Các bước được chia theo phụ thuộc; mỗi bước kiểm tra trước khi tiến sang bước tiếp theo.

1. **Kiểm tra nền tảng** — đọc schema, model, controller/service, React và tests hiện có.
   Xác nhận dữ liệu lấy động, giữ tương thích schema và xác định các hành vi hiện tại.
2. **Đơn hàng 4.1** — sửa phân trang/lọc/huỷ. Kiểm thử ca trang cuối, sau trang cuối,
   tham số sai, lọc kết hợp, hạn huỷ, trạng thái và đơn không tồn tại.
3. **Thêm vé 4.2** — tạo entity/repository/bảng lịch sử, cập nhật trong transaction và
   endpoint; kiểm thử phí, sức chứa, số lần, ngày, status, dữ liệu lịch sử sau reload.
4. **Thanh toán/báo cáo 4.3** — thêm endpoint thanh toán và báo cáo cùng giao diện;
   kiểm thử discount, trạng thái/ngày, ngày biên báo cáo và đơn không discount.
5. **Kiểm tra tích hợp giao diện** — build frontend; gọi API thành công và lỗi trên
   backend kết nối MySQL được tạo từ init.sql; đối chiếu status/body và dữ liệu lưu.
6. **Bàn giao** — rà soát diff chỉ gồm backend, schema, frontend, đặc tả/quy ước/kế hoạch
   và submission. Ghi lệnh/kết quả kiểm chứng có thật; kiểm tra Git log/status và loại trừ
   `.env`, build, `.gradle`, `node_modules`.

## Tiêu chí hoàn thành

- Backend tests và frontend production build đều thành công.
- Các trường hợp biên trong `functional-spec.md` có kiểm thử tự động hoặc bằng chứng API
  chạy thật; không thay thế bằng kết quả mô tả chưa chạy.
- Bảng phản biện trong `submission.md` có đúng ba lỗi từ `sample-agent.diff`.
- Không sửa `sample-agent.diff` hay commit bí mật/cấu hình môi trường.
