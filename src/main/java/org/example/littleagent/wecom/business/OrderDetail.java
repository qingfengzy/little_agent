package org.example.littleagent.wecom.business;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record OrderDetail(
        String purchaseOrderId,
        String billNo,
        LocalDate billDate,
        String description,
        BigDecimal totalAmount,
        Integer status,
        LocalDateTime created
) {
}
