# Đặc tả chức năng EventTix

## Nguồn dữ liệu và phạm vi

- Dữ liệu sự kiện, đơn, giá, sức chứa, trạng thái và ngày lấy từ MySQL; không dựa vào
  ID/ngày/giá cố định trong bộ dữ liệu mẫu.
- Backend chịu trách nhiệm xác thực quy tắc và cập nhật nguyên tử. React chỉ hỗ trợ nhập
  liệu/hiển thị, không thay thế kiểm tra phía máy chủ.
- Trong phạm vi: phân trang/lọc đơn, huỷ, thêm vé và lịch sử, thanh toán/giảm giá,
  báo cáo doanh thu, các giao diện tương ứng.
- Ngoài phạm vi: quản lý tài khoản/phân quyền, cổng thanh toán bên ngoài, gửi email,
  chỉnh sửa/xoá vật lý đơn và hoàn tiền cho trường hợp không nêu dưới đây.

## Đơn hàng, lọc và phân trang

- `page` mặc định 1, phải là số nguyên >= 1. `size` mặc định 10, số nguyên 1–50.
  Tham số sai định dạng, ngoài miền hoặc ticketType ngoài `STANDARD`/`VIP` trả 400.
- Hỗ trợ kết hợp `status` và `ticketType`; `totalItems`/`totalPages` tính trên tập đã lọc.
  Tổng trang là phép chia làm tròn lên. Trang vượt tổng trang trả 200 với danh sách rỗng.
- Sắp xếp theo ID tăng dần; phần tử trang p bắt đầu từ offset `(p-1)*size`.
- Huỷ đơn không xoá bản ghi. Đơn không tồn tại trả 404; trạng thái không đủ điều kiện
  hoặc thời hạn không đạt trả 409.
- Huỷ PENDING cần còn ít nhất 3 ngày trước sự kiện. Huỷ PAID được phép riêng khi
  sự kiện đã đổi giờ (`rescheduled=true`) và còn ít nhất 3 ngày; đổi trạng thái
  CANCELLED và đặt `refundAmount=finalAmount`. PAID của sự kiện không đổi giờ và
  đơn CANCELLED không thể huỷ lại.

## Thêm vé và lịch sử

- Chỉ PENDING, sự kiện tương lai (eventDate > TODAY), tối đa hai lần thêm; thiếu hoặc
  `addedTickets` không phải số nguyên 1–6 trả 400. Các trường hợp không tồn tại là 404;
  trạng thái, ngày, số lần, sức chứa không đạt là 409.
- Sức chứa được tính bằng tổng vé đang giữ của cùng sự kiện/loại vé trong PENDING và PAID,
  bao gồm đơn hiện tại; huỷ không còn giữ chỗ. Vừa bằng sức chứa được chấp nhận.
- Không áp giới hạn 6 vé tạo đơn cho tổng quantity sau khi thêm. Hai vé thêm đầu mỗi lần
  đủ giá; từng vé tiếp theo trong cùng lần thêm được tính 85% giá loại vé.
- Cập nhật quantity, addCount, addedFee và ghi một bản ghi lịch sử gồm quantity trước/sau,
  số vé thêm, phí lần đó, ngày TODAY trong cùng transaction. Lịch sử còn sau khi tải lại.

## Thanh toán và báo cáo

- Chỉ PENDING được thanh toán; đơn thiếu trả 404, trạng thái không hợp lệ trả 409.
  Sự kiện trước TODAY trả 409; sự kiện đúng TODAY vẫn thanh toán được.
- Tạm tính là `ticketAmount + addedFee`. Mã rỗng/không gửi không giảm giá.
  Chỉ mã phân biệt hoa thường `TIX10` hợp lệ, yêu cầu quantity hiện tại >= 2; giảm 10%
  tạm tính, tối đa 150.000. Mã sai hoặc điều kiện số vé không đạt trả 400.
- Lưu discountCode, discount, finalAmount, PAID và paidDate=TODAY.
- Báo cáo dùng ngày thanh toán bao gồm hai đầu mút, chỉ đơn đang PAID. `from`/`to`
  bắt buộc là ngày hợp lệ và from không sau to. Báo cáo trả số đơn, số đơn discount>0,
  tỷ lệ làm tròn đến số nguyên gần nhất (0 khi không có đơn), tổng finalAmount.

## Ca biên cần kiểm

- 22 đơn/size 5: 5 trang; trang 5 có hai đơn cuối. Trang quá cuối rỗng; page 0, thập phân,
  chuỗi và size ngoài 1–50 trả 400.
- Bộ lọc loại vé + trạng thái cùng lúc: số lượng và trang chỉ tính phần đã lọc.
- Huỷ đúng mốc 3 ngày được phép; dưới 3 ngày bị từ chối; đơn không tồn tại là 404.
- Thêm vé vừa đúng sức chứa được phép; vượt một vé không thay đổi đơn/lịch sử. Lần thứ ba
  bị từ chối; sự kiện hôm nay không cho thêm; kiểm phí với 1, 2 và 4 vé.
- Thanh toán không mã, TIX10 tại biên 2 vé và mức trần; mã sai, một vé, đơn đã huỷ;
  sự kiện hôm nay được thanh toán, ngày trước hôm nay bị từ chối.
- Báo cáo khoảng ngày bao gồm from/to; kiểm tra khoảng sai, ngày không hợp lệ và không có đơn.
