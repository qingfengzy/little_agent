package org.example.littleagent.wecom.business;

import java.util.List;

public record OrderQueryResult(
        OrderDateRange range,
        int totalCount,
        List<OrderDetail> details,
        int detailLimit
) {
}
